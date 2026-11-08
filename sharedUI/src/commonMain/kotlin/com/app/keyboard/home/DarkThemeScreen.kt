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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.keyboard.prefs.AppPreferences

@Composable
fun DarkThemeScreen(prefs: AppPreferences) {
    var themeMode by remember {
        mutableIntStateOf(prefs.getInt("theme_mode", 0))
    }
    var highContrast by remember {
        mutableStateOf(prefs.getBoolean("high_contrast_mode", false))
    }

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
                            onClick = {
                                themeMode = 0
                                prefs.putInt("theme_mode", 0)
                            },
                        )
                    },
                    onClick = {
                        themeMode = 0
                        prefs.putInt("theme_mode", 0)
                    },
                ),
                SettingsItemData(
                    title = "Off",
                    action = {
                        RadioButton(
                            selected = themeMode == 1,
                            onClick = {
                                themeMode = 1
                                prefs.putInt("theme_mode", 1)
                            },
                        )
                    },
                    onClick = {
                        themeMode = 1
                        prefs.putInt("theme_mode", 1)
                    },
                ),
                SettingsItemData(
                    title = "On",
                    action = {
                        RadioButton(
                            selected = themeMode == 2,
                            onClick = {
                                themeMode = 2
                                prefs.putInt("theme_mode", 2)
                            },
                        )
                    },
                    onClick = {
                        themeMode = 2
                        prefs.putInt("theme_mode", 2)
                    },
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
                                highContrast = it
                                prefs.putBoolean("high_contrast_mode", it)
                            },
                        )
                    },
                ),
            ),
        )

        Spacer(Modifier.height(32.dp))
    }
}
