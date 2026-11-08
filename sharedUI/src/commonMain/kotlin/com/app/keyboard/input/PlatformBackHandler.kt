package com.app.keyboard.input

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState

/** 系统返回键。后注册的先处理。iOS 没有这个键。 */
interface BackKeyHost {
    fun push(handler: () -> Unit)
    fun remove(handler: () -> Unit)
}

@Composable
expect fun rememberBackKeyHost(): BackKeyHost

@Composable
fun PlatformBackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    val host = rememberBackKeyHost()
    val current by rememberUpdatedState(onBack)
    DisposableEffect(host, enabled) {
        if (!enabled) return@DisposableEffect onDispose {}
        val handler = { current() }
        host.push(handler)
        onDispose { host.remove(handler) }
    }
}
