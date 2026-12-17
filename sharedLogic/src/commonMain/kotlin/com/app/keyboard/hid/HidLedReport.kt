// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.hid

/**
 * 解析主机回送的键盘 LED Output Report。
 *
 * 与上游 `BluetoothKeyboardManager.parseLedReport` 行为一致：
 * - 兼容首字节为 Report ID（1）的情况，此时取第二字节；否则取首字节。
 * - LED 位掩码：bit0 = NumLock、bit1 = CapsLock、bit2 = ScrollLock。
 */
object HidLedReport {

    /**
     * 仅当数据看起来是 LED 帧时才成立：
     * 1 字节（Boot 直传 LED），或 2 字节且首字节为 Report ID 1。
     * 用于 BLE notify 链路区分压测/键鼠等其他长度报文。
     */
    fun isLikelyLedFrame(data: ByteArray?): Boolean {
        if (data == null || data.isEmpty()) return false
        return when (data.size) {
            1 -> true
            2 -> data[0] == 1.toByte()
            else -> false
        }
    }

    /** 解析 LED 报告；数据为空或不是 LED 帧时返回 null。 */
    fun parse(data: ByteArray?): HidLockState? {
        if (!isLikelyLedFrame(data)) return null
        val bytes = data!!
        val ledByte = if (bytes.size > 1 && bytes[0] == 1.toByte()) {
            bytes[1].toInt()
        } else {
            bytes[0].toInt()
        }
        return HidLockState(
            numLock = (ledByte and 0x01) != 0,
            capsLock = (ledByte and 0x02) != 0,
            scrollLock = (ledByte and 0x04) != 0,
        )
    }
}
