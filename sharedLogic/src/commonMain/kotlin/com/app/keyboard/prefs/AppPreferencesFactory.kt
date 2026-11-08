package com.app.keyboard.prefs

/**
 * 跨平台创建 [AppPreferences]。
 *
 * @param platformContext Android 传 Application/Activity Context；iOS 传 null。
 */
expect fun createAppPreferences(platformContext: Any? = null): AppPreferences
