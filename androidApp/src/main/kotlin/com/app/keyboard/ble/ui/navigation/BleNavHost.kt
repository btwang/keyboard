// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.app.keyboard.ble.BleControllerFactory
import com.app.keyboard.ble.model.BleConnectionState
import com.app.keyboard.ble.ui.screens.DeviceSelectionScreen
import com.app.keyboard.ble.ui.screens.KeyboardScreen

private enum class BleScreen {
    DEVICE_SELECTION,
    KEYBOARD,
}

@Composable
fun BleNavHost(modifier: Modifier = Modifier) {
    val appContext = LocalContext.current.applicationContext
    val controller = remember {
        BleControllerFactory.createDeviceSelectionController(appContext)
    }

    DisposableEffect(controller) {
        onDispose { controller.close() }
    }

    val uiState by controller.uiState.collectAsState()
    var currentScreen by remember { mutableStateOf(BleScreen.DEVICE_SELECTION) }

    LaunchedEffect(uiState.connectionState, currentScreen) {
        if (currentScreen == BleScreen.KEYBOARD && uiState.connectionState !is BleConnectionState.Connected) {
            currentScreen = BleScreen.DEVICE_SELECTION
        }
    }

    when (currentScreen) {
        BleScreen.DEVICE_SELECTION -> {
            DeviceSelectionScreen(
                uiState = uiState,
                controller = controller,
                onConnected = { currentScreen = BleScreen.KEYBOARD },
                modifier = modifier,
            )
        }

        BleScreen.KEYBOARD -> {
            KeyboardScreen(
                connectionState = uiState.connectionState,
                transportMessage = uiState.transportMessage,
                controller = controller,
                hidController = controller.hidController,
                onBackToScan = { currentScreen = BleScreen.DEVICE_SELECTION },
            )
        }
    }
}
