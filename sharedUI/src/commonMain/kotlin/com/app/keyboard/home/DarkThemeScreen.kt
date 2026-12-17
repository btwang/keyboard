// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.keyboard.i18n.t

@Composable
fun DarkThemeScreen(
    themeState: HomeThemeState,
) {
    val themeMode = themeState.themeMode
    val highContrast = themeState.highContrast

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.height(8.dp))

        SettingsCardGroup(
            items = listOf(
                SettingsItemData(
                    title = t("跟随系统", "System"),
                    action = {
                        RadioButton(
                            selected = themeMode == 0,
                            onClick = { themeState.updateThemeMode(0) },
                        )
                    },
                    onClick = { themeState.updateThemeMode(0) },
                ),
                SettingsItemData(
                    title = t("关", "Off"),
                    action = {
                        RadioButton(
                            selected = themeMode == 1,
                            onClick = { themeState.updateThemeMode(1) },
                        )
                    },
                    onClick = { themeState.updateThemeMode(1) },
                ),
                SettingsItemData(
                    title = t("开", "On"),
                    action = {
                        RadioButton(
                            selected = themeMode == 2,
                            onClick = { themeState.updateThemeMode(2) },
                        )
                    },
                    onClick = { themeState.updateThemeMode(2) },
                ),
            ),
        )

        SettingsCardGroup(
            title = t("其他设置", "Additional settings"),
            items = listOf(
                SettingsItemData(
                    title = t("高对比度深色模式", "High contrast dark mode"),
                    subtitle = t("适合 OLED 屏幕的纯黑深色主题", "Pitch black dark theme for devices with OLED display"),
                    icon = {
                        Icon(
                            HomeIcons.DarkMode,
                            null,
                            tint = LocalHomeColors.current.primary,
                        )
                    },
                    action = {
                        Switch(
                            checked = highContrast,
                            onCheckedChange = {
                                themeState.updateHighContrast(it)
                            },
                        )
                    },
                ),
            ),
        )

        Spacer(Modifier.height(32.dp))
    }
}
