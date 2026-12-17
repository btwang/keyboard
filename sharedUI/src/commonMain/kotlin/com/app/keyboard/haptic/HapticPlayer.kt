// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.haptic

import androidx.compose.runtime.Composable

/** 跨平台轻量振动反馈。 */
interface HapticPlayer {
    /** 触发一次短时振动。 */
    fun buzz(milliseconds: Long)
}

/** 设置里关掉振动时，不把这次振动发出去。 */
fun HapticPlayer.gated(enabled: () -> Boolean): HapticPlayer {
    val base = this
    return object : HapticPlayer {
        override fun buzz(milliseconds: Long) {
            if (enabled()) base.buzz(milliseconds)
        }
    }
}

@Composable
expect fun rememberHapticPlayer(): HapticPlayer
