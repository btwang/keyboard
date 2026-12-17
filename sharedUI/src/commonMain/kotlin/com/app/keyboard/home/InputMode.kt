// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

/**
 * 输入模式（对齐 旧版）。
 * iOS 只保留 BLE，经典蓝牙相关模式在平台层屏蔽。
 */
enum class InputMode(
    val id: Int,
    private val zh: String,
    private val en: String,
) {
    KEYBOARD(0, "键盘", "Keyboard"),
    TOUCHPAD(1, "触控板", "Touchpad"),
    GAMEPAD(2, "手柄", "Gamepad"),
    MEDIA(4, "多媒体", "Multimedia");

    val displayName: String get() = com.app.keyboard.i18n.t(zh, en)

    companion object {
        fun fromId(id: Int): InputMode = entries.firstOrNull { it.id == id } ?: KEYBOARD
    }
}
