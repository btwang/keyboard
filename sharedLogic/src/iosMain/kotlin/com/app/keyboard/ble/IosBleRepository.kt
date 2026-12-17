// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble

import com.app.keyboard.ble.model.BleConnectionState
import com.app.keyboard.ble.model.BleDevice
import com.app.keyboard.ble.model.BleScanState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.Foundation.NSUserDefaults

/**
 * iOS BLE 仓库：状态在 Kotlin（与 Android 共用模型），底层操作委托 Swift CoreBluetooth。
 * iOS 没有系统级的 bonded devices API，自己保存用户连接过的设备作为 "paired devices"。
 */
class IosBleRepository(
    private val nativeHandler: IosBleNativeHandler,
) : BleRepository {

    private val _isBluetoothEnabled = MutableStateFlow(false)
    private val _scanState = MutableStateFlow<BleScanState>(BleScanState.Idle)
    private val _scannedDevices = MutableStateFlow<List<BleDevice>>(emptyList())
    private val _bondedDevices = MutableStateFlow<List<BleDevice>>(emptyList())
    private val _connectionState = MutableStateFlow<BleConnectionState>(BleConnectionState.Idle)
    private val _transportMessage = MutableStateFlow<String?>(null)

    private val _lockState = MutableStateFlow(com.app.keyboard.hid.HidLockState())

    private val userDefaults = NSUserDefaults.standardUserDefaults

    override val isBluetoothEnabled: StateFlow<Boolean> = _isBluetoothEnabled.asStateFlow()
    override val scanState: StateFlow<BleScanState> = _scanState.asStateFlow()
    override val scannedDevices: StateFlow<List<BleDevice>> = _scannedDevices.asStateFlow()
    override val bondedDevices: StateFlow<List<BleDevice>> = _bondedDevices.asStateFlow()
    override val connectionState: StateFlow<BleConnectionState> = _connectionState.asStateFlow()
    override val transportMessage: StateFlow<String?> = _transportMessage.asStateFlow()
    override val lockState: StateFlow<com.app.keyboard.hid.HidLockState> = _lockState.asStateFlow()

    init {
        loadBondedDevices()
    }

    override fun startScan(durationMs: Long) = nativeHandler.startScan(durationMs)
    override fun stopScan() = nativeHandler.stopScan()
    override fun connect(device: BleDevice) = nativeHandler.connect(device)
    override fun disconnect() = nativeHandler.disconnect()

    override fun removeBondedDevice(device: BleDevice) {
        val current = _bondedDevices.value.toMutableList()
        if (current.removeAll { it.id == device.id }) {
            _bondedDevices.value = current
            runCatching {
                val idsArray = current.map { it.id }
                userDefaults.setObject(idsArray, "bonded_device_ids")
                val namesDict = mutableMapOf<Any?, Any?>()
                current.forEach { namesDict[it.id] = it.name }
                userDefaults.setObject(namesDict, "bonded_device_names")
            }
        }
    }
    override fun sendData(data: ByteArray) = nativeHandler.sendData(data)
    override fun clearTransportMessage() {
        _transportMessage.value = null
    }
    override fun close() = nativeHandler.close()
    override fun showPowerAlert() = nativeHandler.showPowerAlert()

    // region Swift BleManager 回调（同步 Kotlin 状态流）

    fun notifyBluetoothEnabled(enabled: Boolean) {
        _isBluetoothEnabled.value = enabled
    }

    fun notifyScanState(state: BleScanState) {
        _scanState.value = state
    }

    fun notifyDevices(devices: List<BleDevice>) {
        _scannedDevices.value = devices
        // 合并：扫描到的设备如果之前连接过，更新 bondedDevices 里的信息
        updateBondedWithScanned(devices)
    }

    fun notifyConnectionState(state: BleConnectionState) {
        _connectionState.value = state
        // 连接成功后，保存到 bonded devices
        if (state is BleConnectionState.Connected) {
            saveBondedDevice(state.device)
        } else if (state is BleConnectionState.Idle) {
            _lockState.value = com.app.keyboard.hid.HidLockState()
        }
    }

    fun notifyLockState(state: com.app.keyboard.hid.HidLockState) {
        _lockState.value = state
    }

    fun notifyTransportMessage(message: String?) {
        _transportMessage.value = message
    }

    // endregion

    // region 自己管理 bonded devices（iOS 没有系统 API）

    private fun loadBondedDevices() {
        val savedArray = userDefaults.stringArrayForKey("bonded_device_ids") ?: emptyList<Any?>()
        val namesDict = userDefaults.dictionaryForKey("bonded_device_names")
        val devices = savedArray.mapNotNull { item ->
            val id = item as? String ?: return@mapNotNull null
            val name = namesDict?.get(id) as? String ?: return@mapNotNull null
            BleDevice(id = id, name = name, rssi = 0)
        }
        _bondedDevices.value = devices
    }

    private fun saveBondedDevice(device: BleDevice) {
        val current = _bondedDevices.value.toMutableList()
        // 移除已存在的同 id 设备
        current.removeAll { it.id == device.id }
        current.add(0, device)
        // 先更新内存
        _bondedDevices.value = current
        // 再保存到 UserDefaults（失败也不影响内存）
        runCatching {
            val idsArray = current.map { it.id }
            userDefaults.setObject(idsArray, "bonded_device_ids")
            val namesDict = mutableMapOf<Any?, Any?>()
            current.forEach { namesDict[it.id] = it.name }
            userDefaults.setObject(namesDict, "bonded_device_names")
        }
    }

    private fun updateBondedWithScanned(scanned: List<BleDevice>) {
        val current = _bondedDevices.value.toMutableList()
        var changed = false
        for (device in scanned) {
            val index = current.indexOfFirst { it.id == device.id }
            if (index >= 0) {
                // 更新名称
                if (current[index].name != device.name) {
                    current[index] = device
                    changed = true
                }
            }
        }
        if (changed) {
            val idsArray = current.map { it.id }
            userDefaults.setObject(idsArray, "bonded_device_ids")
            val namesDict = mutableMapOf<Any?, Any?>()
            current.forEach { namesDict[it.id] = it.name }
            userDefaults.setObject(namesDict, "bonded_device_names")
            _bondedDevices.value = current
        }
    }

    // endregion
}
