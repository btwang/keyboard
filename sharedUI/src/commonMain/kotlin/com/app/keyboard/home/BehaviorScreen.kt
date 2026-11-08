package com.app.keyboard.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.keyboard.prefs.AppPreferences

@Composable
fun BehaviorScreen(prefs: AppPreferences) {
    var autoConnect by remember {
        mutableStateOf(prefs.getBoolean("auto_connect", true))
    }
    var hideUnknown by remember {
        mutableStateOf(prefs.getBoolean("hide_unknown", false))
    }
    var hideUnlikely by remember {
        mutableStateOf(prefs.getBoolean("hide_unsupported", true))
    }
    var showMac by remember {
        mutableStateOf(prefs.getBoolean("show_mac", false))
    }
    var keepAudio by remember {
        mutableStateOf(prefs.getBoolean("disconnect_audio_profiles", false))
    }
    var volumeHost by remember {
        mutableStateOf(prefs.getBoolean("media_hardware_volume_remote", false))
    }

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
                    title = "Reconnect on launch",
                    subtitle = "Try the most recently connected host when Bluetooth is ready",
                    icon = {
                        Icon(
                            HomeIcons.BluetoothConnected,
                            null,
                            tint = LocalHomeColors.current.primary,
                        )
                    },
                    action = {
                        Switch(autoConnect, {
                            autoConnect = it
                            prefs.putBoolean("auto_connect", it)
                        })
                    },
                ),
                SettingsItemData(
                    title = "Hide unnamed devices",
                    subtitle = "Do not show scan results without a device name",
                    icon = {
                        Icon(
                            HomeIcons.Warning,
                            null,
                            tint = LocalHomeColors.current.primary,
                        )
                    },
                    action = {
                        Switch(hideUnknown, {
                            hideUnknown = it
                            prefs.putBoolean("hide_unknown", it)
                        })
                    },
                ),
                SettingsItemData(
                    title = "Hide unlikely hosts",
                    subtitle = "Filter devices that do not appear able to accept input",
                    icon = {
                        Icon(
                            HomeIcons.FilterAltOff,
                            null,
                            tint = LocalHomeColors.current.primary,
                        )
                    },
                    action = {
                        Switch(hideUnlikely, {
                            hideUnlikely = it
                            prefs.putBoolean("hide_unsupported", it)
                        })
                    },
                ),
                SettingsItemData(
                    title = "Show MAC addresses",
                    subtitle = "Useful when similarly named Bluetooth devices are nearby",
                    icon = {
                        Icon(
                            HomeIcons.Fingerprint,
                            null,
                            tint = LocalHomeColors.current.primary,
                        )
                    },
                    action = {
                        Switch(showMac, {
                            showMac = it
                            prefs.putBoolean("show_mac", it)
                        })
                    },
                ),
                SettingsItemData(
                    title = "Keep audio on this phone",
                    subtitle = "Best-effort workaround when a host takes over phone audio",
                    icon = {
                        Icon(
                            HomeIcons.MusicNote,
                            null,
                            tint = LocalHomeColors.current.primary,
                        )
                    },
                    action = {
                        Switch(keepAudio, {
                            keepAudio = it
                            prefs.putBoolean("disconnect_audio_profiles", it)
                        })
                    },
                ),
                SettingsItemData(
                    title = "Volume buttons control host volume",
                    subtitle = "Only while Multimedia is open",
                    icon = {
                        Icon(
                            HomeIcons.VolumeUp,
                            null,
                            tint = LocalHomeColors.current.primary,
                        )
                    },
                    action = {
                        Switch(volumeHost, {
                            volumeHost = it
                            prefs.putBoolean("media_hardware_volume_remote", it)
                        })
                    },
                ),
            ),
        )

        Spacer(Modifier.height(32.dp))
    }
}
