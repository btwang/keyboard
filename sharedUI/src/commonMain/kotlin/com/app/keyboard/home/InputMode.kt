package com.app.keyboard.home

/**
 * 输入模式（对齐 bluke-main）。
 * iOS 只保留 BLE，经典蓝牙相关模式在平台层屏蔽。
 */
enum class InputMode(
    val id: Int,
    val displayName: String,
) {
    KEYBOARD(0, "Keyboard"),
    TOUCHPAD(1, "Touchpad"),
    GAMEPAD(2, "Gamepad"),
    MEDIA(4, "Multimedia");

    companion object {
        fun fromId(id: Int): InputMode = entries.firstOrNull { it.id == id } ?: KEYBOARD
    }
}
