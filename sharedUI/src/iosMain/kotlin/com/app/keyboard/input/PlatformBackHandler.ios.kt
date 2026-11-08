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
