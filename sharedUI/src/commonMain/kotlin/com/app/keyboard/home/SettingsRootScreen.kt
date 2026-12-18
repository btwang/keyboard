// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.keyboard.ble.model.ScanFilter
import com.app.keyboard.i18n.AppLanguage
import com.app.keyboard.i18n.LocaleState
import com.app.keyboard.i18n.t
import com.app.keyboard.prefs.AppPreferences
import com.app.keyboard.prefs.PrefKeys

/**
 * 顶层设置菜单，对齐旧版设计：SettingsActivity 的三组导航。
 * 顶部新增「语言 / Language」一组，可在中英文之间即时切换。
 */
@Composable
fun SettingsRootScreen(
    prefs: AppPreferences,
    onNavigate: (SettingsDestination) -> Unit,
) {
    val isDevMode = remember { prefs.getBoolean("is_developer_mode", false) }
    val connectionMode = remember { prefs.getString(PrefKeys.CONNECT_MODE, PrefKeys.CONNECT_MODE_BLE) }
    val primary = LocalHomeColors.current.primary

    androidx.compose.foundation.layout.Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.height(8.dp))

        SettingsCardGroup(
            title = t("语言", "Language"),
            items = listOf(
                SettingsItemData(
                    title = t("界面语言", "App language"),
                    subtitle = t("中文 / English", "中文 / English"),
                    action = { LanguageSwitcher(prefs) },
                ),
            ),
        )

        SettingsCardGroup(
            title = t("个性化", "Personalization"),
            items = listOf(
                SettingsItemData(
                    title = t("外观与手感", "Look & Feel"),
                    subtitle = t("应用配色、深色主题、触感反馈与按键音", "App colors, dark theme, haptics, and key sounds"),
                    icon = { Icon(HomeIcons.ColorLens, null, tint = primary) },
                    onClick = { onNavigate(SettingsDestination.LOOK_FEEL) },
                ),
                SettingsItemData(
                    title = t("键盘", "Keyboard"),
                    subtitle = t("输入行为、布局、主题与按键音", "Typing behavior, layouts, themes, and key sounds"),
                    icon = { Icon(HomeIcons.Keyboard, null, tint = primary) },
                    onClick = { onNavigate(SettingsDestination.KEYBOARD) },
                ),
                SettingsItemData(
                    title = t("手柄", "Controller"),
                    subtitle = t("手柄行为与兼容性", "Gamepad behavior and compatibility"),
                    icon = { Icon(HomeIcons.Gamepad, null, tint = primary) },
                    onClick = { onNavigate(SettingsDestination.CONTROLLER) },
                ),
            ),
        )

        SettingsCardGroup(
            title = t("控制与连接", "Controls & connection"),
            items = listOf(
                SettingsItemData(
                    title = t("行为", "Behavior"),
                    subtitle = t("蓝牙发现、重连与远程控制", "Bluetooth discovery, reconnect, and remote controls"),
                    icon = { Icon(HomeIcons.Settings, null, tint = primary) },
                    onClick = { onNavigate(SettingsDestination.BEHAVIOR) },
                ),
                SettingsItemData(
                    title = t("连接方式", "Connection mode"),
                    subtitle = if (connectionMode == PrefKeys.CONNECT_MODE_CLASSIC) {
                        t("经典蓝牙 HID · 不过滤名称，可连电脑", "Classic HID · no name filter, can connect to a PC")
                    } else {
                        t("BLE · 只连 XP_ 外设", "BLE · XP_ devices only")
                    },
                    icon = { Icon(HomeIcons.Bluetooth, null, tint = primary) },
                    onClick = { onNavigate(SettingsDestination.CONNECTION_MODE) },
                ),
                SettingsItemData(
                    title = t("BLE 压力测试", "BLE Stress Test"),
                    subtitle = t("发送随机数据包，监测吞吐与 Notify", "Send random packets, monitor throughput and Notify"),
                    icon = { Icon(HomeIcons.ListAlt, null, tint = primary) },
                    onClick = { onNavigate(SettingsDestination.BLE_BENCH) },
                ),
            ),
        )

        val supportItems = buildList {
            add(
                SettingsItemData(
                    title = t("帮助与排障", "Help & troubleshooting"),
                    subtitle = t("配对修复、手柄设置、浏览器游戏与已知限制", "Pairing repair, controller setup, browser games, and limitations"),
                    icon = { Icon(HomeIcons.HelpOutline, null, tint = primary) },
                    onClick = { onNavigate(SettingsDestination.HELP) },
                ),
            )
            add(
                SettingsItemData(
                    title = t("诊断日志", "Diagnostics"),
                    subtitle = t(
                        "记录滑动与蓝牙写入时延，导出报告反馈卡顿问题",
                        "Record scroll and BLE write latency, export a report when input lags",
                    ),
                    icon = { Icon(HomeIcons.BugReport, null, tint = primary) },
                    onClick = { onNavigate(SettingsDestination.DIAGNOSTICS) },
                ),
            )
            add(
                SettingsItemData(
                    title = t("关于", "About"),
                    subtitle = t("版本、贡献者、许可与支持", "Version, contributors, licenses, and support"),
                    icon = { Icon(HomeIcons.Info, null, tint = primary) },
                    onClick = { onNavigate(SettingsDestination.ABOUT) },
                ),
            )
            if (isDevMode) {
                add(
                    SettingsItemData(
                        title = t("开发者选项", "Developer options"),
                        subtitle = t("测试与调试开关", "Testing and debugging controls"),
                        icon = { Icon(HomeIcons.Code, null, tint = primary) },
                        onClick = { onNavigate(SettingsDestination.DEVELOPER) },
                    ),
                )
            }
        }
        SettingsCardGroup(
            title = t("支持", "Support"),
            items = supportItems,
        )

        Spacer(Modifier.height(32.dp))
    }
}

/** 中 / EN 分段按钮，点击即写入偏好并立即切换界面语言。 */
@Composable
private fun LanguageSwitcher(prefs: AppPreferences) {
    val current = LocaleState.language
    Row(verticalAlignment = Alignment.CenterVertically) {
        LanguageChip(
            label = "中文",
            selected = current == AppLanguage.ZH,
            onClick = {
                LocaleState.set(AppLanguage.ZH)
                prefs.putString(PrefKeys.LANGUAGE, AppLanguage.ZH.code)
            },
        )
        Spacer(Modifier.width(8.dp))
        LanguageChip(
            label = "EN",
            selected = current == AppLanguage.EN,
            onClick = {
                LocaleState.set(AppLanguage.EN)
                prefs.putString(PrefKeys.LANGUAGE, AppLanguage.EN.code)
            },
        )
    }
}

@Composable
private fun LanguageChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalHomeColors.current
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) colors.primary.copy(alpha = 0.24f) else colors.surface.copy(alpha = 0.6f),
        modifier = Modifier.clickable { onClick() },
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.primary else colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
        )
    }
}
