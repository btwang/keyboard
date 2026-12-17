// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble

import com.app.keyboard.ble.model.BleConnectionState
import com.app.keyboard.ble.model.BleDevice
import com.app.keyboard.ble.model.BleScanState
import com.app.keyboard.ble.model.BleSelectionUiState
import com.app.keyboard.ble.model.isTargetDeviceName
import com.app.keyboard.ble.model.ScanFilter
import com.app.keyboard.ble.model.passesScanFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 设备选择页控制器（跨平台共享业务逻辑）。
 *
 * 设计说明：
 * - 不依赖 Android ViewModel / iOS ObservableObject，方便 KMP 双端复用。
 * - 通过 [uiState] 暴露单一不可变 UI 状态，平台 UI 层只负责渲染和转发用户事件。
 */
open class BleDeviceSelectionController(
    public val repository: BleRepository,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
) {

    private val _uiState = MutableStateFlow(BleSelectionUiState())
    val uiState: StateFlow<BleSelectionUiState> = _uiState.asStateFlow()

    /** 压力测试状态（Android 端接入真实数据，iOS 默认空） */
    open val benchmarkState: StateFlow<BenchmarkState> = MutableStateFlow(BenchmarkState())
    open fun startBenchmark() {}
    open fun stopBenchmark() {}

    data class BenchmarkState(
        val running: Boolean = false,
        val sentCount: Int = 0,
        val ackCount: Int = 0,
        val avgLatencyMs: Double = 0.0,
        val avgE2eLatencyMs: Double = 0.0,
        val writeType: String = "",
        val notifyCount: Int = 0,
        val lastNotifyHex: String = "",
        val recentLogs: List<String> = emptyList(),
    )

    private data class BaseState(
        val enabled: Boolean,
        val scanState: BleScanState,
        val devices: List<BleDevice>,
        val connectionState: BleConnectionState,
        val transportMessage: String?,
    )

    /** 当前连接目标 ID（对齐旧版：connectionTargetAddress） */
    private val _connectionTargetId = MutableStateFlow<String?>(null)

    /** 桥接模式激活状态 */
    private val _bridgeActive = MutableStateFlow(false)

    /** HID 输入控制器（API 对齐 BtRemote sendReport，底层走 BLE GATT） */
    val hidController: com.app.keyboard.hid.HidInputController by lazy {
        com.app.keyboard.hid.HidInputController(
            bleRepository = repository,
            wireFormat = com.app.keyboard.hid.HidWireFormat.BOOT_RAW,
            scope = scope,
        )
    }

    init {
        scope.launch {
            val baseFlow = combine(
                repository.isBluetoothEnabled,
                repository.scanState,
                repository.scannedDevices,
                repository.connectionState,
                repository.transportMessage,
            ) { enabled, scanState, devices, connectionState, transportMessage ->
                BaseState(enabled, scanState, devices, connectionState, transportMessage)
            }
            combine(
                baseFlow,
                repository.bondedDevices,
                _connectionTargetId,
                _bridgeActive,
                ScanFilter.restrictToTargetPrefix,
            ) { base, bondedDevices, targetId, bridgeActive, restrictPrefix ->
                BleSelectionUiState(
                    isBluetoothEnabled = base.enabled,
                    scanState = base.scanState,
                    // BLE 模式只透出 XP_ 外设；经典蓝牙 HID 模式放行全部设备
                    // 保持发现顺序（新设备追加），不做 RSSI 排序，避免列表持续抖动
                    devices = base.devices
                        .filter { it.name.passesScanFilter() },
                    bondedDevices = bondedDevices.filter { it.name.passesScanFilter() },
                    connectionState = base.connectionState,
                    connectionTargetId = targetId,
                    statusMessage = resolveStatusMessage(
                        base.scanState,
                        base.connectionState,
                        base.transportMessage,
                    ),
                    transportMessage = base.transportMessage,
                    bridgeActive = bridgeActive,
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    /** 页面进入时调用：若蓝牙已开启则自动开始扫描 */
    fun onScreenVisible() {
        if (repository.isBluetoothEnabled.value) {
            startScan()
        }
    }

    /** 页面离开时调用：停止扫描，避免后台耗电 */
    fun onScreenHidden() {
        repository.stopScan()
    }

    /** 开始扫描附近 BLE 设备 */
    fun startScan() {
        // 不在此处拦截 isBluetoothEnabled：iOS 首次启动时 CBCentralManager 异步初始化，
        // native handler 会在 PoweredOn 回调时自动开始 pending 扫描。
        repository.startScan()
    }

    /** 停止扫描 */
    fun stopScan() {
        repository.stopScan()
    }

    /** 连接用户选中的设备 */
    fun connect(device: BleDevice) {
        repository.stopScan()
        _connectionTargetId.value = device.id
        // CH572/Simple Peripheral 走 BLE GATT 桥接模式
        _bridgeActive.value = device.name.contains("simple", ignoreCase = true) ||
            device.name.contains("peripheral", ignoreCase = true) ||
            device.name.contains("ch572", ignoreCase = true)
        repository.connect(device)
    }

    /** 取消连接或断开已连接设备 */
    fun disconnect() {
        repository.disconnect()
        // 主动断开后清除连接目标和桥接状态（对齐旧版：行为）
        _connectionTargetId.value = null
        _bridgeActive.value = false
    }

    /** 从已配对列表移除设备（仅移除 App 内记录，不改变系统级配对） */
    fun removeBondedDevice(device: com.app.keyboard.ble.model.BleDevice) {
        repository.removeBondedDevice(device)
    }

    /** 释放控制器，避免内存泄漏 */
    fun close() {
        repository.close()
        scope.cancel()
    }

    private fun resolveStatusMessage(
        scanState: BleScanState,
        connectionState: BleConnectionState,
        transportMessage: String?,
    ): String? {
        return when (connectionState) {
            is BleConnectionState.Connecting ->
                "正在连接 ${connectionState.device.name}..."
            is BleConnectionState.Disconnecting ->
                "正在断开 ${connectionState.device.name}..."
            is BleConnectionState.Failed ->
                connectionState.message
            is BleConnectionState.Connected ->
                transportMessage ?: "已连接 ${connectionState.device.name}"
            else -> when {
                transportMessage != null -> transportMessage
                scanState is BleScanState.Scanning -> "正在扫描附近设备..."
                scanState is BleScanState.Failed -> scanState.message
                else -> null
            }
        }
    }
}
