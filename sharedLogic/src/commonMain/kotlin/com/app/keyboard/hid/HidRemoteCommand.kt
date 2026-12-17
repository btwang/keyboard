// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.hid

/**
 * 媒体/导航遥控指令（Consumer Page 0x0C）。
 *
 * 报文格式与 BtRemote [RemoteButtonProperties] 完全一致：2 字节 [Usage, 0x00]。
 * 经典蓝牙走 Report ID = [HidReportId.REMOTE]；BLE 写入时由 [HidWireEncoder] 编码。
 */
object HidRemoteCommand {
    val NONE: ByteArray = byteArrayOf(0x00, 0x00)

    val MENU_UP: ByteArray = byteArrayOf(0x42, 0x00)
    val MENU_DOWN: ByteArray = byteArrayOf(0x43, 0x00)
    val MENU_LEFT: ByteArray = byteArrayOf(0x44, 0x00)
    val MENU_RIGHT: ByteArray = byteArrayOf(0x45, 0x00)
    val MENU_PICK: ByteArray = byteArrayOf(0x41, 0x00)
    val MENU: ByteArray = byteArrayOf(0x40, 0x00)

    val PLAY_PAUSE: ByteArray = byteArrayOf(0xCD.toByte(), 0x00)
    val PLAY: ByteArray = byteArrayOf(0xB0.toByte(), 0x00)
    val PAUSE: ByteArray = byteArrayOf(0xB1.toByte(), 0x00)
    val STOP: ByteArray = byteArrayOf(0xB7.toByte(), 0x00)
    val NEXT: ByteArray = byteArrayOf(0xB5.toByte(), 0x00)
    val PREVIOUS: ByteArray = byteArrayOf(0xB6.toByte(), 0x00)
    val VOLUME_UP: ByteArray = byteArrayOf(0xE9.toByte(), 0x00)
    val VOLUME_DOWN: ByteArray = byteArrayOf(0xEA.toByte(), 0x00)
    val MUTE: ByteArray = byteArrayOf(0xE2.toByte(), 0x00)

    val HOME: ByteArray = byteArrayOf(0x23, 0x02)
    val BACK: ByteArray = byteArrayOf(0x24, 0x02)
}
