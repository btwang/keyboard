package com.app.keyboard.home

import androidx.compose.runtime.Composable

/**
 * 返回当前平台应使用的配色。
 *
 * [darkTheme] 为 false 时用浅色。Android 12+ 且 [dynamicColor] 为 true 时走 Material You。
 */
@Composable
expect fun platformHomeColors(dynamicColor: Boolean = true, darkTheme: Boolean = true): HomeColors

/** 浅色界面用深色状态栏图标，深色界面用浅色图标。 */
@Composable
expect fun HomeSystemBarStyle(darkTheme: Boolean)
