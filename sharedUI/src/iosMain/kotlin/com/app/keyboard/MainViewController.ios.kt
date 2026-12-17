// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.ComposeUIViewController
import com.app.keyboard.ble.BleControllerFactory
import com.app.keyboard.home.HomeScreen
import com.app.keyboard.home.OnboardingScreen
import com.app.keyboard.prefs.createAppPreferences

actual fun getMainViewController(): Any = ComposeUIViewController {
    val controller = remember { BleControllerFactory.createDeviceSelectionController(null) }
    val prefs = remember { createAppPreferences(null) }
    var hasSeenOnboarding by remember { mutableStateOf(prefs.getBoolean("has_seen_onboarding", false)) }

    if (!hasSeenOnboarding) {
        OnboardingScreen(
            prefs = prefs,
            requestPermissions = {
                // iOS 蓝牙权限在 CBCentralManager init 时由系统弹窗
            },
            checkPermissions = {
                // 读取系统蓝牙授权状态：未决定/拒绝时为 false，允许后为 true
                platform.CoreBluetooth.CBManager.authorization ==
                    platform.CoreBluetooth.CBManagerAuthorizationAllowedAlways
            },
            onComplete = { hasSeenOnboarding = true },
        )
    } else {
        HomeScreen(
            controller = controller,
            prefs = prefs,
            onEnableBluetooth = {
                // 触发系统蓝牙关闭弹窗，弹窗"设置"按钮直接进蓝牙设置
                controller.repository.showPowerAlert()
            },
        )
    }
}
