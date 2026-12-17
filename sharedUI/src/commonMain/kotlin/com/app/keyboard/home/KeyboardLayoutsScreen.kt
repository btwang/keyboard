// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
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
import com.app.keyboard.keyboard.KeyboardGeometry
import com.app.keyboard.prefs.AppPreferences
import com.app.keyboard.i18n.t

@Composable
fun KeyboardLayoutsScreen(prefs: AppPreferences) {
    val ids = KeyboardGeometry.entries.map { it.name }
    val savedCycle = remember {
        prefs.getString("cycle_keyboard_geometries", null)
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: ids.toSet()
    }
    var cycleSelection by remember { mutableStateOf(savedCycle) }
    val storedLayout = remember {
        KeyboardGeometry.fromPreference(prefs.getString("keyboard_geometry", null))
    }
    var selectedLayout by remember { mutableStateOf(storedLayout) }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        item {
            Text(
                t("点选一个布局即可使用。点击键盘工具栏按钮可勾选参与轮换的布局。", "Tap a layout to use it. Check the layouts included when tapping the keyboard toolbar button."),
                style = MaterialTheme.typography.bodyLarge,
                color = LocalHomeColors.current.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }
        items(KeyboardGeometry.entries.size) { index ->
            val layout = KeyboardGeometry.entries[index]
            val active = selectedLayout == layout
            Surface(
                onClick = {
                    selectedLayout = layout
                    val nextCycle = cycleSelection + layout.name
                    cycleSelection = nextCycle
                    prefs.putString("keyboard_geometry", layout.name)
                    prefs.putString("cycle_keyboard_geometries", nextCycle.joinToString(","))
                },
                shape = RoundedCornerShape(
                    topStart = if (index == 0) 28.dp else 4.dp,
                    topEnd = if (index == 0) 28.dp else 4.dp,
                    bottomStart = if (index == KeyboardGeometry.entries.lastIndex) 28.dp else 4.dp,
                    bottomEnd = if (index == KeyboardGeometry.entries.lastIndex) 28.dp else 4.dp,
                ),
                color = if (active)
                    LocalHomeColors.current.primaryContainer
                else
                    LocalHomeColors.current.surfaceVariant.copy(alpha = .55f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        HomeIcons.Keyboard,
                        null,
                        tint = LocalHomeColors.current.primary,
                    )
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 16.dp),
                    ) {
                        Text(
                            layout.displayName,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            t("加入工具栏轮换", "Include in toolbar cycle"),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (active) {
                        Icon(
                            HomeIcons.Check,
                            t("已选中", "Selected"),
                            tint = LocalHomeColors.current.primary,
                        )
                    }
                    Checkbox(
                        checked = layout.name in cycleSelection,
                        enabled = layout.name !in cycleSelection || cycleSelection.size > 1,
                        onCheckedChange = {
                            val nextCycle = if (layout.name in cycleSelection) {
                                cycleSelection - layout.name
                            } else {
                                cycleSelection + layout.name
                            }
                            val nextSelectedName = if (layout.name in nextCycle) {
                                layout.name
                            } else {
                                cycleSelection.firstOrNull { it != layout.name } ?: ids.first()
                            }
                            cycleSelection = nextCycle
                            selectedLayout = KeyboardGeometry.valueOf(nextSelectedName)
                            prefs.putString("cycle_keyboard_geometries", nextCycle.joinToString(","))
                            prefs.putString("keyboard_geometry", nextSelectedName)
                        },
                    )
                }
            }
        }
    }
}
