// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.prefs

import android.content.Context
import android.content.SharedPreferences

private const val PREFS_NAME = "keyboard_prefs"
private const val LEGACY_PREFS_NAME = "旧版_prefs"
private const val MIGRATION_FLAG = "__legacy_prefs_migrated"

/**
 * 统一的 SharedPreferences 入口。
 * 首次读取时把旧版本（LEGACY_PREFS_NAME）中的键值搬到新文件，避免升级后设置丢失。
 */
internal fun appPrefs(context: Context): SharedPreferences {
    val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    if (sp.getBoolean(MIGRATION_FLAG, false)) return sp

    val legacy = context.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
    val legacyAll = legacy.all
    sp.edit().apply {
        legacyAll.forEach { (key, value) ->
            when (value) {
                is Boolean -> putBoolean(key, value)
                is Int -> putInt(key, value)
                is Float -> putFloat(key, value)
                is Long -> putLong(key, value)
                is String -> putString(key, value)
                is Set<*> -> {
                    @Suppress("UNCHECKED_CAST")
                    putStringSet(key, value as Set<String>)
                }
            }
        }
        putBoolean(MIGRATION_FLAG, true)
    }.commit()
    return sp
}
