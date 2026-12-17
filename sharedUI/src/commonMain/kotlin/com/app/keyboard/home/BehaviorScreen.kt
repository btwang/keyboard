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
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.keyboard.prefs.AppPreferences
import com.app.keyboard.i18n.t

@Composable
fun BehaviorScreen(prefs: AppPreferences) {
    var autoConnect by remember {
        mutableStateOf(prefs.getBoolean("auto_connect", true))
    }
    var autoScan by remember {
        mutableStateOf(prefs.getBoolean(com.app.keyboard.prefs.PrefKeys.AUTO_SCAN, true))
    }
    var hideUnknown by remember {
        mutableStateOf(prefs.getBoolean("hide_unknown", false))
    }
    var hideUnlikely by remember {
        mutableStateOf(prefs.getBoolean("hide_unsupported", false))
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
            title = t("行为", "Behaviour"),
            items = listOf(
                SettingsItemData(
                    title = t("启动时重连", "Reconnect on launch"),
                    subtitle = t("蓝牙就绪时尝试连接最近使用的主机", "Try the most recently connected host when Bluetooth is ready"),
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
                    title = t("自动扫描", "Auto scan"),
                    subtitle = t(
                        "进入设备页就自动开始扫描并列出结果，无需手动点「扫描」",
                        "Start scanning and list results as soon as the device page opens, no need to tap Scan",
                    ),
                    icon = {
                        Icon(
                            HomeIcons.Bluetooth,
                            null,
                            tint = LocalHomeColors.current.primary,
                        )
                    },
                    action = {
                        Switch(autoScan, {
                            autoScan = it
                            prefs.putBoolean(com.app.keyboard.prefs.PrefKeys.AUTO_SCAN, it)
                        })
                    },
                ),
                SettingsItemData(
                    title = t("隐藏无名设备", "Hide unnamed devices"),
                    subtitle = t("不显示没有设备名称的扫描结果", "Do not show scan results without a device name"),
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
                    title = t("隐藏不太可能的主机", "Hide unlikely hosts"),
                    subtitle = t("过滤掉看起来无法接收输入的设备", "Filter devices that do not appear able to accept input"),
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
                    title = t("显示 MAC 地址", "Show MAC addresses"),
                    subtitle = t("附近有同名蓝牙设备时很有用", "Useful when similarly named Bluetooth devices are nearby"),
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
                    title = t("音频保留在本机", "Keep audio on this phone"),
                    subtitle = t("当主机接管手机音频时的尽力兼容处理", "Best-effort workaround when a host takes over phone audio"),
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
                    title = t("音量键控制主机音量", "Volume buttons control host volume"),
                    subtitle = t("仅在多媒体页打开时", "Only while Multimedia is open"),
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
