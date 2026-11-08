package com.app.keyboard.prefs

import android.content.Context
import android.content.SharedPreferences

private const val PREFS_NAME = "bluke_prefs"

actual class AppPreferences(context: Context) {
    private val sp: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    actual fun getString(key: String, default: String?): String? = sp.getString(key, default)

    actual fun putString(key: String, value: String?) {
        sp.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply()
    }

    actual fun getBoolean(key: String, default: Boolean): Boolean = sp.getBoolean(key, default)

    actual fun putBoolean(key: String, value: Boolean) {
        sp.edit().putBoolean(key, value).apply()
    }

    actual fun getInt(key: String, default: Int): Int = sp.getInt(key, default)

    actual fun putInt(key: String, value: Int) {
        sp.edit().putInt(key, value).apply()
    }

    actual fun getFloat(key: String, default: Float): Float = sp.getFloat(key, default)

    actual fun putFloat(key: String, value: Float) {
        sp.edit().putFloat(key, value).apply()
    }
}
