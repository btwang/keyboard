package com.app.keyboard.home

import androidx.compose.runtime.Composable
import platform.Foundation.NSBundle

actual fun isDynamicColorSupported(): Boolean = false

actual fun isDynamicColorSwitchEnabled(): Boolean = true

@Composable
actual fun appVersionName(): String {
    val info = NSBundle.mainBundle.infoDictionary
    return (info?.get("CFBundleShortVersionString") as? String) ?: "1.0.0"
}
