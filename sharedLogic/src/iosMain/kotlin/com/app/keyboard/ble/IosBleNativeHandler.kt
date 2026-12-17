// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble

import com.app.keyboard.ble.model.BleDevice

/**
 * iOS 原生 BLE 操作契约（由 Swift [BleManager] 实现 CoreBluetooth）。
 *
 * [IosBleRepository] 负责状态流；本接口负责实际扫描/连接/GATT 写入。
 */
interface IosBleNativeHandler {
    fun startScan(durationMs: Long)
    fun stopScan()
    fun connect(device: BleDevice)
    fun disconnect()
    fun sendData(data: ByteArray)
    fun close()
    fun showPowerAlert()
}
