// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.prefs

import android.content.Context

actual fun createAppPreferences(platformContext: Any?): AppPreferences {
    val context = platformContext as? Context
        ?: error("Android 端创建 AppPreferences 必须传入 Context")
    return AppPreferences(context.applicationContext)
}
