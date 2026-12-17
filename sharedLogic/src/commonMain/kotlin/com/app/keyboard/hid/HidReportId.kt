// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.hid

/**
 * HID Report ID（与 BtRemote Constants.kt 保持一致）。
 *
 * 经典蓝牙：由 [android.bluetooth.BluetoothHidDevice.sendReport] 在协议栈层附加 Report ID。
 * BLE：需在 [HidWireEncoder] 中决定是否在 payload 前拼接 Report ID，或展开为 Boot 报文。
 */
object HidReportId {
    const val KEYBOARD = 0x01
    const val REMOTE = 0x02
    const val MOUSE = 0x03
}
