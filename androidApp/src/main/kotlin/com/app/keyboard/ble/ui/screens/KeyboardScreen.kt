// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.app.keyboard.ble.BleDeviceSelectionController
import com.app.keyboard.ble.model.BleConnectionState
import com.app.keyboard.hid.HidInputController
import com.app.keyboard.keyboard.KeyboardCharacterLayout
import com.app.keyboard.keyboard.KeyboardGeometry
import com.app.keyboard.keyboard.KeyboardThemeCatalog
import com.app.keyboard.keyboard.KeyboardView

/** 修饰键 HID usage → modifier bit */
private fun modifierBit(usage: Int): Byte = when (usage) {
    0xE0 -> 0x01
    0xE1 -> 0x02
    0xE2 -> 0x04
    0xE4 -> 0x08
    0xE5 -> 0x10
    0xE6 -> 0x20
    0xE7 -> 0x40
    else -> 0
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeyboardScreen(
    connectionState: BleConnectionState,
    transportMessage: String?,
    controller: BleDeviceSelectionController,
    hidController: HidInputController,
    onBackToScan: () -> Unit,
) {
    val deviceName = (connectionState as? BleConnectionState.Connected)?.device?.name ?: "BLE"

    val activity = LocalContext.current as? Activity
    DisposableEffect(Unit) {
        val prevOrientation = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.requestedOrientation = prevOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(deviceName) },
                actions = {
                    TextButton(onClick = {
                        controller.disconnect()
                        onBackToScan()
                    }) { Text("断开") }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { padding ->
        KeyboardView(
            geometry = KeyboardGeometry.COMPACT_75,
            theme = KeyboardThemeCatalog.defaultTheme,
            characterLayout = KeyboardCharacterLayout.US_QWERTY,
            activePressedKeys = emptyList(),
            isConnected = connectionState is BleConnectionState.Connected,
            isCapsLockActive = false,
            isNumLockActive = false,
            isScrollLockActive = false,
            onKeyPressChange = { usage, pressed ->
                if (usage in 0xE0..0xE7) {
                    val bit = modifierBit(usage)
                    if (pressed) hidController.onModifierDown(bit) else hidController.onModifierUp(bit)
                } else {
                    val code = usage.toByte()
                    if (pressed) hidController.onKeyDown(code) else hidController.onKeyUp(code)
                }
            },
        )
    }
}
