package com.app.keyboard.home

import androidx.compose.runtime.Composable

/** 返回一个可在点击时调用的打开外部链接函数。 */
@Composable
expect fun rememberOpenUrl(): (String) -> Unit
