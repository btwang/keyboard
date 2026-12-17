// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

/**
 * 把 [HomeColors] 映射成 Material3 深色 ColorScheme，让 AlertDialog、Switch、
 * Slider、RadioButton、Dropdown、Divider 等默认组件也走深色（对齐 旧版
 * MyApplicationTheme 包裹效果）。
 */
private fun homeColorScheme(colors: HomeColors, dark: Boolean): ColorScheme {
    val scheme = if (dark) darkColorScheme() else lightColorScheme()
    return scheme.copy(
    primary = colors.primary,
    onPrimary = colors.onPrimary,
    primaryContainer = colors.primaryContainer,
    onPrimaryContainer = colors.onPrimaryContainer,
    secondary = colors.secondary,
    onSecondary = colors.onSecondaryContainer,
    secondaryContainer = colors.secondaryContainer,
    onSecondaryContainer = colors.onSecondaryContainer,
    tertiary = colors.tertiaryContainer,
    onTertiary = colors.onTertiaryContainer,
    tertiaryContainer = colors.tertiaryContainer,
    onTertiaryContainer = colors.onTertiaryContainer,
    background = colors.background,
    onBackground = colors.onSurface,
    surface = colors.surface,
    onSurface = colors.onSurface,
    surfaceVariant = colors.surfaceVariant,
    onSurfaceVariant = colors.onSurfaceVariant,
    outline = colors.outline,
    error = colors.error,
    onError = colors.onError,
    errorContainer = colors.errorContainer,
    onErrorContainer = colors.onErrorContainer,
    )
}

/** 同时提供 LocalHomeColors 与深色 MaterialTheme。 */
@Composable
fun HomeMaterialTheme(
    colors: HomeColors,
    dark: Boolean = true,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalHomeColors provides colors) {
        MaterialTheme(
            colorScheme = homeColorScheme(colors, dark),
            content = content,
        )
    }
}
