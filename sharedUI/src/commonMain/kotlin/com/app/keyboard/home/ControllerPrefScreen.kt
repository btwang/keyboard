package com.app.keyboard.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.keyboard.prefs.AppPreferences

private const val DPAD_KEY = "gamepad_dpad_output_mode"

private data class DpadOption(
    val value: String,
    val label: String,
    val description: String,
)

private val DpadOptions = listOf(
    DpadOption(
        "native_hat",
        "Native",
        "Windows/Linux games · standard HID hat",
    ),
    DpadOption(
        "android",
        "Android",
        "Android games · Z/Rz right stick, Android buttons and HID hat. Switches live without reconnecting.",
    ),
    DpadOption(
        "web_buttons",
        "Web",
        "Browser games · D-pad buttons 12–15",
    ),
)

private fun optionFor(value: String?): DpadOption =
    DpadOptions.firstOrNull { it.value == value } ?: DpadOptions.first()

@Composable
fun ControllerPrefScreen(prefs: AppPreferences) {
    val current = optionFor(prefs.getString(DPAD_KEY, null))
    var dialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.height(8.dp))

        SettingsCardGroup(
            title = "Behaviour",
            items = listOf(
                SettingsItemData(
                    title = "Controller compatibility",
                    subtitle = current.description,
                    icon = {
                        Icon(
                            HomeIcons.Gamepad,
                            null,
                            tint = LocalHomeColors.current.primary,
                        )
                    },
                    onClick = { dialog = true },
                ),
            ),
        )
    }

    if (dialog) {
        AlertDialog(
            onDismissRequest = { dialog = false },
            title = { Text("Controller compatibility") },
            text = {
                Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Use Native for Windows/Linux games, Android for games on Android, or Web when a browser game ignores directions. All modes switch live without reconnecting. After updating to the shared controller descriptor, forget both devices and pair again once. Games may not support Share or touchpad-click.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalHomeColors.current.onSurfaceVariant,
                    )
                    DpadOptions.forEach { option ->
                        SettingsCardGroup(
                            items = listOf(
                                SettingsItemData(
                                    title = option.label,
                                    action = {
                                        RadioButton(
                                            selected = option.value == current.value,
                                            onClick = {
                                                prefs.putString(DPAD_KEY, option.value)
                                                dialog = false
                                            },
                                        )
                                    },
                                    onClick = {
                                        prefs.putString(DPAD_KEY, option.value)
                                        dialog = false
                                    },
                                ),
                            ),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { dialog = false }) { Text("Cancel") }
            },
        )
    }
}
