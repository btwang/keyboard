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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.app.keyboard.prefs.AppPreferences
import kotlinx.coroutines.launch

private val AccentColors = listOf(
    Color(0xFF0A3D91), // Bluke Blue
    Color(0xFFD32F2F), // Red
    Color(0xFFC2185B), // Pink
    Color(0xFF7B1FA2), // Purple
    Color(0xFF512DA8), // Deep Purple
    Color(0xFF303F9F), // Indigo
    Color(0xFF1976D2), // Blue
    Color(0xFF0288D1), // Light Blue
    Color(0xFF0097A7), // Cyan
    Color(0xFF00796B), // Teal
    Color(0xFF388E3C), // Green
    Color(0xFF689F38), // Light Green
    Color(0xFFAFB42B), // Lime
    Color(0xFFFBC02D), // Yellow
    Color(0xFFFFA000), // Amber
    Color(0xFFF57C00), // Orange
    Color(0xFFE64A19), // Deep Orange
    Color(0xFF5D4037), // Brown
    Color(0xFF616161), // Grey
    Color(0xFF455A64), // Blue Grey
)

private val PALETTE_STYLES = listOf(
    "Tonal Spot", "Vibrant", "Expressive", "Rainbow",
    "Fruit Salad", "Fidelity", "Content", "Neutral", "Monochrome",
)

@Composable
fun LookFeelScreen(
    prefs: AppPreferences,
    onNavigate: (SettingsDestination) -> Unit,
) {
    val dynamicSupported = isDynamicColorSupported()
    var dynamicColor by remember {
        mutableStateOf(prefs.getBoolean("dynamic_color", dynamicSupported))
    }
    var accentColorIndex by remember {
        mutableStateOf(prefs.getInt("accent_color_index", 0))
    }
    var paletteStyle by remember {
        mutableStateOf(prefs.getString("palette_style", "Tonal Spot") ?: "Tonal Spot")
    }
    var themeMode by remember { mutableStateOf(prefs.getInt("theme_mode", 0)) }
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
            val pageCount = (AccentColors.size + 3) / 4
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
                            if (index < AccentColors.size) {
                                val color = AccentColors[index]
                                val isSelected = accentColorIndex == index
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .clickable {
                                            accentColorIndex = index
                                            prefs.putInt("accent_color_index", index)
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
            title = "Color Palette",
            items = listOf(
                SettingsItemData(
                    title = "Dynamic colors",
                    subtitle = "Automatically set the app theme according to the device wallpaper",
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
                            enabled = dynamicSupported,
                            onCheckedChange = {
                                dynamicColor = it
                                prefs.putBoolean("dynamic_color", it)
                            },
                        )
                    },
                ),
                SettingsItemData(
                    title = "Palette style",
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
            title = "Additional settings",
            items = listOf(
                SettingsItemData(
                    title = "Dark theme",
                    subtitle = when (themeMode) {
                        0 -> "System"
                        1 -> "Off"
                        else -> "On"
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
                    title = "Haptics & Vibration",
                    subtitle = "Interactive haptics for touch feedback",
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
                    title = "Enable sounds",
                    subtitle = "Play sound effect on key press",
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
            title = { Text("Palette style") },
            text = {
                Column {
                    PALETTE_STYLES.forEach { option ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                                .clickable {
                                    paletteStyle = option
                                    prefs.putString("palette_style", option)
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
                TextButton(onClick = { paletteDialog = false }) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { paletteDialog = false }) { Text("Cancel") }
            },
        )
    }
}
