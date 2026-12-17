// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.hid

/**
 * HID 报文构建器。
 *
 * 键盘 8 字节: [Modifier, Reserved, Key1..Key6]
 * 鼠标 4 字节: [Buttons, deltaX, deltaY, Wheel]
 */
object HidReportBuilder {

    fun buildKeyboardReport(
        modifier: Byte,
        pressedKeys: Collection<Byte>,
    ): ByteArray {
        val report = ByteArray(HidConstants.KEYBOARD_REPORT_SIZE)
        report[0] = modifier
        report[1] = 0x00
        var index = 2
        for (key in pressedKeys) {
            if (index >= HidConstants.KEYBOARD_REPORT_SIZE) break
            report[index++] = key
        }
        return report
    }

    fun buildMouseReport(
        buttons: Byte,
        deltaX: Int,
        deltaY: Int,
        wheel: Int = 0,
    ): ByteArray = byteArrayOf(
        buttons,
        deltaX.coerceIn(-127, 127).toByte(),
        deltaY.coerceIn(-127, 127).toByte(),
        wheel.coerceIn(-127, 127).toByte(),
    )
}
