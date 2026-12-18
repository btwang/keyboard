// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.app.keyboard.input.PlatformBackHandler
import com.app.keyboard.prefs.AppPreferences
import com.app.keyboard.i18n.t

/** 设置导航目标。 */
enum class SettingsDestination(private val zh: String, private val en: String) {
    ROOT("设置", "Settings"),
    LOOK_FEEL("外观与手感", "Look & Feel"),
    DARK_THEME("深色主题", "Dark theme"),
    KEYBOARD("键盘", "Keyboard"),
    KEYBOARD_LAYOUTS("键盘布局", "Keyboard layouts"),
    KEYBOARD_THEMES("键盘主题", "Keyboard themes"),
    SOUND_PACKS("按键音效包", "Key sound packs"),
    CONTROLLER("手柄", "Controller"),
    BEHAVIOR("控制与连接", "Controls & connection"),
    CONNECTION_MODE("连接方式", "Connection mode"),
    HELP("帮助与指引", "Help & Guide"),
    ABOUT("关于", "About"),
    LICENSES("开源许可", "Licenses"),
    DEVELOPER("开发者选项", "Developer Options"),
    BLE_BENCH("BLE 压力测试", "BLE Stress Test"),
    DIAGNOSTICS("诊断日志", "Diagnostics"),
    ;

    val title: String get() = t(zh, en)
}

/**
 * 设置入口：LargeTopAppBar + 内部返回栈，精确对齐 旧版
 * 各 Activity 的 LargeTopAppBar 折叠风格。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsHost(
    prefs: AppPreferences,
    themeState: HomeThemeState,
    controller: com.app.keyboard.ble.BleDeviceSelectionController,
    onClose: () -> Unit,
) {
    var destination by remember { mutableStateOf(SettingsDestination.ROOT) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    PlatformBackHandler {
        if (destination == SettingsDestination.ROOT) onClose() else destination = SettingsDestination.ROOT
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = LocalHomeColors.current.background,
        contentColor = LocalHomeColors.current.onSurface,
        topBar = {
            LargeTopAppBar(
                title = { androidx.compose.material3.Text(destination.title) },
                navigationIcon = {
                    Icon(
                        imageVector = HomeIcons.ArrowBack,
                        contentDescription = "Back",
                        modifier = Modifier.clickable {
                            if (destination == SettingsDestination.ROOT) {
                                onClose()
                            } else {
                                destination = SettingsDestination.ROOT
                            }
                        },
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = LocalHomeColors.current.surface,
                    scrolledContainerColor = LocalHomeColors.current.surface,
                    titleContentColor = LocalHomeColors.current.onSurface,
                    navigationIconContentColor = LocalHomeColors.current.onSurface,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (destination) {
                SettingsDestination.ROOT -> SettingsRootScreen(
                    prefs = prefs,
                    onNavigate = { destination = it },
                )
                SettingsDestination.LOOK_FEEL -> LookFeelScreen(
                    prefs = prefs,
                    themeState = themeState,
                    onNavigate = { destination = it },
                )
                SettingsDestination.DARK_THEME -> DarkThemeScreen(themeState = themeState)
                SettingsDestination.KEYBOARD -> KeyboardPrefScreen(
                    prefs = prefs,
                    onNavigate = { destination = it },
                )
                SettingsDestination.KEYBOARD_LAYOUTS -> KeyboardLayoutsScreen(prefs = prefs)
                SettingsDestination.KEYBOARD_THEMES -> KeyboardThemesScreen(prefs = prefs)
                SettingsDestination.SOUND_PACKS -> SoundPacksScreen(prefs = prefs)
                SettingsDestination.CONTROLLER -> ControllerPrefScreen(prefs = prefs)
                SettingsDestination.BEHAVIOR -> BehaviorScreen(prefs = prefs)
                SettingsDestination.CONNECTION_MODE -> ConnectionModeScreen(prefs = prefs)
                SettingsDestination.HELP -> HelpGuideScreen()
                SettingsDestination.ABOUT -> AboutScreen(
                    prefs = prefs,
                    onNavigate = { destination = it },
                )
                SettingsDestination.LICENSES -> LicensesScreen()
                SettingsDestination.DEVELOPER -> DeveloperScreen(
                    prefs = prefs,
                    onExit = { destination = SettingsDestination.ROOT },
                    onOpenBleBench = { destination = SettingsDestination.BLE_BENCH },
                )
                SettingsDestination.DIAGNOSTICS -> DiagnosticsScreen(prefs = prefs)
                SettingsDestination.BLE_BENCH -> BleBenchScreen(
                    controller = controller,
                    onExit = { destination = SettingsDestination.DEVELOPER },
                )
            }
        }
    }
}
