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
}
