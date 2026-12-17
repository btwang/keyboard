// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.runtime.Composable

/**
 * 锁定屏幕方向。
 *
 * @param landscape true 锁定横屏；false 恢复为竖屏（设备列表页）。
 */
@Composable
expect fun LockScreenOrientation(landscape: Boolean)
