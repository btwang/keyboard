// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.hid

import com.app.keyboard.ble.BleRepository

/**
 * HID 指令发送器（API 对齐 BtRemote [BluetoothHidCore.sendReport]）。
 *
 * 上层统一调用 `sendReport(reportId, bytes)`；
 * 底层由 BLE GATT 写入实现，与经典蓝牙 HID Profile 解耦。
 */
class HidReportSender(
    private val bleRepository: BleRepository,
    private val wireFormat: HidWireFormat = HidWireFormat.BOOT_RAW,
) {
    /**
     * 发送 HID 报文。
     *
     * @param reportId [HidReportId.KEYBOARD] / [HidReportId.REMOTE] / [HidReportId.MOUSE]
     * @param payload BtRemote 同款 payload（键盘常为 2 字节，鼠标为 4 字节，遥控为 2 字节）
     */
    fun sendReport(reportId: Int, payload: ByteArray): Boolean {
        val wireBytes = HidWireEncoder.encode(reportId, payload, wireFormat)
        bleRepository.sendData(wireBytes)
        return true
    }

    fun sendKeyboard(payload: ByteArray) = sendReport(HidReportId.KEYBOARD, payload)

    /** 已经是 8 字节 Boot 键盘报告，不再经过编码器，避免被改成鼠标帧。 */
    fun sendKeyboardState(report: ByteArray) {
        bleRepository.sendData(report.copyOf(HidConstants.KEYBOARD_REPORT_SIZE))
    }

    fun sendRemote(payload: ByteArray) = sendReport(HidReportId.REMOTE, payload)

    fun sendMouse(payload: ByteArray) = sendReport(HidReportId.MOUSE, payload)

    /** 游戏手柄 14 字节报文：按长度由经典客户端路由到 Report ID 3，原样透传不经编码器。 */
    fun sendGamepad(payload: ByteArray) {
        bleRepository.sendData(payload)
    }

    /** 发送后追加空报文（BtRemote 按键释放惯例） */
    fun sendKeyboardRelease() = sendKeyboard(HidRemoteCommand.NONE)

    fun sendRemoteRelease() = sendRemote(HidRemoteCommand.NONE)
}
