// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.input

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** iOS 没有公开接口拦截实体音量键，开关在安卓上生效。 */
@Composable
actual fun rememberVolumeKeyHost(): VolumeKeyHost {
    return remember {
        object : VolumeKeyHost {
            override fun setHandler(handler: VolumeKeyHandler?) = Unit
        }
    }
}
