// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.runtime.Composable

@Composable
actual fun platformHomeColors(dynamicColor: Boolean, darkTheme: Boolean): HomeColors {
    return if (darkTheme) HomeColors.Default else HomeColors.Light
}

@Composable
actual fun HomeSystemBarStyle(darkTheme: Boolean) = Unit
