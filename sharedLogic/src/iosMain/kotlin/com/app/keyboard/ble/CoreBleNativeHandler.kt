// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble

import com.app.keyboard.ble.model.BleConnectionState
import com.app.keyboard.ble.model.BleDevice
import com.app.keyboard.ble.model.BleScanState
import com.app.keyboard.ble.model.ScanFilter
import com.app.keyboard.ble.model.isTargetDeviceName
import com.app.keyboard.ble.model.passesScanFilter
import com.app.keyboard.ble.model.upsertScan
import com.app.keyboard.hid.HidConstants
import com.app.keyboard.hid.HidGamepadState
import com.app.keyboard.hid.HidOutboundQueue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.CoreBluetooth.CBAdvertisementDataLocalNameKey
import platform.CoreBluetooth.CBCharacteristic
import platform.CoreBluetooth.CBCharacteristicPropertyIndicate
import platform.CoreBluetooth.CBCharacteristicPropertyNotify
import platform.CoreBluetooth.CBCharacteristicPropertyWrite
import platform.CoreBluetooth.CBCharacteristicPropertyWriteWithoutResponse
import platform.CoreBluetooth.CBCharacteristicWriteWithResponse
import platform.CoreBluetooth.CBCharacteristicWriteWithoutResponse
import platform.CoreBluetooth.CBUUID
import platform.CoreBluetooth.CBManagerStatePoweredOn
import platform.CoreBluetooth.CBPeripheral
import platform.CoreBluetooth.CBPeripheralDelegateProtocol
import platform.CoreBluetooth.CBService
import platform.CoreBluetooth.CBCentralManager
import platform.CoreBluetooth.CBCentralManagerDelegateProtocol
import platform.CoreBluetooth.CBCentralManagerScanOptionAllowDuplicatesKey
import platform.CoreBluetooth.CBAdvertisementDataLocalNameKey
import platform.CoreBluetooth.CBAdvertisementDataServiceUUIDsKey
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.NSLog
import platform.Foundation.NSMutableData
import platform.Foundation.NSNumber
import platform.Foundation.NSUUID
import platform.Foundation.appendBytes
import platform.posix.memcpy
import platform.darwin.DISPATCH_TIME_NOW
import platform.darwin.NSObject
import platform.darwin.dispatch_after
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_time

/**
 * 纯 Kotlin/Native 实现的 iOS CoreBluetooth BLE 处理器。
 *
 * 替代旧的 Swift BleManager：扫描 / 连接 / 服务与特征发现 / 写入队列
 * 全部在 Kotlin 侧完成，状态通过 [repository] 回流，与 Android 共用同一套模型。
 * 本桥接只向外设写 HID 报文，不需要使能通知。
 *
 * K/N 不允许同一个类同时继承 Objective-C 类型与 Kotlin 接口，因此 CoreBluetooth
 * 的 delegate 由内部 [CoreBleDelegate]（NSObject 子类）承担，回调转发到本类。
 */
@OptIn(ExperimentalForeignApi::class)
internal class CoreBleNativeHandler : IosBleNativeHandler {

    /** 由 [IosBleRepository] 在构造后回填，用于推送状态。 */
    lateinit var repository: IosBleRepository

    private val delegate = CoreBleDelegate(this)
    private var centralManager: CBCentralManager? = null

    // 监听 app 回到前台，主动刷新蓝牙状态（CBCentralManager 在后台可能不回调状态变化）
    private val didBecomeActiveObserver = platform.Foundation.NSNotificationCenter.defaultCenter.addObserverForName(
        name = platform.UIKit.UIApplicationDidBecomeActiveNotification,
        `object` = null,
        queue = null,
    ) {
        refreshBluetoothState()
    }

    // 监听 app 进入后台，停止轮询
    private val didEnterBackgroundObserver = platform.Foundation.NSNotificationCenter.defaultCenter.addObserverForName(
        name = platform.UIKit.UIApplicationDidEnterBackgroundNotification,
        `object` = null,
        queue = null,
    ) {
        pollingTimer?.invalidate()
        pollingTimer = null
    }

    private var pollingTimer: platform.Foundation.NSTimer? = null
    private var lastKnownEnabled: Boolean? = null

    private fun startPolling() {
        pollingTimer?.invalidate()
        pollingTimer = platform.Foundation.NSTimer.scheduledTimerWithTimeInterval(
            1.0,
            repeats = true,
        ) {
            refreshBluetoothState()
        }
    }

    private fun refreshBluetoothState() {
        val cm = centralManager ?: return
        if (!::repository.isInitialized) return
        val enabled = cm.state == platform.CoreBluetooth.CBManagerStatePoweredOn
        if (lastKnownEnabled != enabled) {
            lastKnownEnabled = enabled
            repository.notifyBluetoothEnabled(enabled)
            if (!enabled) {
                cm.stopScan()
                peripheralMap.clear()
                repository.notifyDevices(emptyList())
                repository.notifyScanState(BleScanState.Idle)
                // 蓝牙关闭时断开当前连接
                val peripheral = activePeripheral
                if (peripheral != null) {
                    cm.cancelPeripheralConnection(peripheral)
                }
                resetSession()
                repository.notifyConnectionState(BleConnectionState.Idle)
            }
        }
    }

    init {
        startPolling()
    }

    private val peripheralMap = mutableMapOf<String, CBPeripheral>()
    private var activePeripheral: CBPeripheral? = null
    private var connectedDevice: BleDevice? = null
    // 连接超时重试：当前尝试次数（0 起）与看门狗令牌（单调递增，回调据此判断是否已失效）
    private var connectAttempt = 0
    private var connectWatchToken = 0

    private var writeCharacteristic: CBCharacteristic? = null
    private var notifyCharacteristic: CBCharacteristic? = null
    private var writeWithoutResponse = false
    private var channelReady = false

    private val outbound = HidOutboundQueue()
    private var isWriting = false
    private var pumpToken = 0
    private var retryArmed = false
    private var settleArmed = false
    private var pendingFrame: ByteArray? = null
    private var sendFailures = 0
    private var staleWrite = false
    private var disconnectFrames: ArrayDeque<ByteArray>? = null

    private var pendingScanDurationMs: Long? = null
    /**
     * 扫描会话令牌。每次 beginScan/stopScan 自增；到期定时器靠它判断自己是否属于当前会话，
     * 避免上一次扫描的收尾把新一次扫描停掉。
     */
    private var scanToken = 0

    init {
        // 立即创建 CBCentralManager，让它异步上报状态，把 isBluetoothEnabled 置位；
        // 否则控制器因 isBluetoothEnabled=false 永远拦在扫描前，形成死锁。
        ensureCentral()
    }

    // region IosBleNativeHandler

    override fun startScan(durationMs: Long) {
        val cm = ensureCentral()
        NSLog("BLEDBG startScan called, state=${cm.state}, durationMs=$durationMs")
        if (cm.state != CBManagerStatePoweredOn) {
            // 蓝牙还在初始化或权限弹窗中：记住本次扫描请求，等 PoweredOn 回调自动开始
            NSLog("BLEDBG startScan deferred: not poweredOn (state=${cm.state}), will auto-start when ready")
            pendingScanDurationMs = durationMs
            repository.notifyScanState(BleScanState.Scanning)
            return
        }

        beginScan(durationMs)
    }

    private fun beginScan(durationMs: Long) {
        val cm = ensureCentral()
        // 关键：先停掉上一次扫描再重新开始。
        // 若上一次扫描还在跑（窗口到期但期间没收到任何广播，timer 缺失时就不会 stopScan），
        // 再调 scanForPeripherals 在 CoreBluetooth 里是**空操作**：会话没重启，
        // 而 AllowDuplicates=false 时本轮已上报过的外设不会再报 → 列表被清空后设备再也回不来。
        // 这正是"打开 App 时没扫到 simple peripheral，之后扫描列表里就再也不显示"的成因。
        if (cm.isScanning()) cm.stopScan()
        scanToken++
        peripheralMap.clear()
        outbound.clear()
        isWriting = false
        pumpToken++
        pendingFrame = null
        sendFailures = 0
        staleWrite = false
        disconnectFrames = null
        writeCharacteristic = null
        writeWithoutResponse = false
        channelReady = false
        repository.notifyDevices(emptyList())
        repository.notifyScanState(BleScanState.Scanning)

        val token = scanToken
        // AllowDuplicates=true：与 Android 行为一致，RSSI 才能持续刷新、列表才能按信号重排；
        // 也顺带绕开 CoreBluetooth"同一轮扫描只报一次"导致的设备消失。
        // BLE 模式只扫接收器提供的桥接服务（0xFFE0）：iOS 侧广播包里往往没有本地名，
        // 只按名字过滤会把设备整条丢掉；按服务过滤既能拿到设备又不混入耳机、鼠标。
        val serviceFilter = if (ScanFilter.restrictToTargetPrefix.value) {
            listOf(CBUUID.UUIDWithString(BRIDGE_SERVICE_UUID_SHORT))
        } else {
            null
        }
        cm.scanForPeripheralsWithServices(
            serviceUUIDs = serviceFilter,
            options = mapOf(CBCentralManagerScanOptionAllowDuplicatesKey to true),
        )
        NSLog("BLEDBG scanForPeripherals issued, isScanning=${cm.isScanning()}")
        // 真正的扫描窗口定时器：到点必须停。原来只在"收到过时广播"时才 stopScan，
        // 窗口结束而期间没有广播就会一直挂着 isScanning=true + UI 永远 Scanning。
        after(durationMs) {
            if (token != scanToken) return@after
            NSLog("BLEDBG scan window elapsed, auto stop")
            stopScan()
        }
    }

    override fun stopScan() {
        scanToken++
        centralManager?.stopScan()
        if (repository.scanState.value is BleScanState.Scanning ||
            repository.scanState.value is BleScanState.Failed
        ) {
            repository.notifyScanState(BleScanState.Idle)
        }
    }

    override fun connect(device: BleDevice) {
        NSLog("BLEDBG connect called id=${device.id} name=${device.name}")
        // 蓝牙未开启时不尝试连接
        val cm = ensureCentral()
        if (cm.state != platform.CoreBluetooth.CBManagerStatePoweredOn) {
            NSLog("BLEDBG connect aborted: bluetooth not poweredOn (state=${cm.state})")
            repository.notifyConnectionState(BleConnectionState.Failed(device, "蓝牙未开启"))
            return
        }
        var peripheral = peripheralMap[device.id]
        if (peripheral == null) {
            // 自动重连场景：外设不在扫描结果里，先按 identifier 从系统 retrieve
            val uuid = NSUUID(uUIDString = device.id)
            if (uuid != null) {
                val retrieved = ensureCentral()
                    .retrievePeripheralsWithIdentifiers(listOf(uuid))
                peripheral = retrieved.firstOrNull() as? CBPeripheral
                if (peripheral != null) peripheralMap[device.id] = peripheral
            }
            NSLog("BLEDBG connect retrieve result peripheral=${peripheral != null}")
        }
        if (peripheral == null) {
            repository.notifyConnectionState(BleConnectionState.Failed(device, "未找到外设"))
            return
        }
        stopScan()
        activePeripheral = peripheral
        connectedDevice = device
        channelReady = false
        peripheral.delegate = delegate
        connectAttempt = 0
        beginConnectAttempt(device, peripheral)
    }

    /**
     * 发起一次连接尝试并启动 10 秒看门狗。超时后按上游 规则重试，最多 3 次。
     */
    private fun beginConnectAttempt(device: BleDevice, peripheral: CBPeripheral) {
        repository.notifyConnectionState(BleConnectionState.Connecting(device))
        ensureCentral().connectPeripheral(peripheral, options = null)
        val token = ++connectWatchToken
        after(CONNECT_TIMEOUT_MS) {
            if (token != connectWatchToken) return@after
            if (repository.connectionState.value !is BleConnectionState.Connecting) return@after
            // 单次连接超时：取消当前挂起的连接
            ensureCentral().cancelPeripheralConnection(peripheral)
            if (connectAttempt + 1 >= CONNECT_MAX_ATTEMPTS) {
                connectWatchToken++
                repository.notifyConnectionState(
                    BleConnectionState.Failed(device, "连接超时，请重试"),
                )
                resetSession()
            } else {
                connectAttempt++
                val retryToken = ++connectWatchToken
                after(CONNECT_RETRY_DELAY_MS * connectAttempt) {
                    if (retryToken != connectWatchToken) return@after
                    val p = activePeripheral ?: return@after
                    beginConnectAttempt(device, p)
                }
            }
        }
    }

    override fun disconnect() {
        // 用户主动断开，连接看门狗立即失效，避免超时回调与断开流程冲突
        connectWatchToken++
        val peripheral = activePeripheral
        val device = connectedDevice
        val characteristic = writeCharacteristic
        if (peripheral != null && characteristic != null && channelReady) {
            outbound.clear()
            isWriting = false
            pumpToken++
            pendingFrame = null
            staleWrite = false
            if (!writeWithoutResponse) {
                disconnectFrames = ArrayDeque(
                    listOf(ByteArray(8), ByteArray(4), ByteArray(2), HidGamepadState().build()),
                )
                if (device != null) {
                    repository.notifyConnectionState(BleConnectionState.Disconnecting(device))
                }
                writeNextDisconnectFrame()
                after(DISCONNECT_RELEASE_MS) {
                    if (disconnectFrames == null) return@after
                    disconnectFrames = null
                    val pendingPeripheral = activePeripheral
                    val pendingDevice = connectedDevice
                    if (pendingPeripheral != null && pendingDevice != null) {
                        ensureCentral().cancelPeripheralConnection(pendingPeripheral)
                    }
                }
                return
            }
            releaseHostInput(peripheral, characteristic)
        }
        if (peripheral != null && device != null) {
            repository.notifyConnectionState(BleConnectionState.Disconnecting(device))
            ensureCentral().cancelPeripheralConnection(peripheral)
        } else {
            resetSession()
            repository.notifyConnectionState(BleConnectionState.Idle)
        }
    }

    override fun sendData(data: ByteArray) {
        if (repository.connectionState.value !is BleConnectionState.Connected) {
            repository.notifyTransportMessage("设备未连接")
            return
        }
        if (!channelReady || writeCharacteristic == null) {
            repository.notifyTransportMessage("蓝牙通道未就绪，请等待连接完成")
            return
        }
        outbound.offer(data)
        // 鼠标攒满一小段再送，避免 1 像素占住 CH572 那条大约 120ms 的链路。键盘立刻发。
        if (data.size == HidConstants.MOUSE_REPORT_SIZE) scheduleRetry(MOUSE_PACE_MS)
        else pumpNow()
    }

    override fun close() {
        stopScan()
        val peripheral = activePeripheral
        if (peripheral != null) {
            ensureCentral().cancelPeripheralConnection(peripheral)
        }
        resetSession()
    }

    // endregion

    // region delegate 回调（由 CoreBleDelegate 转发）

    fun onCentralState(central: CBCentralManager) {
        if (!::repository.isInitialized) return
        NSLog("BLEDBG onCentralState state=${central.state}")
        val enabled = central.state == CBManagerStatePoweredOn
        repository.notifyBluetoothEnabled(enabled)
        if (!enabled) {
            central.stopScan()
            peripheralMap.clear()
            repository.notifyDevices(emptyList())
            repository.notifyScanState(BleScanState.Idle)
            // 蓝牙关闭时断开当前连接
            val peripheral = activePeripheral
            if (peripheral != null) {
                central.cancelPeripheralConnection(peripheral)
            }
            resetSession()
            repository.notifyConnectionState(BleConnectionState.Idle)
        } else {
            // 蓝牙刚就绪：如果用户在就绪前点过扫描，自动开始
            pendingScanDurationMs?.let { duration ->
                pendingScanDurationMs = null
                NSLog("BLEDBG auto-start pending scan after poweredOn")
                beginScan(duration)
            }
        }
    }

    fun onDiscovered(
        central: CBCentralManager,
        peripheral: CBPeripheral,
        advertisementData: Map<Any?, *>,
        rssi: NSNumber,
    ) {
        val id = peripheral.identifier.UUIDString
        val advLocalName = advertisementData[CBAdvertisementDataLocalNameKey] as? String
        NSLog("BLEDBG onDiscovered id=$id advName=$advLocalName name=${peripheral.name} rssi=${rssi.intValue}")
        peripheralMap[id] = peripheral
        val advName = advertisementData[CBAdvertisementDataLocalNameKey] as? String
        val advertisedUuids = (advertisementData[CBAdvertisementDataServiceUUIDsKey] as? List<*>)
            ?.mapNotNull { it as? CBUUID }
            .orEmpty()
        val hasBridgeService = advertisedUuids.any { isUuid(it, BRIDGE_SERVICE_UUID_SHORT) }
        val resolvedName = advName?.takeIf { it.isNotBlank() }
            ?: peripheral.name?.takeIf { it.isNotBlank() }
        // iOS 的广播包通常不带本地名：名字未知但广播里带 0xFFE0 的，就是本项目的接收器。
        val name = resolvedName
            ?: if (hasBridgeService) "XP_" + id.filter { it.isLetterOrDigit() }.take(6) else "Unknown Device"
        // BLE 模式只放行 XP_ 外设；经典蓝牙模式不过滤
        if (!hasBridgeService && !name.passesScanFilter()) return

        val device = BleDevice(
            id = id,
            name = name,
            rssi = rssi.intValue,
            deviceClass = null,
            majorClass = null,
            deviceType = null,
        )
        repository.notifyDevices(repository.scannedDevices.value.upsertScan(device))
    }

    fun onConnected(peripheral: CBPeripheral) {
        // 物理连接已建立，看门狗失效；后续服务发现不再被 10 秒超时打断
        connectWatchToken++
        peripheral.discoverServices(null)
    }

    fun onFailToConnect(peripheral: CBPeripheral, error: NSError?) {
        connectWatchToken++
        val device = connectedDevice
        repository.notifyConnectionState(
            BleConnectionState.Failed(
                device,
                error?.localizedDescription ?: "连接失败",
            ),
        )
        resetSession()
    }

    fun onDisconnected(
        peripheral: CBPeripheral,
        timestamp: Double,
        isReconnecting: Boolean,
        error: NSError?,
    ) {
        connectWatchToken++
        val device = connectedDevice
        val wasExpected = repository.connectionState.value is BleConnectionState.Disconnecting
        resetSession()
        repository.notifyConnectionState(
            if (wasExpected || error == null) {
                BleConnectionState.Idle
            } else {
                BleConnectionState.Failed(device, error.localizedDescription)
            },
        )
    }

    fun onServicesDiscovered(peripheral: CBPeripheral, error: NSError?) {
        if (error != null) {
            repository.notifyConnectionState(
                BleConnectionState.Failed(connectedDevice, error.localizedDescription),
            )
            return
        }
        val services: List<CBService> =
            (peripheral.services ?: emptyList<Any?>()).mapNotNull { it as? CBService }
        val bridge = services.firstOrNull { isBridgeService(it) }
        if (bridge != null && bridge.characteristics() == null) {
            peripheral.discoverCharacteristics(null, bridge)
            return
        }
        if (bridge?.characteristics()?.let { findWritableCharacteristic(it, preferBridge = true) } == true) {
            markChannelReady()
            return
        }
        var requested = false
        for (service in services) {
            val chars = service.characteristics()
            if (chars == null) {
                peripheral.discoverCharacteristics(null, service)
                requested = true
                continue
            }
            if (findWritableCharacteristic(chars, preferBridge = false)) {
                markChannelReady()
                return
            }
        }
        if (!requested) {
            repository.notifyConnectionState(
                BleConnectionState.Failed(connectedDevice, "未找到 ffe1 或可写特征"),
            )
        }
    }

    fun onCharacteristicsDiscovered(
        peripheral: CBPeripheral,
        service: CBService,
        error: NSError?,
    ) {
        if (error != null) {
            repository.notifyConnectionState(
                BleConnectionState.Failed(connectedDevice, error.localizedDescription),
            )
            return
        }
        val chars = service.characteristics() ?: return
        if (findWritableCharacteristic(chars, preferBridge = isBridgeService(service))) {
            enableNotifyIfPresent(peripheral)
            markChannelReady()
            return
        }
        val services = (peripheral.services ?: emptyList<Any?>()).mapNotNull { it as? CBService }
        for (other in services) {
            if (other === service) continue
            val otherChars = other.characteristics()
            if (otherChars == null) {
                peripheral.discoverCharacteristics(null, other)
                return
            }
            if (findWritableCharacteristic(otherChars, preferBridge = isBridgeService(other))) {
                enableNotifyIfPresent(peripheral)
                markChannelReady()
                return
            }
        }
        if (!channelReady) {
            repository.notifyConnectionState(
                BleConnectionState.Failed(connectedDevice, "未找到 ffe1 或可写特征"),
            )
        }
    }

    fun onWrite(peripheral: CBPeripheral, characteristic: CBCharacteristic, error: NSError?) {
        if (disconnectFrames != null) {
            isWriting = false
            pumpToken++
            pendingFrame = null
            writeNextDisconnectFrame()
            return
        }
        if (writeWithoutResponse) return
        if (staleWrite) {
            staleWrite = false
            isWriting = false
            pumpToken++
            pumpNow()
            return
        }
        if (!isWriting) return
        isWriting = false
        pumpToken++
        if (error != null) {
            failInflightWrite(pendingFrame)
        } else {
            sendFailures = 0
            pendingFrame = null
            repository.notifyTransportMessage(null)
        }
        pumpNow()
    }

    fun onReadyToSendWithoutResponse() {
        if (!writeWithoutResponse) return
        isWriting = false
        pumpNow()
    }

    // endregion

    // region internals

    private fun ensureCentral(): CBCentralManager {
        if (centralManager == null) {
            // queue 传 null 表示在主队列回调。
            centralManager = CBCentralManager(delegate = delegate, queue = null)
        }
        return centralManager!!
    }

    override fun showPowerAlert() {
        NSLog("BLUKE: showPowerAlert called")
        // 重新创建 CBCentralManager，带 ShowPowerAlertKey，系统检测到 PoweredOff 会弹窗
        // 弹窗上的"设置"按钮直接打开蓝牙设置页面
        centralManager = CBCentralManager(
            delegate = delegate,
            queue = null,
            options = mapOf(
                platform.CoreBluetooth.CBCentralManagerOptionShowPowerAlertKey to true,
            ),
        )
        peripheralMap.clear()
        activePeripheral = null
    }

    private fun findWritableCharacteristic(chars: List<*>, preferBridge: Boolean): Boolean {
        val writable = chars.mapNotNull { it as? CBCharacteristic }.filter { characteristic ->
            val props = characteristic.properties
            props and CBCharacteristicPropertyWrite != 0uL ||
                props and CBCharacteristicPropertyWriteWithoutResponse != 0uL
        }
        val chosen = if (preferBridge) {
            writable.firstOrNull { isBridgeChar(it) } ?: writable.firstOrNull()
        } else {
            writable.firstOrNull { isBridgeChar(it) } ?: writable.firstOrNull()
        } ?: return false
        writeCharacteristic = chosen
        writeWithoutResponse =
            chosen.properties and CBCharacteristicPropertyWriteWithoutResponse != 0uL
        // 同时找一个可通知/指示特征，用于接收主机回送的 LED 报告。
        notifyCharacteristic = chars.mapNotNull { it as? CBCharacteristic }.firstOrNull { c ->
            c.properties and CBCharacteristicPropertyNotify != 0uL ||
                c.properties and CBCharacteristicPropertyIndicate != 0uL
        }
        return true
    }

    private fun enableNotifyIfPresent(peripheral: CBPeripheral) {
        val characteristic = notifyCharacteristic ?: return
        peripheral.setNotifyValue(true, characteristic)
    }

    /** 收到外设通知：解析主机 LED 报告并回流到仓库。 */
    fun onDidUpdateValue(
        peripheral: CBPeripheral,
        characteristic: CBCharacteristic,
        error: NSError?,
    ) {
        if (error != null) {
            NSLog("BLEDBG didUpdateValue error=${error.localizedDescription}")
            return
        }
        val value = characteristic.value ?: return
        val bytes = ByteArray(value.length.toInt())
        if (bytes.isNotEmpty()) {
            bytes.usePinned { pinned ->
                memcpy(pinned.addressOf(0), value.bytes, value.length)
            }
        }
        com.app.keyboard.hid.HidLedReport.parse(bytes)?.let { state ->
            repository.notifyLockState(state)
        }
    }

    private fun isBridgeService(service: CBService): Boolean = isUuid(service.UUID, BRIDGE_SERVICE_UUID_SHORT)

    private fun isBridgeChar(characteristic: CBCharacteristic): Boolean =
        isUuid(characteristic.UUID, "ffe1")

    private fun isUuid(uuid: CBUUID, short: String): Boolean {
        val text = uuid.UUIDString.lowercase()
        return text == short || text.startsWith("0000$short")
    }

    private fun markChannelReady() {
        val device = connectedDevice ?: return
        if (channelReady) return
        if (repository.connectionState.value !is BleConnectionState.Connecting) return
        channelReady = true
        repository.notifyTransportMessage(null)
        repository.notifyConnectionState(BleConnectionState.Connected(device))
    }

    private fun scheduleRetry(delayMs: Long) {
        if (retryArmed) return
        retryArmed = true
        after(delayMs) {
            retryArmed = false
            pumpNow()
        }
    }

    private fun scheduleSettle() {
        if (settleArmed) return
        settleArmed = true
        after(SETTLE_MS) {
            settleArmed = false
            val peripheral = activePeripheral
            val characteristic = writeCharacteristic
            val idle = !isWriting && !outbound.hasMouse() && !outbound.hasKeyboard()
            if (peripheral != null && characteristic != null && idle &&
                (!writeWithoutResponse || peripheral.canSendWriteWithoutResponse)
            ) {
                val data = outbound.pollSettled()
                if (data != null) writeFrame(peripheral, characteristic, data)
            }
        }
    }

    /** 鼠标一帧带上这段时间的全部位移。CH572 会把间隔拉到约 120ms，不能用更碎的包去占链路。 */
    private fun pumpNow() {
        if (isWriting) return
        val peripheral = activePeripheral ?: return
        val characteristic = writeCharacteristic ?: return
        if (writeWithoutResponse && !peripheral.canSendWriteWithoutResponse) {
            scheduleRetry(MOUSE_RETRY_MS)
            return
        }
        val data = outbound.poll(includeMouse = true) ?: return
        if (!writeWithoutResponse) pendingFrame = data
        writeFrame(peripheral, characteristic, data)
        if (!writeWithoutResponse) return
        // 键盘不等。鼠标留 8ms 把下一段位移攒满再送，避免连续 write 被系统丢掉只剩最后一跳。
        if (outbound.hasKeyboard()) scheduleRetry(0)
        else if (outbound.hasMouse()) scheduleRetry(MOUSE_PACE_MS)
        else scheduleSettle()
    }

    private fun writeNextDisconnectFrame() {
        val frames = disconnectFrames ?: return
        val peripheral = activePeripheral
        val characteristic = writeCharacteristic
        val frame = frames.removeFirstOrNull()
        if (peripheral == null || characteristic == null || frame == null) {
            disconnectFrames = null
            val device = connectedDevice
            if (peripheral != null && device != null) {
                ensureCentral().cancelPeripheralConnection(peripheral)
            }
            return
        }
        isWriting = true
        pendingFrame = frame
        peripheral.writeValue(
            frame.toNSDataBytes(),
            characteristic,
            CBCharacteristicWriteWithResponse,
        )
    }

    private fun releaseHostInput(peripheral: CBPeripheral, characteristic: CBCharacteristic) {
        val frames = listOf(ByteArray(8), ByteArray(4), ByteArray(2), HidGamepadState().build())
        for (frame in frames) {
            if (writeWithoutResponse && !peripheral.canSendWriteWithoutResponse) break
            val type = if (writeWithoutResponse) {
                CBCharacteristicWriteWithoutResponse
            } else {
                CBCharacteristicWriteWithResponse
            }
            peripheral.writeValue(frame.toNSDataBytes(), characteristic, type)
            if (!writeWithoutResponse) break
        }
    }

    private fun writeFrame(peripheral: CBPeripheral, characteristic: CBCharacteristic, data: ByteArray) {
        val nsData: NSData = data.toNSDataBytes()
        if (writeWithoutResponse) {
            peripheral.writeValue(nsData, characteristic, CBCharacteristicWriteWithoutResponse)
            return
        }
        isWriting = true
        peripheral.writeValue(nsData, characteristic, CBCharacteristicWriteWithResponse)
        val token = ++pumpToken
        after(WRITE_TIMEOUT_MS) {
            if (token != pumpToken || !isWriting) return@after
            isWriting = false
            pumpToken++
            staleWrite = true
            failInflightWrite(data)
            after(WRITE_TIMEOUT_MS) {
                if (!staleWrite) return@after
                staleWrite = false
                pumpNow()
            }
        }
    }

    /** 有应答写失败时把这一帧放回去。松手帧多试几次，按下失败则改发松开，避免键粘住。 */
    private fun failInflightWrite(frame: ByteArray?) {
        val failed = frame ?: return
        pendingFrame = null
        sendFailures++
        val clear = isClearFrame(failed)
        val limit = if (clear) MAX_SEND_RETRIES * 3 else MAX_SEND_RETRIES
        if (sendFailures <= limit) {
            outbound.offerFront(failed)
            return
        }
        sendFailures = 0
        repository.notifyTransportMessage("HID 写入失败")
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

    private fun after(delayMs: Long, block: () -> Unit) {
        val whenTime = dispatch_time(DISPATCH_TIME_NOW, delayMs * 1_000_000L)
        dispatch_after(whenTime, dispatch_get_main_queue(), block)
    }

    private companion object {
        /** 接收器桥接服务（0xFFE0）短 UUID */
        private const val BRIDGE_SERVICE_UUID_SHORT = "ffe0"
        private const val MOUSE_RETRY_MS = 4L
        private const val MOUSE_PACE_MS = 15L
        private const val SETTLE_MS = 24L
        private const val WRITE_TIMEOUT_MS = 200L
        private const val DISCONNECT_RELEASE_MS = 500L
        // 对齐上游 HidConnectionCoordinator：单次 10 秒、最多 3 次、间隔 500ms 递增
        private const val CONNECT_TIMEOUT_MS = 10_000L
        private const val CONNECT_MAX_ATTEMPTS = 3
        private const val CONNECT_RETRY_DELAY_MS = 500L
        private const val MAX_SEND_RETRIES = 8
        private const val CONSUMER_SIZE = 2
        private const val GAMEPAD_SIZE = 14
    }

    private fun ByteArray.toNSDataBytes(): NSData {
        val mutable = NSMutableData()
        usePinned { pinned ->
            mutable.appendBytes(pinned.addressOf(0), size.toULong())
        }
        return mutable
    }

    private fun resetSession() {
        outbound.clear()
        isWriting = false
        pumpToken++
        pendingFrame = null
        sendFailures = 0
        staleWrite = false
        disconnectFrames = null
        retryArmed = false
        settleArmed = false
        writeCharacteristic = null
        notifyCharacteristic = null
        writeWithoutResponse = false
        channelReady = false
        activePeripheral = null
        connectedDevice = null
    }

    // endregion
}

/**
 * CoreBluetooth 代理对象（NSObject 子类），仅负责把系统回调转发给纯 Kotlin 的 [outer]。
 */
@OptIn(ExperimentalForeignApi::class)
private class CoreBleDelegate(
    val outer: CoreBleNativeHandler,
) : NSObject(), CBCentralManagerDelegateProtocol, CBPeripheralDelegateProtocol {

    override fun centralManagerDidUpdateState(central: CBCentralManager) {
        outer.onCentralState(central)
    }

    override fun centralManager(
        central: CBCentralManager,
        didDiscoverPeripheral: CBPeripheral,
        advertisementData: Map<Any?, *>,
        RSSI: NSNumber,
    ) {
        outer.onDiscovered(central, didDiscoverPeripheral, advertisementData, RSSI)
    }

    override fun centralManager(
        central: CBCentralManager,
        didConnectPeripheral: CBPeripheral,
    ) {
        outer.onConnected(didConnectPeripheral)
    }

    override fun centralManager(
        central: CBCentralManager,
        didFailToConnectPeripheral: CBPeripheral,
        error: NSError?,
    ) {
        outer.onFailToConnect(didFailToConnectPeripheral, error)
    }

    /** 现代断开签名（iOS 13+，部署目标 18.2），与 3 参数的 didFail 不冲突。 */
    override fun centralManager(
        central: CBCentralManager,
        didDisconnectPeripheral: CBPeripheral,
        timestamp: Double,
        isReconnecting: Boolean,
        error: NSError?,
    ) {
        outer.onDisconnected(didDisconnectPeripheral, timestamp, isReconnecting, error)
    }

    override fun peripheral(peripheral: CBPeripheral, didDiscoverServices: NSError?) {
        outer.onServicesDiscovered(peripheral, didDiscoverServices)
    }

    override fun peripheral(
        peripheral: CBPeripheral,
        didDiscoverCharacteristicsForService: CBService,
        error: NSError?,
    ) {
        outer.onCharacteristicsDiscovered(
            peripheral,
            didDiscoverCharacteristicsForService,
            error,
        )
    }

    @ObjCSignatureOverride
    override fun peripheral(
        peripheral: CBPeripheral,
        didWriteValueForCharacteristic: CBCharacteristic,
        error: NSError?,
    ) {
        outer.onWrite(peripheral, didWriteValueForCharacteristic, error)
    }

    @ObjCSignatureOverride
    override fun peripheral(
        peripheral: CBPeripheral,
        didUpdateValueForCharacteristic: CBCharacteristic,
        error: NSError?,
    ) {
        outer.onDidUpdateValue(peripheral, didUpdateValueForCharacteristic, error)
    }

    override fun peripheralIsReadyToSendWriteWithoutResponse(peripheral: CBPeripheral) {
        outer.onReadyToSendWithoutResponse()
    }
}
