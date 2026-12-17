// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.runtime.Composable

/** 当前平台是否支持 Material You 动态配色（Android 12+）。 */
expect fun isDynamicColorSupported(): Boolean

/**
 * Dynamic colors 开关是否可交互。
 * Android 12 以下对齐 旧版 禁用；iOS 无壁纸取色但允许开关控制手动 accent 选择器。
 */
expect fun isDynamicColorSwitchEnabled(): Boolean

/** 当前安装包的版本名（对齐 旧版 AboutActivity 动态读取 versionName）。 */
@Composable
expect fun appVersionName(): String
