// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.input

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
actual fun rememberBackKeyHost(): BackKeyHost {
    return remember {
        object : BackKeyHost {
            override fun push(handler: () -> Unit) = Unit
            override fun remove(handler: () -> Unit) = Unit
        }
    }
}
