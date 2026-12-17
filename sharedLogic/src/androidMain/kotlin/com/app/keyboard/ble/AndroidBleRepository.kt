// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.os.Build
import com.app.keyboard.ble.model.BleConnectionState
import com.app.keyboard.ble.model.BleDevice
import com.app.keyboard.ble.model.BleScanState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Android 蓝牙仓库：组合扫描器、BLE GATT 客户端与经典 HID 客户端。
 *
 * 按设备传输类型路由：
 * - BLE（DEVICE_TYPE_LE）→ [AndroidBleGattClient]
 * - 经典/双模（DEVICE_TYPE_CLASSIC / DUAL）→ [AndroidClassicHidClient]
 */
public class AndroidBleRepository(
    private val appContext: Context,
) : BleRepository {

    private val scanner = AndroidBleScanner(appContext)
    public val gattClient = AndroidBleGattClient(appContext)
    private val classicHidClient = AndroidClassicHidClient(appContext)

    private val mergeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val bluetoothManager =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

    private val _bondedDevices = MutableStateFlow<List<BleDevice>>(emptyList())
    override val bondedDevices: StateFlow<List<BleDevice>> = _bondedDevices.asStateFlow()

    override val isBluetoothEnabled: StateFlow<Boolean> = scanner.isBluetoothEnabled
    override val scanState: StateFlow<BleScanState> = scanner.scanState
    override val scannedDevices: StateFlow<List<BleDevice>> = scanner.scannedDevices

    private val _connectionState = MutableStateFlow<BleConnectionState>(BleConnectionState.Idle)
    override val connectionState: StateFlow<BleConnectionState> = _connectionState.asStateFlow()

    private val _transportMessage = MutableStateFlow<String?>(null)
    override val transportMessage: StateFlow<String?> = _transportMessage.asStateFlow()

    private val _lockState = MutableStateFlow(com.app.keyboard.hid.HidLockState())
    override val lockState: StateFlow<com.app.keyboard.hid.HidLockState> = _lockState.asStateFlow()

    init {
        refreshBondedDevices()
        // 合并两条传输的连接状态：collector 是 activeTransport 的唯一权威，
        // 非 Idle 仅在该通道为活动通道时接受；活动通道回到 Idle 时复位。
        mergeScope.launch {
            gattClient.connectionState.collect { state ->
                if (state is BleConnectionState.Idle) {
                    if (activeTransport == TRANSPORT_GATT) {
                        activeTransport = TRANSPORT_NONE
                        _connectionState.value = BleConnectionState.Idle
                    }
                } else if (activeTransport == TRANSPORT_GATT) {
                    _connectionState.value = state
                }
            }
        }
        mergeScope.launch {
            classicHidClient.connectionState.collect { state ->
                if (state is BleConnectionState.Idle) {
                    if (activeTransport == TRANSPORT_CLASSIC) {
                        activeTransport = TRANSPORT_NONE
                        _connectionState.value = BleConnectionState.Idle
                    }
                } else if (activeTransport == TRANSPORT_CLASSIC) {
                    _connectionState.value = state
                }
            }
        }
        mergeScope.launch {
            gattClient.transportMessage.collect { msg ->
                if (msg != null) {
                    if (activeTransport == TRANSPORT_GATT) _transportMessage.value = msg
                } else if (activeTransport == TRANSPORT_GATT ||
                    activeTransport == TRANSPORT_NONE
                ) {
                    _transportMessage.value = null
                }
            }
        }
        mergeScope.launch {
            classicHidClient.transportMessage.collect { msg ->
                if (msg != null) {
                    if (activeTransport == TRANSPORT_CLASSIC) _transportMessage.value = msg
                } else if (activeTransport == TRANSPORT_CLASSIC ||
                    activeTransport == TRANSPORT_NONE
                ) {
                    _transportMessage.value = null
                }
            }
        }
        mergeScope.launch {
            gattClient.lockState.collect { state ->
                if (activeTransport == TRANSPORT_GATT) _lockState.value = state
            }
        }
        mergeScope.launch {
            classicHidClient.lockState.collect { state ->
                if (activeTransport == TRANSPORT_CLASSIC) _lockState.value = state
            }
        }
    }

    @Volatile
    private var activeTransport: Int = TRANSPORT_NONE

    override fun startScan(durationMs: Long) {
        refreshBondedDevices()
        scanner.startScan(durationMs)
    }

    override fun stopScan() {
        refreshBondedDevices()
        scanner.stopScan()
    }

    override fun connect(device: BleDevice) {
        refreshBondedDevices()
        if (useClassicHid(device)) {
            gattClient.disconnect()
            activeTransport = TRANSPORT_CLASSIC
            classicHidClient.connect(device)
        } else {
            classicHidClient.disconnect()
            activeTransport = TRANSPORT_GATT
            gattClient.connect(device)
        }
    }

    override fun disconnect() {
        // 仅转发到活动通道；activeTransport 与对外 Idle 由对应 collector 在通道回到 Idle 时复位
        when (activeTransport) {
            TRANSPORT_GATT -> gattClient.disconnect()
            TRANSPORT_CLASSIC -> classicHidClient.disconnect()
            else -> {
                gattClient.disconnect()
                classicHidClient.disconnect()
            }
        }
    }

    override fun removeBondedDevice(device: BleDevice) {
        // Android 端 bonded 设备来自系统配对，App 不删除系统级配对，这里不做处理
    }

    override fun sendData(data: ByteArray) {
        when (activeTransport) {
            TRANSPORT_GATT -> gattClient.sendData(data)
            TRANSPORT_CLASSIC -> classicHidClient.sendData(data)
        }
    }

    override fun clearTransportMessage() {
        _transportMessage.value = null
        gattClient.clearTransportMessage()
        classicHidClient.clearTransportMessage()
    }

    override fun close() {
        scanner.close()
        gattClient.close()
        classicHidClient.close()
    }

    // Android 端通过 ACTION_REQUEST_ENABLE 弹窗，不需要系统 PowerAlert
    override fun showPowerAlert() {}

    /**
     * 传输路由判据：仅纯 BLE 走 GATT，经典/双模走经典 HID；
     * 类型未知时回退到主设备类（电脑 → 经典）。
     */
    private fun useClassicHid(device: BleDevice): Boolean {
        val name = device.name.lowercase()
        // USB HID 透传板（Simple Peripheral / CH572）即使用双模地址也走 GATT。
        if (name.contains("simple") || name.contains("peripheral") || name.contains("ch572")) {
            return false
        }
        return when (device.deviceType) {
            BluetoothDevice.DEVICE_TYPE_LE -> false
            BluetoothDevice.DEVICE_TYPE_CLASSIC, BluetoothDevice.DEVICE_TYPE_DUAL -> true
            else -> device.majorClass == MAJOR_CLASS_COMPUTER
        }
    }

    @SuppressLint("MissingPermission")
    private fun refreshBondedDevices() {
        val adapter = bluetoothManager?.adapter ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            appContext.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        if (!adapter.isEnabled) {
            _bondedDevices.value = emptyList()
            return
        }
        val bonded = runCatching { adapter.bondedDevices }.getOrNull() ?: return
        _bondedDevices.value = bonded
            .map { device ->
                val btClass = runCatching { device.bluetoothClass }.getOrNull()
                BleDevice(
                    id = device.address,
                    name = device.name?.takeIf { it.isNotBlank() } ?: "Unknown Device",
                    rssi = 0,
                    deviceClass = btClass?.deviceClass,
                    majorClass = btClass?.majorDeviceClass,
                    deviceType = runCatching { device.type }.getOrNull(),
                )
            }
            .distinctBy { it.id }
    }

    companion object {
        private const val TRANSPORT_NONE = 0
        private const val TRANSPORT_GATT = 1
        private const val TRANSPORT_CLASSIC = 2

        // BluetoothClass.Device.Major.COMPUTER
        private const val MAJOR_CLASS_COMPUTER = 256
    }
}
