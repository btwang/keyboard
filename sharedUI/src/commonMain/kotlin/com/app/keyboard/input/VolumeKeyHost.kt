// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.input

import androidx.compose.runtime.Composable

/** 系统音量键。`volumeUp` 为真是音量加，`pressed` 为真是按下。 */
fun interface VolumeKeyHandler {
    fun onVolumeKey(volumeUp: Boolean, pressed: Boolean)
}

/** 把系统音量键交给当前界面。离开界面时必须把回调清掉。 */
interface VolumeKeyHost {
    fun setHandler(handler: VolumeKeyHandler?)
}

@Composable
expect fun rememberVolumeKeyHost(): VolumeKeyHost
