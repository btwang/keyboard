// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.hid

/**
 * HID Boot Protocol 常量（与 Keyboard_Mouse 参考项目一致）。
 */
object HidConstants {
    const val KEYBOARD_REPORT_SIZE = 8
    const val MOUSE_REPORT_SIZE = 4
    const val MAX_KEYS_IN_REPORT = 6
    const val KEY_RELEASE_DELAY_MS = 50L

    // 修饰键位图
    const val MOD_LEFT_CTRL: Byte = 0x01
    const val MOD_LEFT_SHIFT: Byte = 0x02
    const val MOD_LEFT_ALT: Byte = 0x04
    const val MOD_LEFT_GUI: Byte = 0x08
    const val MOD_RIGHT_SHIFT: Byte = 0x20

    // 鼠标按键
    const val MOUSE_LEFT: Byte = 0x01
    const val MOUSE_RIGHT: Byte = 0x02
    const val MOUSE_MIDDLE: Byte = 0x04
}
