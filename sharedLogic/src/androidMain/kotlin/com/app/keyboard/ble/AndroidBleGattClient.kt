// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothStatusCodes
import android.util.Log
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.app.keyboard.ble.model.BleConnectionState
import com.app.keyboard.ble.model.BleDevice
import com.app.keyboard.diagnostics.Diag
import com.app.keyboard.hid.HidConstants
import com.app.keyboard.hid.HidGamepadState
import com.app.keyboard.hid.HidOutboundQueue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Android GATT 客户端（对齐 Keyboard_Mouse BluetoothService 逻辑）。
 *
 * - 动态发现 write + notify 特征对
 * - MTU 512 协商
 * - write 特征 + CCCD 就绪后才标记 Connected
 * - 写入队列发送 HID 报文
 */
public class AndroidBleGattClient(
    private val context: Context,
) {
    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private var bluetoothGatt: BluetoothGatt? = null
    private var connectedDevice: BleDevice? = null
    private var targetBluetoothDevice: BluetoothDevice? = null
    private var connectRetryCount = 0

    private var targetServiceUuid: UUID? = null
    private var targetWriteCharacteristicUuid: UUID? = null
    private var targetNotifyCharacteristicUuid: UUID? = null
    private var channelReady = false
    private var awaitingCccdWrite = false

    private val outbound = HidOutboundQueue()
    private val isWriting = AtomicBoolean(false)
    private var inflightFrame: ByteArray? = null
    private var sendFailures = 0
    private var noResponseWrite = false
    // 压测专用：强制走有应答写，以测量真实 GATT 往返确认延迟
    @Volatile private var forceResponseWrite = false
    private var writeStartTime = 0L
    private var writeCount = 0
    private var lastBoostTime = 0L
    private var lastWriteTime = 0L
    // 写入启动失败（控制器还占着上一个 write）时的自适应间隔，成功一段时间后自动收回
    private var activePaceMs = PACE_MS
    private var startSuccessStreak = 0
    private var busyStreak = 0

    private val mainHandler = Handler(Looper.getMainLooper())

    /** 压力测试实时状态 */
    data class BenchmarkState(
        val running: Boolean = false,
        val sentCount: Int = 0,
        val ackCount: Int = 0,
        val avgLatencyMs: Double = 0.0,
        val avgE2eLatencyMs: Double = 0.0,
        val writeType: String = "",
        val notifyCount: Int = 0,
        val lastNotifyHex: String = "",
        val lastNotifyTime: Long = 0L,
        val recentLogs: List<String> = emptyList(),
    )

    // 端到端延迟测量：序列号 → 发送时间
    private val sentSeqTimes = java.util.concurrent.ConcurrentHashMap<Int, Long>()
    private var e2eTotalLatency = 0L
    private var e2eAckCount = 0

    private val _benchmarkState = MutableStateFlow(BenchmarkState())
    val benchmarkState: StateFlow<BenchmarkState> = _benchmarkState

    /**
     * 无应答写多数机型不回调。用短间隔接着发下一帧。
     * 200ms 才发一帧时，键松开报文来不及送出，主机会一直重复字符，光标自己往前跑。
     */
    private val paceRunnable = Runnable {
        if (!isWriting.compareAndSet(true, false)) return@Runnable
        if (noResponseWrite && writeStartTime > 0) {
            Diag.mark("gatt.blockMs", (System.nanoTime() - writeStartTime) / 1_000_000.0)
            Diag.count("gatt.noResponseFrames")
        }
        // 无应答写到点就发下一帧。有应答写到点还没回调，这一帧不能丢。
        if (!noResponseWrite) failInflightWrite()
        processWriteQueue()
    }

    /**
     * CH572 会把连接参数拉到 interval≈120ms、supervision timeout≈1s，
     * 不主动压回高优先级会导致链路不稳甚至断开。就绪后周期性请求 HIGH。
     */
    private val reprioritizeRunnable = object : Runnable {
        override fun run() {
            if (_connectionState.value is BleConnectionState.Connected) {
                try {
                    bluetoothGatt?.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
                } catch (_: Exception) {
                }
                mainHandler.postDelayed(this, REPRIORITIZE_MS)
            }
        }
    }

    private val _connectionState = MutableStateFlow<BleConnectionState>(BleConnectionState.Idle)
    val connectionState: StateFlow<BleConnectionState> = _connectionState.asStateFlow()

    private val _transportMessage = MutableStateFlow<String?>(null)
    val transportMessage: StateFlow<String?> = _transportMessage.asStateFlow()

    private val _lockState = MutableStateFlow(com.app.keyboard.hid.HidLockState())
    val lockState: StateFlow<com.app.keyboard.hid.HidLockState> = _lockState.asStateFlow()

    @SuppressLint("MissingPermission")
    fun connect(device: BleDevice) {
        if (!hasConnectPermission()) {
            _connectionState.value = BleConnectionState.Failed(device, "缺少蓝牙连接权限")
            return
        }
        releaseGattResourcesOnly()

        val bluetoothDevice = bluetoothAdapter?.getRemoteDevice(device.id) ?: run {
            _connectionState.value = BleConnectionState.Failed(device, "无法获取蓝牙设备")
            return
        }

        connectedDevice = device
        targetBluetoothDevice = bluetoothDevice
        connectRetryCount = 0
        channelReady = false
        awaitingCccdWrite = false
        _connectionState.value = BleConnectionState.Connecting(device)

        // 扫描刚停止就 connectGatt 在部分机型直接返回 133，让协议栈静一下再发起
        mainHandler.removeCallbacks(pendingConnect)
        pendingConnect = Runnable {
            if (_connectionState.value !is BleConnectionState.Connecting) return@Runnable
            bluetoothGatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                bluetoothDevice.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
            } else {
                bluetoothDevice.connectGatt(context, false, gattCallback)
            }
            mainHandler.removeCallbacks(connectWatchdog)
            mainHandler.postDelayed(connectWatchdog, CONNECT_TIMEOUT_MS)
        }
        mainHandler.postDelayed(pendingConnect, CONNECT_SETTLE_MS)
    }

    private var pendingConnect = Runnable { }

    // 单次连接 10 秒看门狗：设备不在线时系统 GATT 可能 30 秒才回调，App 层主动判定超时并重试
    private val connectWatchdog = Runnable {
        if (_connectionState.value !is BleConnectionState.Connecting) return@Runnable
        val gatt = bluetoothGatt
        val target = connectedDevice
        if (gatt != null && connectRetryCount < CONNECT_RETRY_MAX) {
            scheduleReconnect(gatt, status = 8)
        } else {
            releaseGatt(
                nextState = BleConnectionState.Failed(target, "连接超时，请重试"),
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        when (val current = _connectionState.value) {
            is BleConnectionState.Connected -> beginDisconnect(current.device)
            is BleConnectionState.Connecting -> beginDisconnect(current.device)
            else -> releaseGatt(nextState = BleConnectionState.Idle)
        }
    }

    @SuppressLint("MissingPermission")
    private fun beginDisconnect(device: BleDevice) {
        mainHandler.removeCallbacks(connectWatchdog)
        if (bluetoothGatt == null) {
            releaseGatt(nextState = BleConnectionState.Idle)
            return
        }
        outbound.clear()
        isWriting.set(false)
        inflightFrame = null
        sendFailures = 0
        mainHandler.removeCallbacks(paceRunnable)
        releaseHostInput()
        channelReady = false
        awaitingCccdWrite = false
        _connectionState.value = BleConnectionState.Disconnecting(device)
        bluetoothGatt?.disconnect()
    }

    @SuppressLint("MissingPermission")
    private fun releaseGattResourcesOnly() {
        mainHandler.removeCallbacks(reprioritizeRunnable)
        mainHandler.removeCallbacks(pendingConnect)
        mainHandler.removeCallbacks(connectWatchdog)
        outbound.clear()
        isWriting.set(false)
        inflightFrame = null
        sendFailures = 0
        mainHandler.removeCallbacks(paceRunnable)
        channelReady = false
        awaitingCccdWrite = false
        bluetoothGatt?.disconnect()
        bluetoothGatt?.close()
        bluetoothGatt = null
        connectedDevice = null
        targetServiceUuid = null
        targetWriteCharacteristicUuid = null
        targetNotifyCharacteristicUuid = null
        clearTransportMessage()
    }

    @SuppressLint("MissingPermission")
    private fun releaseGatt(nextState: BleConnectionState?) {
        mainHandler.removeCallbacks(reprioritizeRunnable)
        mainHandler.removeCallbacks(pendingConnect)
        mainHandler.removeCallbacks(connectWatchdog)
        outbound.clear()
        isWriting.set(false)
        inflightFrame = null
        sendFailures = 0
        mainHandler.removeCallbacks(paceRunnable)
        channelReady = false
        awaitingCccdWrite = false
        bluetoothGatt?.disconnect()
        bluetoothGatt?.close()
        bluetoothGatt = null
        connectedDevice = null
        targetServiceUuid = null
        targetWriteCharacteristicUuid = null
        targetNotifyCharacteristicUuid = null
        _lockState.value = com.app.keyboard.hid.HidLockState()
        if (nextState != null) {
            _connectionState.value = nextState
        }
        clearTransportMessage()
    }

    /** 发送 HID 报文（键盘 8B / 鼠标 4B） */
    fun sendData(data: ByteArray) {
        if (_connectionState.value !is BleConnectionState.Connected) {
            publishTransportError("设备未连接")
            return
        }
        if (!channelReady || bluetoothGatt == null || targetWriteCharacteristicUuid == null) {
            publishTransportError("蓝牙通道未就绪，请等待连接完成")
            return
        }
        outbound.offer(data)
        processWriteQueue()
    }

    fun clearTransportMessage() {
        _transportMessage.value = null
    }

    fun close() {
        releaseGatt(nextState = BleConnectionState.Idle)
    }

    @SuppressLint("MissingPermission")
    private fun processWriteQueue() {
        if (isWriting.get()) return
        if (!outbound.hasPending()) return
        val gatt = bluetoothGatt ?: run {
            publishTransportError("GATT 已断开")
            outbound.clear()
            return
        }
        val serviceUuid = targetServiceUuid ?: run {
            publishTransportError("未找到 GATT 服务")
            outbound.clear()
            return
        }
        val writeUuid = targetWriteCharacteristicUuid ?: run {
            publishTransportError("未找到写入特征")
            outbound.clear()
            return
        }
        Diag.gauge("queue.pending", outbound.pendingCount().toLong())
        Diag.gauge("queue.clampedFrames", outbound.stats.clamps.toLong())
        Diag.gauge("queue.droppedFrames", outbound.stats.dropped.toLong())
        Diag.gauge("queue.mouseFrames", outbound.stats.mouseFrames.toLong())
        Diag.gauge("queue.wheelFrames", outbound.stats.wheelFrames.toLong())
        val data = outbound.poll(includeMouse = true) ?: outbound.pollSettled() ?: return
        val service = gatt.getService(serviceUuid) ?: run {
            outbound.offerFront(data)
            publishTransportError("GATT 服务不可用")
            return
        }
        val characteristic = service.getCharacteristic(writeUuid) ?: run {
            outbound.offerFront(data)
            publishTransportError("写入特征不可用")
            return
        }

        // ffe1 声明了无应答写就用它。有应答写要等回调，键鼠会卡成一顿一顿。
        val writeType = if (
            !forceResponseWrite &&
            characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0
        ) {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }
        noResponseWrite = writeType == BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        inflightFrame = if (noResponseWrite) null else data

        characteristic.writeType = writeType
        Diag.note(
            "写入类型",
            if (writeType == BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE) "no-response" else "with-response",
        )
        isWriting.set(true)
        val now = System.currentTimeMillis()
        if (lastWriteTime > 0 && now > lastWriteTime) {
            Diag.mark("gatt.writeGapMs", (now - lastWriteTime).toDouble())
        }
        if (now - lastWriteTime > IDLE_RESUME_MS && now - lastBoostTime > PRIORITY_THROTTLE_MS) {
            lastBoostTime = now
            try { gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH) } catch (_: Exception) {}
        }
        lastWriteTime = now
        writeStartTime = System.nanoTime()
        writeCount++
        val paceMs = if (noResponseWrite) activePaceMs else WRITE_TIMEOUT_MS
        mainHandler.removeCallbacks(paceRunnable)
        mainHandler.postDelayed(paceRunnable, paceMs)
        val writeStarted = writeCharacteristic(gatt, characteristic, data, writeType)
        if (!writeStarted) {
            inflightFrame = null
            outbound.offerFront(data)
            // 控制器还没放掉上一帧：退避 4ms 再试，别每 8ms 撞一次空回。
            startSuccessStreak = 0
            busyStreak++
            activePaceMs = (activePaceMs + 2L).coerceAtMost(MAX_PACE_MS)
            Diag.count("gatt.writeBusy")
            Diag.gauge("gatt.paceMs", activePaceMs)
            publishTransportError("GATT 写入启动失败")
            mainHandler.removeCallbacks(paceRunnable)
            // 连着撞满 20 次说明控制器彻底不收，先停 120ms 让它清空队列。
            val delay = if (busyStreak >= 20) {
                busyStreak = 0
                BUSY_COOLDOWN_MS
            } else {
                activePaceMs
            }
            mainHandler.postDelayed(paceRunnable, delay)
        } else {
            busyStreak = 0
            startSuccessStreak++
            if (startSuccessStreak >= 10 && activePaceMs > PACE_MS) {
                activePaceMs -= 1L
                Diag.gauge("gatt.paceMs", activePaceMs)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun releaseHostInput() {
        val gatt = bluetoothGatt ?: return
        if (!channelReady) return
        val service = gatt.getService(targetServiceUuid ?: return) ?: return
        val characteristic = service.getCharacteristic(targetWriteCharacteristicUuid ?: return) ?: return
        val writeType = if (
            characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0
        ) {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }
        val frames = listOf(ByteArray(8), ByteArray(4), ByteArray(2), HidGamepadState().build())
        for (frame in frames) {
            writeCharacteristic(gatt, characteristic, frame, writeType)
        }
    }

    /** 有应答写失败时把这一帧放回去。松手多试几次，按下失败则改发松开，避免键粘住。 */
    private fun failInflightWrite() {
        val failed = inflightFrame ?: return
        inflightFrame = null
        sendFailures++
        val clear = isClearFrame(failed)
        val limit = if (clear) MAX_SEND_RETRIES * 3 else MAX_SEND_RETRIES
        if (sendFailures <= limit) {
            outbound.offerFront(failed)
            return
        }
        sendFailures = 0
        publishTransportError("HID 写入失败")
        if (!clear) clearFrame(failed.size)?.let { outbound.offerFront(it) }
    }

    private fun isClearFrame(data: ByteArray): Boolean = when (data.size) {
        HidConstants.KEYBOARD_REPORT_SIZE -> data.all { it == 0.toByte() }
        HidConstants.MOUSE_REPORT_SIZE -> data.all { it == 0.toByte() }
        CONSUMER_SIZE -> data.all { it == 0.toByte() }
        GAMEPAD_SIZE ->
            data[0] == 0.toByte() &&
                data[1] == 0.toByte() &&
                data[2] == 0.toByte() &&
                (data[3].toInt() and 0x0F) == HidGamepadState.HAT_NEUTRAL
        else -> false
    }

    private fun clearFrame(size: Int): ByteArray? = when (size) {
        HidConstants.KEYBOARD_REPORT_SIZE -> ByteArray(HidConstants.KEYBOARD_REPORT_SIZE)
        HidConstants.MOUSE_REPORT_SIZE -> ByteArray(HidConstants.MOUSE_REPORT_SIZE)
        CONSUMER_SIZE -> ByteArray(CONSUMER_SIZE)
        GAMEPAD_SIZE -> HidGamepadState().build()
        else -> null
    }

    private fun writeCharacteristic(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        data: ByteArray,
        writeType: Int,
    ): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeCharacteristic(characteristic, data, writeType) == BluetoothStatusCodes.SUCCESS
            } else {
                characteristic.value = data
                characteristic.writeType = writeType
                gatt.writeCharacteristic(characteristic)
            }
        } catch (e: Exception) {
            Log.w(TAG, "writeCharacteristic failed", e)
            false
        }
    }

    @SuppressLint("MissingPermission")
    private fun findSuitableCharacteristic(gatt: BluetoothGatt) {
        targetServiceUuid = null
        targetWriteCharacteristicUuid = null
        targetNotifyCharacteristicUuid = null
        channelReady = false

        // USB HID 透传固件固定是 ffe0/ffe1。优先锁这一对，避免选到别的可写特征。
        val bridge = gatt.getService(BRIDGE_SERVICE_UUID)?.getCharacteristic(BRIDGE_CHAR_UUID)
        if (bridge != null && isWritable(bridge)) {
            targetServiceUuid = BRIDGE_SERVICE_UUID
            targetWriteCharacteristicUuid = BRIDGE_CHAR_UUID
            if (isNotifiable(bridge)) {
                targetNotifyCharacteristicUuid = BRIDGE_CHAR_UUID
                enableNotifications(gatt)
            } else {
                markChannelReady()
            }
            Log.d(TAG, "using ffe0/ffe1 props=0x${Integer.toHexString(bridge.properties)}")
            return
        }

        for (service in gatt.services) {
            val writeChar = service.characteristics.firstOrNull { isWritable(it) } ?: continue
            targetServiceUuid = service.uuid
            targetWriteCharacteristicUuid = writeChar.uuid
            val notifyChar = service.characteristics.firstOrNull { isNotifiable(it) }
            if (notifyChar != null) {
                targetNotifyCharacteristicUuid = notifyChar.uuid
                enableNotifications(gatt)
            } else {
                markChannelReady()
            }
            Log.d(TAG, "fallback write ${service.uuid}/${writeChar.uuid}")
            return
        }
        val device = connectedDevice
        _connectionState.value = BleConnectionState.Failed(device, "未找到 ffe1 或可写特征")
    }

    private fun isWritable(char: BluetoothGattCharacteristic): Boolean {
        val props = char.properties
        return props and BluetoothGattCharacteristic.PROPERTY_WRITE != 0 ||
            props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0
    }

    private fun isNotifiable(char: BluetoothGattCharacteristic): Boolean {
        val props = char.properties
        return props and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0 ||
            props and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0
    }

    @SuppressLint("MissingPermission")
    private fun enableNotifications(gatt: BluetoothGatt) {
        val serviceUuid = targetServiceUuid ?: return
        val notifyUuid = targetNotifyCharacteristicUuid ?: return
        val service = gatt.getService(serviceUuid) ?: return
        val notifyChar = service.getCharacteristic(notifyUuid) ?: return

        gatt.setCharacteristicNotification(notifyChar, true)
        val cccd = notifyChar.getDescriptor(UUID.fromString(BleConstants.CCCD_UUID.value))
        if (cccd == null) {
            markChannelReady()
            return
        }
        awaitingCccdWrite = true
        cccd.value = BleConstants.ENABLE_NOTIFICATION_VALUE
        val started = gatt.writeDescriptor(cccd)
        if (!started) {
            awaitingCccdWrite = false
            val device = connectedDevice
            _connectionState.value = BleConnectionState.Failed(device, "CCCD 写入启动失败")
        }
    }

    private fun markChannelReady() {
        val device = connectedDevice ?: return
        if (_connectionState.value !is BleConnectionState.Connecting) return
        connectRetryCount = 0
        channelReady = true
        Diag.event("连接", "通道就绪 ${device.name} / ${device.id}")
        Diag.note("设备", "${device.name} / ${device.id}")
        clearTransportMessage()
        _connectionState.value = BleConnectionState.Connected(device)
        try {
            bluetoothGatt?.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
        } catch (_: Exception) {
        }
        // 不再周期性 reprioritize：每 20s 触发一次协商会与 CH572 拉锯，把 supervision timeout
        // 反复拉到 5s，拖慢断开检测。仅在连接建立与实际写入恢复时请求 HIGH。
        mainHandler.removeCallbacks(reprioritizeRunnable)
    }

    private fun publishTransportError(message: String) {
        Diag.eventThrottled("传输", message)
        Diag.count("gatt.errors")
        _transportMessage.value = message
    }

    @SuppressLint("MissingPermission")
    private fun scheduleReconnect(previousGatt: BluetoothGatt, status: Int) {
        val device = connectedDevice ?: return
        val remote = targetBluetoothDevice ?: return
        connectRetryCount++
        // 释放旧 GATT，但保留目标设备信息用于重连
        mainHandler.removeCallbacks(reprioritizeRunnable)
        mainHandler.removeCallbacks(pendingConnect)
        outbound.clear()
        isWriting.set(false)
        mainHandler.removeCallbacks(paceRunnable)
        channelReady = false
        awaitingCccdWrite = false
        runCatching {
            previousGatt.disconnect()
            previousGatt.close()
        }
        bluetoothGatt = null
        _connectionState.value = BleConnectionState.Connecting(device)
        val backoff = (CONNECT_RETRY_BASE_MS * connectRetryCount)
        mainHandler.postDelayed({
            if (_connectionState.value !is BleConnectionState.Connecting) return@postDelayed
            bluetoothGatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                remote.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
            } else {
                remote.connectGatt(context, false, gattCallback)
            }
            mainHandler.removeCallbacks(connectWatchdog)
            mainHandler.postDelayed(connectWatchdog, CONNECT_TIMEOUT_MS)
        }, backoff)
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            val device = connectedDevice ?: return
            when {
                status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED -> {
                    // 物理连接已建立，移除连接看门狗；后续服务发现不再被 10 秒超时打断
                    mainHandler.removeCallbacks(connectWatchdog)
                    // HID 帧最大 8 字节，默认 MTU 23 足够；不请求大 MTU，避免部分固件不兼容而断开
                    gatt.discoverServices()
                }
                newState == BluetoothProfile.STATE_DISCONNECTED -> {
                    when (_connectionState.value) {
                        is BleConnectionState.Disconnecting -> releaseGatt(nextState = BleConnectionState.Idle)
                        is BleConnectionState.Connecting, is BleConnectionState.Connected -> {
                            // 133/超时等可重试错误：不立刻放弃，按指数退避重连，显著提升弱信号稳定性
                            if (status in RETRYABLE_STATUS && connectRetryCount < CONNECT_RETRY_MAX) {
                                scheduleReconnect(gatt, status)
                            } else if (status != BluetoothGatt.GATT_SUCCESS) {
                                releaseGatt(
                                    nextState = BleConnectionState.Failed(device, "连接已断开: $status"),
                                )
                            } else {
                                releaseGatt(nextState = BleConnectionState.Idle)
                            }
                        }
                        else -> releaseGatt(nextState = BleConnectionState.Idle)
                    }
                }
                status != BluetoothGatt.GATT_SUCCESS -> {
                    _connectionState.value = BleConnectionState.Failed(device, "连接失败: $status")
                    releaseGatt(nextState = null)
                }
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                gatt.discoverServices()
            } else {
                val device = connectedDevice
                releaseGatt(
                    nextState = BleConnectionState.Failed(device, "MTU 协商失败: $status"),
                )
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            val device = connectedDevice ?: return
            if (status == BluetoothGatt.GATT_SUCCESS) {
                findSuitableCharacteristic(gatt)
            } else {
                _connectionState.value = BleConnectionState.Failed(device, "服务发现失败: $status")
            }
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int,
        ) {
            if (!awaitingCccdWrite) return
            awaitingCccdWrite = false
            if (status == BluetoothGatt.GATT_SUCCESS) {
                markChannelReady()
            } else {
                val device = connectedDevice
                _connectionState.value = BleConnectionState.Failed(device, "CCCD 写入失败: $status")
            }
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            // 无应答写只由 paceRunnable 推进。回调只做统计，绝不提前发下一帧：
            // 提前会把写速推到 200+/s，控制器排队溢出会把整条链路压死。
            if (noResponseWrite) {
                Diag.count("gatt.noResponseAcks")
                return
            }
            mainHandler.removeCallbacks(paceRunnable)
            if (!isWriting.compareAndSet(true, false)) return
            if (status == BluetoothGatt.GATT_SUCCESS) {
                if (writeStartTime > 0) {
                    Diag.mark("gatt.blockMs", (System.nanoTime() - writeStartTime) / 1_000_000.0)
                }
                Diag.count("gatt.ackFrames")
                inflightFrame = null
                sendFailures = 0
                clearTransportMessage()
            } else {
                failInflightWrite()
            }
            processWriteQueue()
        }

        @SuppressLint("MissingPermission")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
        ) {
            val data = characteristic.value ?: return
            val hex = data.joinToString(" ") { "%02X".format(it) }
            Log.i("BLE_BENCH", "NOTIFY [${data.size}B]: $hex")

            // 主机 LED 回报（1 字节，或带 Report ID 的 2 字节）：更新锁键状态。
            // 其他长度（8/4/14）是压测/键鼠报文，不在此处理。
            com.app.keyboard.hid.HidLedReport.parse(data)?.let { parsed ->
                _lockState.value = parsed
                Log.d(TAG, "LED report caps=${parsed.capsLock} num=${parsed.numLock} scroll=${parsed.scrollLock}")
            }

            // 匹配序列号计算端到端延迟
            var e2eLatency = -1L
            if (data.isNotEmpty()) {
                val seq = data[0].toInt() and 0xFF
                val sentTime = sentSeqTimes.remove(seq)
                if (sentTime != null) {
                    e2eLatency = (System.nanoTime() - sentTime) / 1_000_000
                    e2eTotalLatency += e2eLatency
                    e2eAckCount++
                }
            }

            _benchmarkState.value = _benchmarkState.value.copy(
                notifyCount = _benchmarkState.value.notifyCount + 1,
                lastNotifyHex = hex,
                lastNotifyTime = System.currentTimeMillis(),
                ackCount = e2eAckCount,
                avgE2eLatencyMs = if (e2eAckCount > 0) e2eTotalLatency.toDouble() / e2eAckCount else 0.0,
            )
        }
    }

    private fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /**
     * 开始压力测试：实时更新 benchmarkState。
     * 交替发送 4 字节和 8 字节随机包，直到 stopBenchmark()。
     */
    fun startBenchmark() {
        if (_connectionState.value !is BleConnectionState.Connected) {
            Log.w("BLE_BENCH", "设备未连接，跳过 benchmark")
            return
        }
        sentSeqTimes.clear()
        e2eTotalLatency = 0L
        e2eAckCount = 0
        _benchmarkState.value = BenchmarkState(
            running = true,
            writeType = if (noResponseWrite) "WriteWithoutResponse" else "WriteWithResponse",
        )
        Thread {
            val rand = java.util.Random(42)
            var count = 0

            fun buildPacket(seq: Int): Pair<Int, ByteArray> {
                val sizeChoices = intArrayOf(2, 4, 8)
                val pktSize = sizeChoices[rand.nextInt(3)]
                val pkt = ByteArray(pktSize).apply {
                    this[0] = seq.toByte()
                    for (i in 1 until pktSize) this[i] = rand.nextInt(256).toByte()
                }
                return pktSize to pkt
            }

            // 单阶段：forceResponse=true 走有应答写并等真实回调，false 走无应答固定节流
            fun runPhase(forceResponse: Boolean, durationMs: Long, tag: String) {
                forceResponseWrite = forceResponse
                val samples = ArrayList<Pair<Int, Long>>()
                val phaseStart = System.nanoTime()
                val deadline = System.currentTimeMillis() + durationMs
                var phaseCount = 0
                var phaseTotal = 0L
                while (_benchmarkState.value.running && System.currentTimeMillis() < deadline) {
                    val seq = count % 256
                    val (pktSize, pkt) = buildPacket(seq)
                    val t1 = System.nanoTime()
                    sentSeqTimes[seq] = t1
                    sendData(pkt)
                    if (forceResponse) {
                        // 有应答：等到 onCharacteristicWrite 把 isWriting 清零，即真实 GATT 往返
                        val waitStart = System.currentTimeMillis()
                        while (isWriting.get() && System.currentTimeMillis() - waitStart < 500) {
                            Thread.sleep(1)
                        }
                    } else {
                        // 无应答：不回调，按固定节奏推进
                        Thread.sleep(PACE_MS)
                    }
                    val t2 = System.nanoTime()
                    val latency = (t2 - t1) / 1_000_000
                    phaseTotal += latency
                    samples.add(pktSize to latency)
                    phaseCount++
                    count++

                    val hex = pkt.joinToString(" ") { "%02X".format(it) }
                    Log.i("BLE_BENCH", "SEND[$tag] #%03d [%dB] %s".format(seq, pkt.size, hex))
                    val newLogs = (_benchmarkState.value.recentLogs +
                        "[$tag] #%03d [%dB] %dms".format(seq, pkt.size, latency)).takeLast(50)
                    _benchmarkState.value = _benchmarkState.value.copy(
                        sentCount = count,
                        writeType = if (forceResponse) "WriteWithResponse" else "WriteWithoutResponse",
                        avgLatencyMs = phaseTotal.toDouble() / phaseCount,
                        recentLogs = newLogs,
                    )
                }
                val elapsedSec = (System.nanoTime() - phaseStart) / 1_000_000_000.0
                printBenchStats(samples, elapsedSec, !forceResponse, tag)
            }

            // 阶段0：低速确定性映射（2B/4B/8B 内容可识别，确认各长度走哪个 HID 端点）
            runMapPhase(intervalMs = 300, durationMs = 12_000)
            // 阶段1：无应答高速（极限吞吐/过载丢包）；阶段2：稳态低速率（真实透传延迟）
            runPhase(forceResponse = false, durationMs = 12_000, tag = "NORESP")
            runSteadyPhase(intervalMs = 50, durationMs = 12_000)
            forceResponseWrite = false
            Log.i("BLE_BENCH", "Benchmark 结束: 共 $count 包, E2E ACK: $e2eAckCount")
        }.start()
    }

    /**
     * 确定性映射测试：低速、内容可识别，按 2B→4B→8B 循环发送，
     * 每个包用固定填充模式，便于在 Mac 各 HID 端点核对长度→接口的对应关系。
     */
    private fun runMapPhase(intervalMs: Long, durationMs: Long) {
        forceResponseWrite = false
        val deadline = System.currentTimeMillis() + durationMs
        var n = 0
        while (_benchmarkState.value.running && System.currentTimeMillis() < deadline) {
            val seq = n % 256
            val pkt = when (n % 3) {
                0 -> byteArrayOf(seq.toByte(), 0x80.toByte())
                1 -> byteArrayOf(seq.toByte(), 0xA1.toByte(), 0xA2.toByte(), 0xA3.toByte())
                else -> byteArrayOf(seq.toByte(), 0xB1.toByte(), 0xB2.toByte(), 0xB3.toByte(),
                    0xB4.toByte(), 0xB5.toByte(), 0xB6.toByte(), 0xB7.toByte())
            }
            sendData(pkt)
            val tag = "MAP${pkt.size}B"
            val hex = pkt.joinToString(" ") { "%02X".format(it) }
            Log.i("BLE_BENCH", "SEND[$tag] #%03d [%dB] %s".format(seq, pkt.size, hex))
            n++
            Thread.sleep(intervalMs)
        }
        Log.i("BLE_BENCH", "MAP 阶段完成: 发送 $n 包")
    }

    /**
     * 稳态透传延迟：只发 2B 包，固定间隔低速发送，使 CH572 HID 转发不积压、不丢包，
     * 此时端到端延迟才是真实的单包透传延迟（BLE 去程 + 固件处理 + USB HID 上报）。
     */
    private fun runSteadyPhase(intervalMs: Long, durationMs: Long) {
        forceResponseWrite = false
        // 等高速阶段的残留回调/缓冲排空
        Thread.sleep(500)
        val phaseStart = System.nanoTime()
        val deadline = System.currentTimeMillis() + durationMs
        var n = 0
        while (_benchmarkState.value.running && System.currentTimeMillis() < deadline) {
            val seq = n % 256
            val pkt = byteArrayOf(seq.toByte(), (0x80 xor seq).toByte())
            sendData(pkt)
            val hex = pkt.joinToString(" ") { "%02X".format(it) }
            Log.i("BLE_BENCH", "SEND[STEADY] #%03d [2B] %s".format(seq, hex))
            n++
            val newLogs = (_benchmarkState.value.recentLogs +
                "[STEADY] #%03d [2B]".format(seq)).takeLast(50)
            _benchmarkState.value = _benchmarkState.value.copy(
                sentCount = _benchmarkState.value.sentCount + 1,
                writeType = "Steady WriteWithoutResponse",
                recentLogs = newLogs,
            )
            Thread.sleep(intervalMs)
        }
        val elapsedSec = (System.nanoTime() - phaseStart) / 1_000_000_000.0
        Log.i("BLE_BENCH", "STEADY 阶段完成: 发送 $n 包, 用时 %.1fs".format(elapsedSec))
    }

    /** 压测延迟分布统计，结果打 logcat 供报告引用 */
    private fun printBenchStats(
        samples: List<Pair<Int, Long>>,
        elapsedSec: Double,
        noResponse: Boolean,
        tag: String,
    ) {
        if (samples.isEmpty()) return
        fun pct(sorted: List<Long>, p: Double): Long {
            val idx = Math.ceil(p * sorted.size).toInt() - 1
            return sorted[Math.max(0, Math.min(idx, sorted.size - 1))]
        }
        fun report(title: String, list: List<Long>) {
            val s = list.sorted()
            Log.i("BLE_BENCH", "STAT|$tag|$title|n=${s.size}|min=${s.first()}|p50=${pct(s, 0.50)}|p95=${pct(s, 0.95)}|p99=${pct(s, 0.99)}|max=${s.last()}|avg=${(s.average()).toInt()}")
        }
        Log.i("BLE_BENCH", "STAT|$tag|MODE|${if (noResponse) "WriteWithoutResponse" else "WriteWithResponse"}|elapsed=${(elapsedSec * 100).toInt() / 100.0}s|rate=${(samples.size / elapsedSec).toInt()}pkt/s")
        report("ALL", samples.map { it.second })
        samples.map { it.first }.distinct().sorted().forEach { size ->
            report("${size}B", samples.filter { it.first == size }.map { it.second })
        }
    }

    fun stopBenchmark() {
        _benchmarkState.value = _benchmarkState.value.copy(running = false)
    }

    companion object {
        private const val TAG = "BleGatt"
        private val BRIDGE_SERVICE_UUID: UUID =
            UUID.fromString("0000ffe0-0000-1000-8000-00805f9b34fb")
        private val BRIDGE_CHAR_UUID: UUID =
            UUID.fromString("0000ffe1-0000-1000-8000-00805f9b34fb")

        private const val REPRIORITIZE_MS = 20_000L
        private const val WRITE_TIMEOUT_MS = 200L
        private const val PACE_MS = 8L
        private const val MAX_PACE_MS = 24L
        private const val BUSY_COOLDOWN_MS = 120L
        private const val MAX_SEND_RETRIES = 8
        private const val CONSUMER_SIZE = 2
        private const val GAMEPAD_SIZE = 14
        private const val IDLE_RESUME_MS = 250L
        private const val PRIORITY_THROTTLE_MS = 2_000L
        private const val CONNECT_SETTLE_MS = 600L
        // 对齐上游 HidConnectionCoordinator：单次 10 秒、最多 3 次、间隔 500ms 递增
        private const val CONNECT_TIMEOUT_MS = 10_000L
        private const val CONNECT_RETRY_MAX = 3
        private const val CONNECT_RETRY_BASE_MS = 500L
        // 133=通用错误, 8=连接超时, 19=远端主动断开, 22=本地关闭
        private val RETRYABLE_STATUS = setOf(8, 19, 22, 133)
    }
}
