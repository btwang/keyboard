package com.app.keyboard.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

actual fun isDynamicColorSupported(): Boolean =
    android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S

actual fun isDynamicColorSwitchEnabled(): Boolean =
    android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S

@Composable
actual fun appVersionName(): String {
    val context = LocalContext.current
    return try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
            ?: "1.0.0"
    } catch (_: Exception) {
        "1.0.0"
    }
}
