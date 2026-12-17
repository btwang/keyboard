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

interface BackKeyActivity {
    fun pushBackHandler(handler: () -> Unit)
    fun removeBackHandler(handler: () -> Unit)
}

@Composable
actual fun rememberBackKeyHost(): BackKeyHost {
    val context = LocalContext.current
    val activity = remember(context) { context.findBackActivity() }
    return remember(activity) {
        object : BackKeyHost {
            override fun push(handler: () -> Unit) {
                (activity as? BackKeyActivity)?.pushBackHandler(handler)
            }

            override fun remove(handler: () -> Unit) {
                (activity as? BackKeyActivity)?.removeBackHandler(handler)
            }
        }
    }
}

private tailrec fun Context.findBackActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findBackActivity()
    else -> null
}
