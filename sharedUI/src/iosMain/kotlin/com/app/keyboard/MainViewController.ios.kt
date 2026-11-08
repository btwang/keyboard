package com.app.keyboard

import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import com.app.keyboard.ble.BleControllerFactory
import com.app.keyboard.home.HomeScreen
import com.app.keyboard.prefs.createAppPreferences

actual fun getMainViewController(): Any = ComposeUIViewController {
    val controller = remember { BleControllerFactory.createDeviceSelectionController(null) }
    val prefs = remember { createAppPreferences(null) }
    HomeScreen(controller = controller, prefs = prefs)
}
