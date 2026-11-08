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
                    title = "System",
                    action = {
                        RadioButton(
                            selected = themeMode == 0,
                            onClick = { themeState.updateThemeMode(0) },
                        )
                    },
                    onClick = { themeState.updateThemeMode(0) },
                ),
                SettingsItemData(
                    title = "Off",
                    action = {
                        RadioButton(
                            selected = themeMode == 1,
                            onClick = { themeState.updateThemeMode(1) },
                        )
                    },
                    onClick = { themeState.updateThemeMode(1) },
                ),
                SettingsItemData(
                    title = "On",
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
            title = "Additional settings",
            items = listOf(
                SettingsItemData(
                    title = "High contrast dark mode",
                    subtitle = "Pitch black dark theme for devices with OLED display",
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
