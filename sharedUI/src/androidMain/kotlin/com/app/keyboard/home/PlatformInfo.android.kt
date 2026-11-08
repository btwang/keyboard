package com.app.keyboard.home

actual fun isDynamicColorSupported(): Boolean =
    android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
