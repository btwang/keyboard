// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble

import com.app.keyboard.prefs.appPrefs

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.app.keyboard.ble.model.BleConnectionState
import com.app.keyboard.ble.model.BleDevice
import com.app.keyboard.hid.HidGamepadState
import com.app.keyboard.hid.HidOutboundQueue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executors

/**
 * 经典蓝牙 HID Device 客户端（手机作为 HID 外设，电脑/手机作为 HID Host）。
 *
 * 流程：getProfileProxy(HID_DEVICE) → registerApp(复合描述符) → onAppStatusChanged(true)
 *      → hid.connect(device) → onConnectionStateChanged(STATE_CONNECTED) → sendReport。
 *
 * 与 BLE GATT 的差异：Report ID 由系统栈在 sendReport 时处理，这里只按报文长度选 ID。
 */
internal class AndroidClassicHidClient(
    private val context: Context,
) {
    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter = bluetoothManager?.adapter

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val callbackExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val outbound = HidOutboundQueue()
    private var hidSending = false
    private var sendFailures = 0

    private var hidDevice: BluetoothHidDevice? = null
    private var proxyDeferred: CompletableDeferred<BluetoothHidDevice>? = null
    private var registerDeferred: CompletableDeferred<Boolean>? = null
    private var connectDeferred: CompletableDeferred<Boolean>? = null
    private var bondDeferred: CompletableDeferred<Boolean>? = null
    private var remoteDevice: BluetoothDevice? = null
    private var registered = false
    private var audioSweepAddress: String? = null

    private val _connectionState = MutableStateFlow<BleConnectionState>(BleConnectionState.Idle)
    val connectionState: StateFlow<BleConnectionState> = _connectionState.asStateFlow()

    private val _transportMessage = MutableStateFlow<String?>(null)
    val transportMessage: StateFlow<String?> = _transportMessage.asStateFlow()

    private val _lockState = MutableStateFlow(com.app.keyboard.hid.HidLockState())
    val lockState: StateFlow<com.app.keyboard.hid.HidLockState> = _lockState.asStateFlow()

    @SuppressLint("MissingPermission")
    fun connect(device: BleDevice) {
        if (!hasConnectPermission()) {
            _connectionState.value = BleConnectionState.Failed(device, "缺少蓝牙连接或广播权限")
            return
        }
        val btDevice = adapter?.getRemoteDevice(device.id) ?: run {
            _connectionState.value = BleConnectionState.Failed(device, "无法获取蓝牙设备")
            return
        }
        remoteDevice = btDevice
        connectDeferred = null
        _connectionState.value = BleConnectionState.Connecting(device)

        scope.launch {
            try {
                val hid = ensureProxy() ?: run {
                    _connectionState.value = BleConnectionState.Failed(device, "本机不支持 HID Device 角色")
                    return@launch
                }
                if (!ensureRegistered(hid)) {
                    _connectionState.value = BleConnectionState.Failed(device, "HID 应用注册失败")
                    return@launch
                }
                // 未配对先配对：未加密链路上 macOS 会注册 HID 设备但不产生输入
                if (!ensureBonded(btDevice)) {
                    _connectionState.value = BleConnectionState.Failed(device, "配对失败或被拒绝，请重试")
                    return@launch
                }
                // 对齐上游：单次 10 秒超时，最多 3 次，间隔 500ms 递增
                var connected = false
                var commandRejected = false
                for (attempt in 1..CONNECT_MAX_ATTEMPTS) {
                    val deferred = CompletableDeferred<Boolean>()
                    connectDeferred = deferred
                    val commandAccepted = try {
                        hid.connect(btDevice)
                    } catch (e: Exception) {
                        Log.e(TAG, "connect command failed", e)
                        false
                    }
                    if (!commandAccepted) {
                        commandRejected = true
                        break
                    }
                    val ok = withTimeoutOrNull(CONNECT_TIMEOUT_MS) { deferred.await() } == true
                    if (ok) {
                        connected = true
                        break
                    }
                    if (attempt < CONNECT_MAX_ATTEMPTS) {
                        delay(CONNECT_RETRY_DELAY_MS * attempt)
                    }
                }
                if (connected) {
                    _transportMessage.value = null
                    _connectionState.value = BleConnectionState.Connected(device)
                    // 清掉可能残留的键盘/鼠标状态
                    safeSendReport(btDevice, REPORT_KEYBOARD, ByteArray(8))
                    safeSendReport(btDevice, REPORT_MOUSE, ByteArray(4))
                    keepPhoneAudio(btDevice)
                } else if (commandRejected) {
                    _connectionState.value = BleConnectionState.Failed(device, "连接命令被拒绝")
                } else if (_connectionState.value is BleConnectionState.Connecting) {
                    _connectionState.value = BleConnectionState.Failed(device, "连接超时，请重试")
                }
            } catch (e: Exception) {
                Log.e(TAG, "connect failed", e)
                _connectionState.value = BleConnectionState.Failed(device, "连接异常: ${e.message}")
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        val current = _connectionState.value
        val device = when (current) {
            is BleConnectionState.Connected -> current.device
            is BleConnectionState.Connecting -> current.device
            else -> null
        }
        val btDevice = remoteDevice
        val hid = hidDevice
        if (current is BleConnectionState.Connected && btDevice != null) {
            mainHandler.removeCallbacks(pumpRunnable)
            releaseHostInput(btDevice)
        }
        if (device != null && btDevice != null && hid != null) {
            _connectionState.value = BleConnectionState.Disconnecting(device)
            try {
                hid.disconnect(btDevice)
            } catch (e: Exception) {
                Log.e(TAG, "disconnect command failed", e)
            }
        }
        _connectionState.value = BleConnectionState.Idle
        connectDeferred = null
        audioSweepAddress = null
        outbound.clear()
        mainHandler.removeCallbacks(pumpRunnable)
    }

    /**
     * 主机连上 HID 后常会接着抢 A2DP / Headset，把手机外放切走。
     * 设置打开时，对同一台主机做几次断开，把音频留在手机上。
     */
    @SuppressLint("MissingPermission")
    private fun keepPhoneAudio(device: BluetoothDevice) {
        val enabled = appPrefs(context)
            .getBoolean(PREF_DISCONNECT_AUDIO, false)
        if (!enabled || audioSweepAddress == device.address) return
        audioSweepAddress = device.address
        val bt = adapter ?: return
        scope.launch {
            repeat(3) { sweep ->
                delay(if (sweep == 0) 500L else 1_500L)
                if (audioSweepAddress != device.address) return@launch
                disconnectAudioProfile(bt, device, BluetoothProfile.A2DP, sweep, "A2DP")
                disconnectAudioProfile(bt, device, BluetoothProfile.HEADSET, sweep, "Headset")
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun disconnectAudioProfile(
        bt: BluetoothAdapter,
        device: BluetoothDevice,
        profile: Int,
        sweep: Int,
        label: String,
    ) {
        bt.getProfileProxy(context, object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(connectedProfile: Int, proxy: BluetoothProfile) {
                try {
                    val disconnect = proxy.javaClass.getMethod("disconnect", BluetoothDevice::class.java)
                    val success = disconnect.invoke(proxy, device) as Boolean
                    Log.d(TAG, "Sweep $sweep: disconnected $label success=$success")
                } catch (e: Exception) {
                    Log.d(TAG, "Sweep $sweep: no $label profile to disconnect")
                } finally {
                    bt.closeProfileProxy(profile, proxy)
                }
            }

            override fun onServiceDisconnected(connectedProfile: Int) = Unit
        }, profile)
    }

    /** 按报文长度路由到对应 Report ID：8=键盘、4=鼠标、2=Consumer。 */
    fun sendData(data: ByteArray) {
        if (_connectionState.value !is BleConnectionState.Connected) {
            _transportMessage.value = "设备未连接"
            return
        }
        outbound.offer(data)
        if (!hidSending) mainHandler.post(pumpRunnable)
    }

    private val pumpRunnable = Runnable { pumpReports() }

    @SuppressLint("MissingPermission")
    private fun pumpReports() {
        if (hidSending) return
        if (_connectionState.value !is BleConnectionState.Connected) return
        val btDevice = remoteDevice ?: return
        val data = outbound.poll(includeMouse = true) ?: outbound.pollSettled() ?: return
        val reportId = when (data.size) {
            KEYBOARD_SIZE -> REPORT_KEYBOARD
            MOUSE_SIZE -> REPORT_MOUSE
            GAMEPAD_SIZE -> REPORT_GAMEPAD
            CONSUMER_SIZE -> REPORT_CONSUMER
            else -> {
                Log.w(TAG, "未知报文长度 ${data.size}，丢弃")
                mainHandler.post(pumpRunnable)
                return
            }
        }
        hidSending = true
        val ok = safeSendReport(btDevice, reportId, data)
        hidSending = false
        if (!ok) {
            sendFailures++
            val clear = isClearFrame(data)
            val limit = if (clear) MAX_SEND_RETRIES * 3 else MAX_SEND_RETRIES
            if (sendFailures <= limit) {
                outbound.offerFront(data)
                mainHandler.postDelayed(pumpRunnable, SEND_RETRY_MS)
                return
            }
            sendFailures = 0
            _transportMessage.value = "HID 发送失败"
            // 按下没发出去时补一帧全松开，避免电脑上还留着上一颗键。
            if (!clear) clearFrame(data.size)?.let { outbound.offerFront(it) }
        } else {
            sendFailures = 0
            _transportMessage.value = null
        }
        if (outbound.hasPending()) mainHandler.postDelayed(pumpRunnable, SEND_PACE_MS)
    }

    fun clearTransportMessage() {
        _transportMessage.value = null
    }

    private fun isClearFrame(data: ByteArray): Boolean = when (data.size) {
        KEYBOARD_SIZE -> data.all { it == 0.toByte() }
        MOUSE_SIZE -> data.all { it == 0.toByte() }
        CONSUMER_SIZE -> data.all { it == 0.toByte() }
        GAMEPAD_SIZE ->
            data[0] == 0.toByte() &&
                data[1] == 0.toByte() &&
                data[2] == 0.toByte() &&
                (data[3].toInt() and 0x0F) == HidGamepadState.HAT_NEUTRAL
        else -> false
    }

    private fun clearFrame(size: Int): ByteArray? = when (size) {
        KEYBOARD_SIZE -> ByteArray(KEYBOARD_SIZE)
        MOUSE_SIZE -> ByteArray(MOUSE_SIZE)
        CONSUMER_SIZE -> ByteArray(CONSUMER_SIZE)
        GAMEPAD_SIZE -> HidGamepadState().build()
        else -> null
    }

    @SuppressLint("MissingPermission")
    fun close() {
        val hid = hidDevice
        if (hid != null) {
            try {
                if (registered) hid.unregisterApp()
            } catch (e: Exception) {
                Log.e(TAG, "unregisterApp failed", e)
            }
            try {
                adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hid)
            } catch (e: Exception) {
                Log.e(TAG, "closeProfileProxy failed", e)
            }
        }
        hidDevice = null
        registered = false
        proxyDeferred = null
        registerDeferred = null
        connectDeferred = null
        bondDeferred = null
        remoteDevice = null
        outbound.clear()
        mainHandler.removeCallbacks(pumpRunnable)
        _connectionState.value = BleConnectionState.Idle
        callbackExecutor.shutdownNow()
    }

    // ------------------------------------------------------------- 内部

    @SuppressLint("MissingPermission")
    private suspend fun ensureProxy(): BluetoothHidDevice? {
        hidDevice?.let { return it }
        val deferred = CompletableDeferred<BluetoothHidDevice>()
        proxyDeferred = deferred
        val accepted = try {
            adapter?.getProfileProxy(context, profileListener, BluetoothProfile.HID_DEVICE) == true
        } catch (e: Exception) {
            Log.e(TAG, "getProfileProxy failed", e)
            false
        }
        if (!accepted) return null
        return withTimeoutOrNull(PROXY_TIMEOUT_MS) { deferred.await() }
    }

    @SuppressLint("MissingPermission")
    private suspend fun ensureRegistered(hid: BluetoothHidDevice): Boolean {
        if (registered) return true
        val deferred = CompletableDeferred<Boolean>()
        registerDeferred = deferred
        val settings = try {
            BluetoothHidDeviceAppSdpSettings(
                "Keyboard",
                "Wireless Controller Combo",
                "Keyboard",
                BluetoothHidDevice.SUBCLASS1_COMBO,
                ClassicHidDescriptor.bytes,
            )
        } catch (e: Exception) {
            Log.e(TAG, "build SDP settings failed", e)
            return false
        }

        // 先清理可能残留的注册（对齐 旧版：registerApp 对残留 SDP 会同步返回 false），
        // 再带退避重试。registerApp 一旦返回 true 立即停止重试。
        var accepted = false
        for (attempt in 0 until MAX_REGISTER_ATTEMPTS) {
            if (attempt > 0) {
                try { hid.unregisterApp() } catch (_: Exception) {}
                kotlinx.coroutines.delay(REGISTER_RETRY_DELAY_MS)
            }
            accepted = try {
                val r = hid.registerApp(settings, null, null, callbackExecutor, hidCallback)
                Log.d(TAG, "registerApp attempt=${attempt + 1} returned $r")
                r
            } catch (e: Exception) {
                Log.e(TAG, "registerApp failed", e)
                false
            }
            if (accepted) break
            try { hid.unregisterApp() } catch (_: Exception) {}
            kotlinx.coroutines.delay(REGISTER_RETRY_DELAY_MS)
        }
        if (!accepted) return false
        val result = withTimeoutOrNull(REGISTER_TIMEOUT_MS) { deferred.await() }
        Log.d(TAG, "register await result=$result")
        return result == true
    }

    @SuppressLint("MissingPermission")
    private suspend fun ensureBonded(device: BluetoothDevice): Boolean {
        if (device.bondState == BluetoothDevice.BOND_BONDED) return true
        _transportMessage.value = "正在与 ${device.name ?: device.address} 配对，请在电脑上确认"
        val deferred = CompletableDeferred<Boolean>()
        bondDeferred = deferred
        val filter = IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(bondReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                context.registerReceiver(bondReceiver, filter)
            }
        } catch (e: Exception) {
            Log.e(TAG, "register bond receiver failed", e)
            bondDeferred = null
            return false
        }
        val started = try {
            device.createBond()
        } catch (e: Exception) {
            Log.e(TAG, "createBond failed", e)
            false
        }
        if (!started) {
            try { context.unregisterReceiver(bondReceiver) } catch (_: Exception) {}
            bondDeferred = null
            return false
        }
        return try {
            withTimeoutOrNull(BOND_TIMEOUT_MS) { deferred.await() } == true
        } finally {
            try { context.unregisterReceiver(bondReceiver) } catch (_: Exception) {}
        }
    }

    private val bondReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action != BluetoothDevice.ACTION_BOND_STATE_CHANGED) return
            val dev = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
            }
            if (dev == null || dev.address != remoteDevice?.address) return
            val state = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.BOND_NONE)
            Log.d(TAG, "bond state=$state device=${dev.address}")
            when (state) {
                BluetoothDevice.BOND_BONDED -> {
                    bondDeferred?.complete(true)
                    bondDeferred = null
                }
                BluetoothDevice.BOND_NONE -> {
                    bondDeferred?.complete(false)
                    bondDeferred = null
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun releaseHostInput(device: BluetoothDevice) {
        safeSendReport(device, REPORT_KEYBOARD, ByteArray(KEYBOARD_SIZE))
        safeSendReport(device, REPORT_MOUSE, ByteArray(MOUSE_SIZE))
        safeSendReport(device, REPORT_CONSUMER, ByteArray(CONSUMER_SIZE))
        safeSendReport(device, REPORT_GAMEPAD, HidGamepadState().build())
    }

    private fun safeSendReport(device: BluetoothDevice, id: Int, data: ByteArray): Boolean {
        val hid = hidDevice ?: return false
        return try {
            hid.sendReport(device, id, data)
        } catch (e: Exception) {
            Log.e(TAG, "sendReport id=$id failed", e)
            false
        }
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        @SuppressLint("MissingPermission")
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            val hid = proxy as? BluetoothHidDevice ?: return
            hidDevice = hid
            proxyDeferred?.complete(hid)
            proxyDeferred = null
            Log.d(TAG, "HID Device profile proxy obtained")
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            hidDevice = null
            registered = false
            _connectionState.value = BleConnectionState.Idle
            Log.d(TAG, "HID Device profile proxy disconnected")
        }
    }

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, isRegistered: Boolean) {
            super.onAppStatusChanged(pluggedDevice, isRegistered)
            registered = isRegistered
            Log.d(TAG, "onAppStatusChanged registered=$isRegistered")
            registerDeferred?.let {
                if (isRegistered) {
                    it.complete(true)
                    registerDeferred = null
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
            super.onConnectionStateChanged(device, state)
            Log.d(TAG, "onConnectionStateChanged state=$state device=${device.address}")
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connectDeferred?.complete(true)
                    connectDeferred = null
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    connectDeferred = null
                    _lockState.value = com.app.keyboard.hid.HidLockState()
                    if (_connectionState.value !is BleConnectionState.Idle) {
                        _connectionState.value = BleConnectionState.Idle
                    }
                }
            }
        }

        override fun onInterruptData(device: BluetoothDevice, reportId: Byte, data: ByteArray) {
            super.onInterruptData(device, reportId, data)
            Log.d(TAG, "interruptData id=$reportId length=${data.size}")
            if (reportId == REPORT_KEYBOARD.toByte()) {
                com.app.keyboard.hid.HidLedReport.parse(data)?.let { _lockState.value = it }
            }
        }

        override fun onSetReport(device: BluetoothDevice, type: Byte, id: Byte, data: ByteArray) {
            super.onSetReport(device, type, id, data)
            Log.d(TAG, "setReport type=$type id=$id length=${data.size}")
            if (type == BluetoothHidDevice.REPORT_TYPE_OUTPUT && id == REPORT_KEYBOARD.toByte()) {
                com.app.keyboard.hid.HidLedReport.parse(data)?.let { _lockState.value = it }
            }
            try {
                hidDevice?.reportError(device, BluetoothHidDevice.ERROR_RSP_SUCCESS)
            } catch (e: Exception) {
                Log.e(TAG, "reportError failed: $e")
            }
        }
    }

    private fun hasConnectPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val connect = context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED
        val advertise = context.checkSelfPermission(Manifest.permission.BLUETOOTH_ADVERTISE) ==
            PackageManager.PERMISSION_GRANTED
        return connect && advertise
    }

    companion object {
        private const val TAG = "ClassicHid"
                private const val PREF_DISCONNECT_AUDIO = "disconnect_audio_profiles"

        private const val REPORT_KEYBOARD = 1
        private const val REPORT_MOUSE = 2
        private const val REPORT_GAMEPAD = 3
        private const val REPORT_CONSUMER = 4

        private const val KEYBOARD_SIZE = 8
        private const val MOUSE_SIZE = 4
        private const val GAMEPAD_SIZE = 14
        private const val CONSUMER_SIZE = 2

        private const val PROXY_TIMEOUT_MS = 8_000L
        private const val REGISTER_TIMEOUT_MS = 8_000L
        private const val BOND_TIMEOUT_MS = 30_000L
        // 对齐上游 HidConnectionCoordinator：单次 10 秒、最多 3 次、间隔 500ms 递增
        private const val CONNECT_TIMEOUT_MS = 10_000L
        private const val CONNECT_MAX_ATTEMPTS = 3
        private const val CONNECT_RETRY_DELAY_MS = 500L
        private const val MAX_REGISTER_ATTEMPTS = 4
        private const val REGISTER_RETRY_DELAY_MS = 400L
        private const val SEND_PACE_MS = 4L
        private const val SEND_RETRY_MS = 10L
        private const val MAX_SEND_RETRIES = 8
    }
}
