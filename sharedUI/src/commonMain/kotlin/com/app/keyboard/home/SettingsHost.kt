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

/** 设置导航目标。 */
enum class SettingsDestination(val title: String) {
    ROOT("Settings"),
    LOOK_FEEL("Look & Feel"),
    DARK_THEME("Dark theme"),
    KEYBOARD("Keyboard"),
    KEYBOARD_LAYOUTS("Keyboard layouts"),
    KEYBOARD_THEMES("Keyboard themes"),
    SOUND_PACKS("Key sound packs"),
    CONTROLLER("Controller"),
    BEHAVIOR("Controls & connection"),
    HELP("Help & Guide"),
    ABOUT("About"),
    LICENSES("Licenses"),
    DEVELOPER("Developer Options"),
    BLE_BENCH("BLE Stress Test"),
}

/**
 * 设置入口：LargeTopAppBar + 内部返回栈，精确对齐 bluke-main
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
                SettingsDestination.BLE_BENCH -> BleBenchScreen(
                    controller = controller,
                    onExit = { destination = SettingsDestination.DEVELOPER },
                )
            }
        }
    }
}
