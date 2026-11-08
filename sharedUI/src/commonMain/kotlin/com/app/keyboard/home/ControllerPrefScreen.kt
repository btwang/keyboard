package com.app.keyboard.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.keyboard.prefs.AppPreferences

@Composable
fun ControllerPrefScreen(prefs: AppPreferences) {
    var dpadMode by remember {
        mutableStateOf(prefs.getString("gamepad_dpad_mode", "native") ?: "native")
    }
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
                    subtitle = dpadMode.replaceFirstChar { it.uppercase() },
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
        ChoiceAlert(
            title = "Controller compatibility",
            options = listOf("Native", "Android", "Web"),
            selected = dpadMode.replaceFirstChar { it.uppercase() },
            onDismiss = { dialog = false },
            onSelect = {
                dpadMode = it.lowercase()
                prefs.putString("gamepad_dpad_mode", it.lowercase())
                dialog = false
            },
        )
    }
}
