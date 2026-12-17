// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.prefs

/**
 * 跨平台键值存储。
 * Android actual 用 SharedPreferences，iOS actual 用 NSUserDefaults。
 */
expect class AppPreferences {
    fun getString(key: String, default: String? = null): String?
    fun putString(key: String, value: String?)
    fun getBoolean(key: String, default: Boolean = false): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun getInt(key: String, default: Int = 0): Int
    fun putInt(key: String, value: Int)
    fun getFloat(key: String, default: Float = 0f): Float
    fun putFloat(key: String, value: Float)
}

/** 全局偏好键 */
object PrefKeys {
    const val DYNAMIC_COLOR = "dynamic_color"
    const val AUTO_CONNECT = "auto_connect"
    const val KEYBOARD_GEOMETRY = "keyboard_geometry"
    const val KEYBOARD_THEME = "keyboard_theme"
    const val CHARACTER_LAYOUT = "character_layout"
    const val LAUNCH_MODE = "launch_mode"
    const val HAPTICS_ENABLED = "haptics_enabled"
    const val KEY_SENSITIVITY = "key_sensitivity"
    const val KEY_CLICK_PROFILE = "key_click_profile"
    const val HIDE_UNKNOWN = "hide_unknown"
    const val SHOW_MAC = "show_mac"
    const val LAST_DEVICE_ID = "last_device_id"
    const val LAST_DEVICE_NAME = "last_device_name"
    const val LANGUAGE = "app_language"

    /** 连接方式："ble"（默认，只连 XP_ 外设）/ "classic"（经典蓝牙 HID，不过滤名称） */
    const val CONNECT_MODE = "connect_mode"
    const val CONNECT_MODE_BLE = "ble"
    const val CONNECT_MODE_CLASSIC = "classic"

    /** 进入设备列表是否自动扫描（默认开启，只扫一轮） */
    const val AUTO_SCAN = "auto_scan"
}
