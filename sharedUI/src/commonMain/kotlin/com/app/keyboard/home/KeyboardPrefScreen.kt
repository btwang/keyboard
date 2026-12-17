// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.keyboard.keyboard.KeyboardCharacterLayout
import com.app.keyboard.keyboard.KeyboardGeometry
import com.app.keyboard.keyboard.KeyboardThemeCatalog
import com.app.keyboard.prefs.AppPreferences
import com.app.keyboard.prefs.PrefKeys
import com.app.keyboard.sound.KeyClickProfile
import com.app.keyboard.i18n.t

@Composable
fun KeyboardPrefScreen(
    prefs: AppPreferences,
    onNavigate: (SettingsDestination) -> Unit,
) {
    var sensitivity by remember {
        mutableFloatStateOf(prefs.getFloat(PrefKeys.KEY_SENSITIVITY, 6f))
    }
    var lockSync by remember {
        mutableStateOf(prefs.getString("lock_sync_mode", "host") ?: "host")
    }
    var typingLayout by remember {
        mutableStateOf(
            KeyboardCharacterLayout.fromPreference(
                prefs.getString(PrefKeys.CHARACTER_LAYOUT, null),
            ),
        )
    }
    var geometry by remember {
        mutableStateOf(
            KeyboardGeometry.fromPreference(prefs.getString(PrefKeys.KEYBOARD_GEOMETRY, null)),
        )
    }
    var themeName by remember {
        mutableStateOf(
            KeyboardThemeCatalog.builtIn(prefs.getString(PrefKeys.KEYBOARD_THEME, null))?.name
                ?: KeyboardThemeCatalog.defaultTheme.name,
        )
    }
    var soundPack by remember {
        mutableStateOf(
            KeyClickProfile.entries.firstOrNull { it.name == prefs.getString(PrefKeys.KEY_CLICK_PROFILE, null) }
                ?: KeyClickProfile.CHERRY_MX_BROWN,
        )
    }
    var dialog by remember { mutableStateOf<KbdDialog?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.height(8.dp))

        SettingsGroup(title = t("行为", "Behaviour")) {
            Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
                Text(
                    t("按键触控区域", "Key touch area"),
                    style = MaterialTheme.typography.titleMedium,
                    color = LocalHomeColors.current.onSurface,
                )
                Text(
                    t("数值越大越容易按准，但也更容易误触相邻按键。", "Broader values make keys easier to hit but can increase adjacent-key presses."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalHomeColors.current.onSurfaceVariant,
                )
                Slider(
                    value = sensitivity,
                    onValueChange = {
                        sensitivity = it
                        prefs.putFloat(PrefKeys.KEY_SENSITIVITY, it)
                    },
                    valueRange = 0f..10f,
                    steps = 9,
                )
                Text(
                    when {
                        sensitivity <= 3f -> t("精准", "Precise")
                        sensitivity >= 8f -> t("宽松", "Broad")
                        else -> t("均衡", "Balanced")
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = LocalHomeColors.current.primary,
                )
            }
        }

        SettingsCardGroup(
            items = listOf(
                SettingsItemData(
                    title = t("输入布局", "Typing layout"),
                    subtitle = typingLayout.displayName,
                    icon = {
                        Icon(
                            HomeIcons.Keyboard,
                            null,
                            tint = LocalHomeColors.current.primary,
                        )
                    },
                    onClick = { dialog = KbdDialog.TYPING },
                ),
                SettingsItemData(
                    title = t("大写锁定", "Caps Lock"),
                    subtitle = if (lockSync == "host")
                        t("跟随主机指示", "Follow host indicators")
                    else
                        t("在本机自行记录", "Track locally on this phone"),
                    icon = {
                        Icon(
                            HomeIcons.Settings,
                            null,
                            tint = LocalHomeColors.current.primary,
                        )
                    },
                    onClick = { dialog = KbdDialog.CAPS },
                ),
            ),
        )

        SettingsCardGroup(
            title = t("个性化", "Customization"),
            items = listOf(
                SettingsItemData(
                    title = t("布局", "Layouts"),
                    subtitle = geometry.displayName,
                    icon = {
                        Icon(
                            HomeIcons.Keyboard,
                            null,
                            tint = LocalHomeColors.current.primary,
                        )
                    },
                    onClick = { onNavigate(SettingsDestination.KEYBOARD_LAYOUTS) },
                ),
                SettingsItemData(
                    title = t("主题", "Themes"),
                    subtitle = themeName,
                    icon = {
                        Icon(
                            HomeIcons.Palette,
                            null,
                            tint = LocalHomeColors.current.primary,
                        )
                    },
                    onClick = { onNavigate(SettingsDestination.KEYBOARD_THEMES) },
                ),
                SettingsItemData(
                    title = t("按键音效包", "Key sound packs"),
                    subtitle = soundPack.label,
                    icon = {
                        Icon(
                            HomeIcons.GraphicEq,
                            null,
                            tint = LocalHomeColors.current.primary,
                        )
                    },
                    onClick = { onNavigate(SettingsDestination.SOUND_PACKS) },
                ),
            ),
        )

        Spacer(Modifier.height(32.dp))
    }

    when (dialog) {
        KbdDialog.TYPING -> ChoiceAlert(
            title = t("输入布局", "Typing layout"),
            options = KeyboardCharacterLayout.entries.map { it.displayName },
            selected = typingLayout.displayName,
            onDismiss = { dialog = null },
            onSelect = { name ->
                val layout = KeyboardCharacterLayout.entries.first { it.displayName == name }
                typingLayout = layout
                prefs.putString(PrefKeys.CHARACTER_LAYOUT, layout.preferenceValue)
                dialog = null
            },
        )
        KbdDialog.CAPS -> ChoiceAlert(
            title = t("大写锁定", "Caps Lock"),
            options = listOf(t("由主机控制", "Host controlled"), t("在本机记录", "Local on this phone")),
            selected = if (lockSync == "host") t("由主机控制", "Host controlled") else t("在本机记录", "Local on this phone"),
            onDismiss = { dialog = null },
            onSelect = {
                lockSync = if (it == t("由主机控制", "Host controlled")) "host" else "device"
                prefs.putString("lock_sync_mode", lockSync)
                dialog = null
            },
        )
        KbdDialog.LAYOUTS -> ChoiceAlert(
            title = t("布局", "Layouts"),
            options = KeyboardGeometry.entries.map { it.displayName },
            selected = geometry.displayName,
            onDismiss = { dialog = null },
            onSelect = { name ->
                val next = KeyboardGeometry.entries.first { it.displayName == name }
                geometry = next
                prefs.putString(PrefKeys.KEYBOARD_GEOMETRY, next.name)
                dialog = null
            },
        )
        KbdDialog.THEMES -> ChoiceAlert(
            title = t("主题", "Themes"),
            options = KeyboardThemeCatalog.builtIns.map { it.name },
            selected = themeName,
            onDismiss = { dialog = null },
            onSelect = { name ->
                val next = KeyboardThemeCatalog.builtIns.first { it.name == name }
                themeName = next.name
                prefs.putString(PrefKeys.KEYBOARD_THEME, next.id)
                dialog = null
            },
        )
        KbdDialog.SOUNDS -> ChoiceAlert(
            title = t("按键音效包", "Key sound packs"),
            options = KeyClickProfile.entries.map { it.label },
            selected = soundPack.label,
            onDismiss = { dialog = null },
            onSelect = { label ->
                val next = KeyClickProfile.entries.first { it.label == label }
                soundPack = next
                prefs.putString(PrefKeys.KEY_CLICK_PROFILE, next.name)
                dialog = null
            },
        )
        null -> Unit
    }
}

private enum class KbdDialog { TYPING, CAPS, LAYOUTS, THEMES, SOUNDS }

@Composable
internal fun ChoiceAlert(
    title: String,
    options: List<String>,
    selected: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                options.forEach { option ->
                    TextButton(onClick = { onSelect(option) }) {
                        Text(
                            option,
                            color = if (option == selected)
                                LocalHomeColors.current.primary
                            else
                                LocalHomeColors.current.onSurface,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(t("取消", "Cancel")) }
        },
    )
}

@Composable
internal fun InfoAlert(title: String, message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(t("确定", "OK")) }
        },
    )
}
