// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.input

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

interface VolumeKeyActivity {
    fun setVolumeKeyHandler(handler: VolumeKeyHandler?)
}

@Composable
actual fun rememberVolumeKeyHost(): VolumeKeyHost {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    return remember(activity) {
        object : VolumeKeyHost {
            override fun setHandler(handler: VolumeKeyHandler?) {
                (activity as? VolumeKeyActivity)?.setVolumeKeyHandler(handler)
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
