// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.keyboard.prefs.AppPreferences
import kotlinx.coroutines.launch
import com.app.keyboard.i18n.t

@Composable
fun LookFeelScreen(
    prefs: AppPreferences,
    themeState: HomeThemeState,
    onNavigate: (SettingsDestination) -> Unit,
) {
    val dynamicColor = themeState.dynamicColor
    val accentColorIndex = themeState.accentColorIndex
    val paletteStyle = themeState.paletteStyle
    val themeMode = themeState.themeMode

    var haptics by remember {
        mutableStateOf(prefs.getBoolean("haptics_enabled", true))
    }
    var sounds by remember {
        mutableStateOf(prefs.getBoolean("key_sound_enabled", true))
    }

    var paletteDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.height(8.dp))

        Icon(
            imageVector = HomeIcons.FormatPaint,
            contentDescription = null,
            modifier = Modifier
                .height(100.dp)
                .align(Alignment.CenterHorizontally),
            tint = LocalHomeColors.current.primary.copy(alpha = 0.5f),
        )

        if (!dynamicColor) {
            val pageCount = (HomeAccentColors.size + 3) / 4
            val pagerState = androidx.compose.foundation.pager.rememberPagerState(
                initialPage = 0,
                initialPageOffsetFraction = 0f,
                pageCount = { pageCount },
            )
            val coroutineScope = rememberCoroutineScope()

            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                androidx.compose.foundation.pager.HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    pageSpacing = 16.dp,
                ) { page ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        val startIndex = page * 4
                        for (i in 0 until 4) {
                            val index = startIndex + i
                            if (index < HomeAccentColors.size) {
                                val color = HomeAccentColors[index]
                                val isSelected = accentColorIndex == index
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .clickable {
                                            themeState.updateAccentColorIndex(index)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isSelected) {
                                        Surface(
                                            shape = CircleShape,
                                            color = LocalHomeColors.current.surface.copy(alpha = 0.4f),
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                HomeIcons.Check,
                                                contentDescription = null,
                                                modifier = Modifier.padding(6.dp),
                                                tint = LocalHomeColors.current.onSurface,
                                            )
                                        }
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.size(64.dp))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    repeat(pageCount) { iteration ->
                        val isSelected = pagerState.currentPage == iteration
                        val color = if (isSelected)
                            LocalHomeColors.current.primary
                        else
                            LocalHomeColors.current.onSurfaceVariant.copy(alpha = 0.3f)
                        val size = if (isSelected) 14.dp else 10.dp
                        Box(
                            modifier = Modifier
                                .padding(6.dp)
                                .size(size)
                                .clip(CircleShape)
                                .background(color)
                                .clickable {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(iteration)
                                    }
                                },
                        )
                    }
                }
            }
        }

        SettingsCardGroup(
            title = t("配色方案", "Color Palette"),
            items = listOf(
                SettingsItemData(
                    title = t("动态取色", "Dynamic colors"),
                    subtitle = t("跟随设备壁纸自动切换应用主题", "Automatically set the app theme according to the device wallpaper"),
                    icon = {
                        Icon(
                            HomeIcons.FormatPaint,
                            null,
                            tint = LocalHomeColors.current.primary,
                        )
                    },
                    action = {
                        Switch(
                            checked = dynamicColor,
                            enabled = isDynamicColorSwitchEnabled(),
                            onCheckedChange = {
                                themeState.updateDynamicColor(it)
                            },
                        )
                    },
                ),
                SettingsItemData(
                    title = t("调色板样式", "Palette style"),
                    subtitle = paletteStyle,
                    icon = {
                        Icon(
                            HomeIcons.Palette,
                            null,
                            tint = LocalHomeColors.current.primary,
                        )
                    },
                    onClick = { paletteDialog = true },
                ),
            ),
        )

        SettingsCardGroup(
            title = t("其他设置", "Additional settings"),
            items = listOf(
                SettingsItemData(
                    title = t("深色主题", "Dark theme"),
                    subtitle = when (themeMode) {
                        0 -> t("跟随系统", "System")
                        1 -> t("关", "Off")
                        else -> t("开", "On")
                    },
                    icon = {
                        Icon(
                            HomeIcons.DarkMode,
                            null,
                            tint = LocalHomeColors.current.primary,
                        )
                    },
                    onClick = { onNavigate(SettingsDestination.DARK_THEME) },
                ),
                SettingsItemData(
                    title = t("触感与振动", "Haptics & Vibration"),
                    subtitle = t("触摸反馈时提供交互振动", "Interactive haptics for touch feedback"),
                    icon = {
                        Icon(
                            HomeIcons.Vibration,
                            null,
                            tint = LocalHomeColors.current.primary,
                        )
                    },
                    action = {
                        Switch(
                            checked = haptics,
                            onCheckedChange = {
                                haptics = it
                                prefs.putBoolean("haptics_enabled", it)
                            },
                        )
                    },
                ),
                SettingsItemData(
                    title = t("启用按键音", "Enable sounds"),
                    subtitle = t("按下按键时播放音效", "Play sound effect on key press"),
                    icon = {
                        Icon(
                            HomeIcons.VolumeUp,
                            null,
                            tint = LocalHomeColors.current.primary,
                        )
                    },
                    action = {
                        Switch(
                            checked = sounds,
                            onCheckedChange = {
                                sounds = it
                                prefs.putBoolean("key_sound_enabled", it)
                                prefs.putBoolean("sound_toggle", it)
                            },
                        )
                    },
                ),
            ),
        )

        Spacer(Modifier.height(32.dp))
    }

    if (paletteDialog) {
        AlertDialog(
            onDismissRequest = { paletteDialog = false },
            title = { Text(t("调色板样式", "Palette style")) },
            text = {
                Column {
                    HomePaletteStyles.forEach { option ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                                .clickable {
                                    themeState.updatePaletteStyle(option)
                                    paletteDialog = false
                                },
                        ) {
                            RadioButton(
                                selected = option == paletteStyle,
                                onClick = null,
                            )
                            Spacer(Modifier.width(16.dp))
                            Text(option)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { paletteDialog = false }) { Text(t("确定", "Confirm")) }
            },
            dismissButton = {
                TextButton(onClick = { paletteDialog = false }) { Text(t("取消", "Cancel")) }
            },
        )
    }
}
