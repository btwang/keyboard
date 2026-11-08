package com.app.keyboard.home

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.keyboard.prefs.AppPreferences

/**
 * 顶层设置菜单，精确对齐 bluke-main SettingsActivity 的三组导航。
 */
@Composable
fun SettingsRootScreen(
    prefs: AppPreferences,
    onNavigate: (SettingsDestination) -> Unit,
) {
    val isDevMode = remember { prefs.getBoolean("is_developer_mode", false) }
    val primary = LocalHomeColors.current.primary

    androidx.compose.foundation.layout.Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.height(8.dp))

        SettingsCardGroup(
            title = "Personalization",
            items = listOf(
                SettingsItemData(
                    title = "Look & Feel",
                    subtitle = "App colors, dark theme, haptics, and key sounds",
                    icon = { Icon(HomeIcons.ColorLens, null, tint = primary) },
                    onClick = { onNavigate(SettingsDestination.LOOK_FEEL) },
                ),
                SettingsItemData(
                    title = "Keyboard",
                    subtitle = "Typing behavior, layouts, themes, and key sounds",
                    icon = { Icon(HomeIcons.Keyboard, null, tint = primary) },
                    onClick = { onNavigate(SettingsDestination.KEYBOARD) },
                ),
                SettingsItemData(
                    title = "Controller",
                    subtitle = "Gamepad behavior and compatibility",
                    icon = { Icon(HomeIcons.Gamepad, null, tint = primary) },
                    onClick = { onNavigate(SettingsDestination.CONTROLLER) },
                ),
            ),
        )

        SettingsCardGroup(
            title = "Controls & connection",
            items = listOf(
                SettingsItemData(
                    title = "Behavior",
                    subtitle = "Bluetooth discovery, reconnect, and remote controls",
                    icon = { Icon(HomeIcons.Settings, null, tint = primary) },
                    onClick = { onNavigate(SettingsDestination.BEHAVIOR) },
                ),
                SettingsItemData(
                    title = "BLE Stress Test",
                    subtitle = "Send random packets, monitor throughput and Notify",
                    icon = { Icon(HomeIcons.ListAlt, null, tint = primary) },
                    onClick = { onNavigate(SettingsDestination.BLE_BENCH) },
                ),
            ),
        )

        val supportItems = buildList {
            add(
                SettingsItemData(
                    title = "Help & troubleshooting",
                    subtitle = "Pairing repair, controller setup, browser games, and limitations",
                    icon = { Icon(HomeIcons.HelpOutline, null, tint = primary) },
                    onClick = { onNavigate(SettingsDestination.HELP) },
                ),
            )
            add(
                SettingsItemData(
                    title = "About",
                    subtitle = "Version, contributors, licenses, and support",
                    icon = { Icon(HomeIcons.Info, null, tint = primary) },
                    onClick = { onNavigate(SettingsDestination.ABOUT) },
                ),
            )
            if (isDevMode) {
                add(
                    SettingsItemData(
                        title = "Developer options",
                        subtitle = "Testing and debugging controls",
                        icon = { Icon(HomeIcons.Code, null, tint = primary) },
                        onClick = { onNavigate(SettingsDestination.DEVELOPER) },
                    ),
                )
            }
        }
        SettingsCardGroup(
            title = "Support",
            items = supportItems,
        )

        Spacer(Modifier.height(32.dp))
    }
}
