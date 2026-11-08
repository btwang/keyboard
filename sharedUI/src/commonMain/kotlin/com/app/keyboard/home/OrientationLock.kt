package com.app.keyboard.home

import androidx.compose.runtime.Composable

/**
 * 锁定屏幕方向。
 *
 * @param landscape true 锁定横屏；false 恢复为竖屏（设备列表页）。
 */
@Composable
expect fun LockScreenOrientation(landscape: Boolean)
