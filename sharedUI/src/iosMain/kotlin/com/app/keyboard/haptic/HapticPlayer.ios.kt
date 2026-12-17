// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.haptic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle

@Composable
actual fun rememberHapticPlayer(): HapticPlayer {
    return remember {
        val generator = UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleMedium)
        IosHapticPlayer(generator)
    }
}

private class IosHapticPlayer(
    private val generator: UIImpactFeedbackGenerator,
) : HapticPlayer {
    override fun buzz(milliseconds: Long) {
        generator.prepare()
        generator.impactOccurred()
    }
}
