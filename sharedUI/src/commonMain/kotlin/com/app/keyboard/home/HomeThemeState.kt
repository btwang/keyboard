// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.app.keyboard.prefs.AppPreferences
import com.app.keyboard.prefs.PrefKeys

/**
 * 可观察的主题状态。所有主题相关字段都是 Compose 状态，
 * 在 Settings 子页面修改后立即驱动 HomeScreen 重组，实时生效；
 * 同时同步写入 [AppPreferences] 持久化。
 */
class HomeThemeState(private val prefs: AppPreferences) {

    private val _dynamicColor = mutableStateOf(
        prefs.getBoolean(PrefKeys.DYNAMIC_COLOR, isDynamicColorSupported()),
    )
    val dynamicColor: Boolean get() = _dynamicColor.value

    private val _themeMode = mutableIntStateOf(prefs.getInt("theme_mode", 0))
    val themeMode: Int get() = _themeMode.intValue

    private val _paletteStyle = mutableStateOf(
        prefs.getString("palette_style", "Tonal Spot") ?: "Tonal Spot",
    )
    val paletteStyle: String get() = _paletteStyle.value

    private val _accentColorIndex = mutableIntStateOf(prefs.getInt("accent_color_index", 0))
    val accentColorIndex: Int get() = _accentColorIndex.intValue

    private val _highContrast = mutableStateOf(prefs.getBoolean("high_contrast_mode", false))
    val highContrast: Boolean get() = _highContrast.value

    fun updateDynamicColor(value: Boolean) {
        _dynamicColor.value = value
        prefs.putBoolean(PrefKeys.DYNAMIC_COLOR, value)
    }

    fun updateThemeMode(value: Int) {
        _themeMode.intValue = value
        prefs.putInt("theme_mode", value)
    }

    fun updatePaletteStyle(value: String) {
        _paletteStyle.value = value
        prefs.putString("palette_style", value)
    }

    fun updateAccentColorIndex(value: Int) {
        _accentColorIndex.intValue = value
        prefs.putInt("accent_color_index", value)
    }

    fun updateHighContrast(value: Boolean) {
        _highContrast.value = value
        prefs.putBoolean("high_contrast_mode", value)
    }
}
