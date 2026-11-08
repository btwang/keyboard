package com.app.keyboard.prefs

import android.content.Context

actual fun createAppPreferences(platformContext: Any?): AppPreferences {
    val context = platformContext as? Context
        ?: error("Android 端创建 AppPreferences 必须传入 Context")
    return AppPreferences(context.applicationContext)
}
