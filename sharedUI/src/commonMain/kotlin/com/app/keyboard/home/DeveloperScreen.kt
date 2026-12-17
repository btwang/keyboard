// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.keyboard.prefs.AppPreferences
import com.app.keyboard.i18n.t

@Composable
fun DeveloperScreen(
    prefs: AppPreferences,
    onExit: () -> Unit,
    onOpenBleBench: () -> Unit = {},
) {
    var isDevMode by remember {
        mutableStateOf(prefs.getBoolean("is_developer_mode", false))
    }
    var mockUpdate by remember {
        mutableStateOf(prefs.getBoolean("mock_update_popup", false))
    }
    var mockGamepad by remember {
        mutableStateOf(prefs.getBoolean("mock_gamepad_guide", false))
    }
    var mockTrouble by remember {
        mutableStateOf(prefs.getBoolean("mock_troubleshooting_nudge", false))
    }
    var errorMenu by remember { mutableStateOf(false) }
    var logsDialog by remember { mutableStateOf(false) }

    val errorOptions = listOf(
        t("无", "None"), t("蓝牙被关闭", "Bluetooth Disabled"), t("设备不支持", "Device Unsupported"), t("HID 不支持", "HID Unsupported"),
    )
    val mockBtDisabled = prefs.getBoolean("mock_bt_disabled", false)
    val mockUnsupported = prefs.getBoolean("mock_device_unsupported", false)
    val mockHid = prefs.getBoolean("mock_hid_unsupported", false)
    val currentError = when {
        mockBtDisabled -> t("蓝牙被关闭", "Bluetooth Disabled")
        mockUnsupported -> t("设备不支持", "Device Unsupported")
        mockHid -> t("HID 不支持", "HID Unsupported")
        else -> t("无", "None")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.height(8.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            colors = CardDefaults.cardColors(
                containerColor = LocalHomeColors.current.errorContainer,
            ),
        ) {
            Text(
                text = t("警告：这些开关仅供开发调试使用，可能导致应用异常、模拟报错或体验下降。", "WARNING: These settings are intended for development use only. They may cause the app to malfunction, mock errors, or degrade your experience."),
                color = LocalHomeColors.current.onErrorContainer,
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                t("开发者模式", "Developer Mode"),
                style = MaterialTheme.typography.titleMedium,
                color = LocalHomeColors.current.onSurface,
            )
            Switch(
                checked = isDevMode,
                onCheckedChange = {
                    isDevMode = it
                    prefs.putBoolean("is_developer_mode", it)
                    if (!it) {
                        prefs.putBoolean("mock_update_popup", false)
                        prefs.putBoolean("mock_bt_disabled", false)
                        prefs.putBoolean("mock_device_unsupported", false)
                        prefs.putBoolean("mock_hid_unsupported", false)
                        prefs.putBoolean("mock_gamepad_guide", false)
                        prefs.putBoolean("mock_troubleshooting_nudge", false)
                        onExit()
                    }
                },
            )
        }

        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

        SettingsCardGroup(
            title = t("调试与模拟", "Debug & Mocks"),
            items = listOf(
                SettingsItemData(
                    title = t("BLE 压力测试", "BLE Stress Test"),
                    subtitle = t("发送随机数据包，监测吞吐与 Notify", "Send random packets, monitor throughput and Notify"),
                    icon = {
                        Icon(
                            HomeIcons.ListAlt,
                            null,
                            tint = LocalHomeColors.current.primary,
                        )
                    },
                    onClick = onOpenBleBench,
                ),
                SettingsItemData(
                    title = t("开发者日志", "Developer Logs"),
                    subtitle = t("实时蓝牙数据包与系统日志", "Live Bluetooth packets and OS logs"),
                    icon = {
                        Icon(
                            HomeIcons.ListAlt,
                            null,
                            tint = LocalHomeColors.current.primary,
                        )
                    },
                    onClick = { logsDialog = true },
                ),
                SettingsItemData(
                    title = t("强制弹出更新提示", "Force App Update Popup"),
                    subtitle = t("在首页模拟一次应用更新", "Mocks an app update on HomeScreen"),
                    action = {
                        Switch(mockUpdate, {
                            mockUpdate = it
                            prefs.putBoolean("mock_update_popup", it)
                        })
                    },
                ),
                SettingsItemData(
                    title = t("强制显示手柄引导", "Force Gamepad Guide"),
                    subtitle = t("在首页显示首次使用的手柄指引", "Shows the first-use controller guidance on Home"),
                    action = {
                        Switch(mockGamepad, {
                            mockGamepad = it
                            prefs.putBoolean("mock_gamepad_guide", it)
                        })
                    },
                ),
                SettingsItemData(
                    title = t("强制显示排障提示", "Force Troubleshooting Nudge"),
                    subtitle = t("在首页显示上下文连接帮助卡片", "Shows the contextual connection-help card on Home"),
                    action = {
                        Switch(mockTrouble, {
                            mockTrouble = it
                            prefs.putBoolean("mock_troubleshooting_nudge", it)
                        })
                    },
                ),
                SettingsItemData(
                    title = t("首页错误状态", "Home Screen Error State"),
                    subtitle = t("强制界面进入指定错误状态", "Force UI into specific error state"),
                    action = {
                        Box {
                            TextButton(onClick = { errorMenu = true }) {
                                Text(currentError)
                            }
                            DropdownMenu(
                                expanded = errorMenu,
                                onDismissRequest = { errorMenu = false },
                            ) {
                                errorOptions.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option) },
                                        onClick = {
                                            prefs.putBoolean(
                                                "mock_bt_disabled",
                                                option == t("蓝牙被关闭", "Bluetooth Disabled"),
                                            )
                                            prefs.putBoolean(
                                                "mock_device_unsupported",
                                                option == t("设备不支持", "Device Unsupported"),
                                            )
                                            prefs.putBoolean(
                                                "mock_hid_unsupported",
                                                option == t("HID 不支持", "HID Unsupported"),
                                            )
                                            errorMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    },
                ),
            ),
        )

        Spacer(Modifier.height(24.dp))
        Text(
            text = "🐱",
            style = MaterialTheme.typography.displayLarge,
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
        )
        Spacer(Modifier.height(16.dp))
    }

    if (logsDialog) {
        InfoAlert(
            title = t("开发者日志", "Developer Logs"),
            message = t("蓝牙数据包日志可通过平台 BLE 控制器查看。", "Bluetooth packet logging is available through the platform BLE controller."),
        ) { logsDialog = false }
    }
}
