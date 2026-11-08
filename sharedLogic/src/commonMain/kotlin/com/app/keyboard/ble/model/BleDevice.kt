package com.app.keyboard.ble.model

/**
 * BLE 外设快照。
 *
 * @property id 平台唯一标识。Android 为 MAC 地址，iOS 为 CBPeripheral.identifier UUID 字符串。
 * @property name 广播名称；若外设未广播名称，平台层应回退为 "Unknown Device"。
 * @property rssi 最近一次扫描到的信号强度，值越大信号越好（单位 dBm）。
 * @property deviceClass Android 完整蓝牙类 [android.bluetooth.BluetoothClass.deviceClass]，iOS 为 null。
 * @property majorClass Android 主设备类 [android.bluetooth.BluetoothClass.majorDeviceClass]，iOS 为 null。
 * @property deviceType Android 传输类型 [android.bluetooth.BluetoothDevice.getType]：1=经典、2=BLE、3=双模，iOS 为 null。
 */
data class BleDevice(
    val id: String,
    val name: String,
    val rssi: Int,
    val deviceClass: Int? = null,
    val majorClass: Int? = null,
    val deviceType: Int? = null,
)

/** 后到的扫描覆盖信号。空名字不把已经显示出来的名字冲掉。 */
fun List<BleDevice>.upsertScan(device: BleDevice): List<BleDevice> {
    val index = indexOfFirst { it.id == device.id }
    val previous = getOrNull(index)
    val merged = if (previous == null) {
        device
    } else {
        device.copy(
            name = if (device.name.isUnnamedScanName()) previous.name else device.name,
            rssi = if (device.rssi == 0 && previous.rssi != 0) previous.rssi else device.rssi,
        )
    }
    val updated = if (index >= 0) {
        toMutableList().also { it[index] = merged }
    } else {
        this + merged
    }
    // 0 表示这次没读到强度，不能把它当成最强信号排到最前。
    return updated.sortedByDescending { if (it.rssi == 0) Int.MIN_VALUE else it.rssi }
}

private fun String.isUnnamedScanName(): Boolean {
    val trimmed = trim()
    return trimmed.isEmpty() ||
        trimmed.equals("Unknown Device", ignoreCase = true) ||
        trimmed.equals("Unknown", ignoreCase = true) ||
        trimmed.equals("Unnamed Device", ignoreCase = true)
}
