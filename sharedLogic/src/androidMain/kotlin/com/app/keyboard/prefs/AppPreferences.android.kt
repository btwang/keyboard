// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.prefs

import android.content.Context
import android.content.SharedPreferences

actual class AppPreferences(context: Context) {
    private val sp: SharedPreferences = appPrefs(context)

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
