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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.app.keyboard.keyboard.CUSTOM_KEYBOARD_THEME_PREFIX
import com.app.keyboard.keyboard.KeyboardKeyStyle
import com.app.keyboard.keyboard.KeyboardThemeCatalog
import com.app.keyboard.keyboard.KeyboardThemeDefinition
import com.app.keyboard.prefs.AppPreferences
import com.app.keyboard.i18n.t

private val PRESET_COLORS = listOf(
    Color(0xFF1E1E20),
    Color(0xFF2D2D30),
    Color(0xFF3A3A3D),
    Color(0xFFE8E8E8),
    Color(0xFFF5F5F5),
    Color(0xFF0A3D91),
    Color(0xFF1976D2),
    Color(0xFFD32F2F),
    Color(0xFFC2185B),
    Color(0xFF7B1FA2),
    Color(0xFF388E3C),
    Color(0xFFF57C00),
)

@Composable
fun KeyboardThemesScreen(prefs: AppPreferences) {
    val builtInThemes = KeyboardThemeCatalog.builtIns
    val customIds = remember {
        prefs.getString("custom_keyboard_theme_ids", null)
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?: emptyList()
    }
    var customThemes by remember {
        mutableStateOf(customIds.mapNotNull { loadCustomTheme(prefs, it) })
    }
    val allThemes = customThemes + builtInThemes
    val allIds = allThemes.map { it.id }

    val savedCycle = remember {
        prefs.getString("cycle_keyboard_themes", null)
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: builtInThemes.map { it.id }.toSet()
    }
    var cycleSelection by remember { mutableStateOf(savedCycle) }
    val storedTheme = remember {
        KeyboardThemeCatalog.builtIn(prefs.getString("keyboard_theme", null))
            ?: customThemes.firstOrNull { it.id == prefs.getString("keyboard_theme", null) }
            ?: KeyboardThemeCatalog.defaultTheme
    }
    var selectedTheme by remember { mutableStateOf(storedTheme) }
    var editingTheme by remember { mutableStateOf<KeyboardThemeDefinition?>(null) }
    var pendingDelete by remember { mutableStateOf<KeyboardThemeDefinition?>(null) }

    if (editingTheme != null) {
        ThemeEditor(
            initialTheme = editingTheme!!,
            onCancel = { editingTheme = null },
            onSave = { updated ->
                saveCustomTheme(prefs, updated)
                val currentIds = customThemes.map { it.id }.toMutableList()
                if (updated.id !in currentIds) currentIds.add(updated.id)
                prefs.putString("custom_keyboard_theme_ids", currentIds.joinToString(","))
                customThemes = currentIds.mapNotNull { loadCustomTheme(prefs, it) }
                prefs.putString("keyboard_theme", updated.id)
                selectedTheme = updated
                val nextCycle = cycleSelection + updated.id
                cycleSelection = nextCycle
                prefs.putString("cycle_keyboard_themes", nextCycle.joinToString(","))
                editingTheme = null
            },
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                t("选择键盘外观。布局与键位排列相互独立。", "Choose a keyboard look. Layout and letter arrangement stay independent."),
                style = MaterialTheme.typography.bodyLarge,
                color = LocalHomeColors.current.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }

        item {
            FilledTonalButton(
                onClick = {
                    val newId = "$CUSTOM_KEYBOARD_THEME_PREFIX${customThemes.size + 1}"
                    editingTheme = selectedTheme.copy(
                        id = newId,
                        name = "${selectedTheme.name} copy",
                        editable = true,
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            ) {
                Icon(HomeIcons.Add, contentDescription = null)
                Spacer(Modifier.width(16.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.Start,
                ) {
                    Text(
                        t("以 ${selectedTheme.name} 为基础创建", "Create from ${selectedTheme.name}"),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        t("生成可编辑副本，原主题保持不变", "Makes an editable copy; the original theme stays unchanged"),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        if (customThemes.isNotEmpty()) {
            item {
                Text(
                    t("我的主题", "Your themes"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = LocalHomeColors.current.onSurface,
                )
            }
            customThemes.forEach { theme ->
                item {
                    ThemeRow(
                        theme = theme,
                        selected = selectedTheme.id == theme.id,
                        includedInCycle = theme.id in cycleSelection,
                        canRemoveFromCycle = cycleSelection.size > 1,
                        onSelect = {
                            selectedTheme = theme
                            prefs.putString("keyboard_theme", theme.id)
                            val nextCycle = cycleSelection + theme.id
                            cycleSelection = nextCycle
                            prefs.putString("cycle_keyboard_themes", nextCycle.joinToString(","))
                        },
                        onEdit = { editingTheme = theme },
                        onDelete = { pendingDelete = theme },
                        onCycleToggle = {
                            val nextCycle = if (theme.id in cycleSelection) {
                                cycleSelection - theme.id
                            } else {
                                cycleSelection + theme.id
                            }
                            cycleSelection = nextCycle
                            prefs.putString("cycle_keyboard_themes", nextCycle.joinToString(","))
                            if (selectedTheme.id == theme.id && theme.id !in nextCycle) {
                                val nextSelected = allThemes.first { it.id in nextCycle }
                                selectedTheme = nextSelected
                                prefs.putString("keyboard_theme", nextSelected.id)
                            }
                        },
                    )
                }
            }
        }

        item {
            Text(
                t("内置主题", "Built-in themes"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = LocalHomeColors.current.onSurface,
            )
        }
        builtInThemes.forEach { theme ->
            item {
                ThemeRow(
                    theme = theme,
                    selected = selectedTheme.id == theme.id,
                    includedInCycle = theme.id in cycleSelection,
                    canRemoveFromCycle = cycleSelection.size > 1,
                    onSelect = {
                        selectedTheme = theme
                        prefs.putString("keyboard_theme", theme.id)
                        val nextCycle = cycleSelection + theme.id
                        cycleSelection = nextCycle
                        prefs.putString("cycle_keyboard_themes", nextCycle.joinToString(","))
                    },
                    onEdit = null,
                    onDelete = null,
                    onCycleToggle = {
                        val nextCycle = if (theme.id in cycleSelection) {
                            cycleSelection - theme.id
                        } else {
                            cycleSelection + theme.id
                        }
                        cycleSelection = nextCycle
                        prefs.putString("cycle_keyboard_themes", nextCycle.joinToString(","))
                        if (selectedTheme.id == theme.id && theme.id !in nextCycle) {
                            val nextSelected = allThemes.first { it.id in nextCycle }
                            selectedTheme = nextSelected
                            prefs.putString("keyboard_theme", nextSelected.id)
                        }
                    },
                )
            }
        }
    }

    pendingDelete?.let { theme ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(t("删除 ${theme.name}？", "Delete ${theme.name}?")) },
            text = { Text(t("将删除这个自定义键盘主题，内置主题不受影响。", "This removes the custom keyboard theme. Built-in themes are not affected.")) },
            confirmButton = {
                TextButton(onClick = {
                    val currentIds = customThemes.map { it.id }.toMutableList()
                    currentIds.remove(theme.id)
                    prefs.putString("custom_keyboard_theme_ids", currentIds.joinToString(","))
                    prefs.putString("theme_${theme.id}_name", null)
                    customThemes = currentIds.mapNotNull { loadCustomTheme(prefs, it) }
                    if (selectedTheme.id == theme.id) {
                        val nextSelected = KeyboardThemeCatalog.defaultTheme
                        selectedTheme = nextSelected
                        prefs.putString("keyboard_theme", nextSelected.id)
                    }
                    val nextCycle = cycleSelection - theme.id
                    cycleSelection = nextCycle
                    prefs.putString("cycle_keyboard_themes", nextCycle.joinToString(","))
                    pendingDelete = null
                }) { Text(t("删除", "Delete")) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(t("取消", "Cancel")) }
            },
        )
    }
}

@Composable
private fun ThemeRow(
    theme: KeyboardThemeDefinition,
    selected: Boolean,
    includedInCycle: Boolean,
    canRemoveFromCycle: Boolean,
    onSelect: () -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    onCycleToggle: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(28.dp),
        color = if (selected)
            LocalHomeColors.current.primaryContainer
        else
            LocalHomeColors.current.surfaceVariant.copy(alpha = 0.55f),
        contentColor = if (selected)
            LocalHomeColors.current.onPrimaryContainer
        else
            LocalHomeColors.current.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ThemeSwatches(theme)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    theme.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
            Checkbox(
                checked = includedInCycle,
                enabled = canRemoveFromCycle,
                onCheckedChange = { onCycleToggle() },
            )
            if (onEdit != null || onDelete != null) {
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(HomeIcons.MoreVert, t("更多操作", "More options"))
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        if (onEdit != null) {
                            DropdownMenuItem(
                                text = { Text("Edit") },
                                onClick = {
                                    menuExpanded = false
                                    onEdit()
                                },
                            )
                        }
                        if (onDelete != null) {
                            DropdownMenuItem(
                                text = { Text(t("删除", "Delete")) },
                                onClick = {
                                    menuExpanded = false
                                    onDelete()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeSwatches(theme: KeyboardThemeDefinition) {
    val colors = KeyboardThemeCatalog.previewColors(theme)
    Row(horizontalArrangement = Arrangement.spacedBy((-7).dp)) {
        colors.forEach { color ->
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
private fun ThemeEditor(
    initialTheme: KeyboardThemeDefinition,
    onCancel: () -> Unit,
    onSave: (KeyboardThemeDefinition) -> Unit,
) {
    var name by remember { mutableStateOf(initialTheme.name) }
    var plateColor by remember { mutableStateOf(Color(initialTheme.plateArgb)) }
    var alphaBg by remember { mutableStateOf(Color(initialTheme.alphaStyle.backgroundArgb)) }
    var alphaLegend by remember { mutableStateOf(Color(initialTheme.alphaStyle.legendArgb)) }
    var modBg by remember { mutableStateOf(Color(initialTheme.modifierStyle.backgroundArgb)) }
    var modLegend by remember { mutableStateOf(Color(initialTheme.modifierStyle.legendArgb)) }
    var accentBg by remember { mutableStateOf(Color(initialTheme.accentStyle.backgroundArgb)) }
    var accentLegend by remember { mutableStateOf(Color(initialTheme.accentStyle.legendArgb)) }
    var colorPickerTarget by remember { mutableStateOf<((Color) -> Unit)?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            t("主题详情", "Theme details"),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(40) },
            label = { Text("Theme name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            "Colors",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )

        ColorEditRow("Plate / background", plateColor) { colorPickerTarget = { plateColor = it } }
        ColorEditRow(t("字母键背景", "Alpha key background"), alphaBg) { colorPickerTarget = { alphaBg = it } }
        ColorEditRow(t("字母键字符", "Alpha key legend"), alphaLegend) { colorPickerTarget = { alphaLegend = it } }
        ColorEditRow(t("修饰键背景", "Modifier key background"), modBg) { colorPickerTarget = { modBg = it } }
        ColorEditRow(t("修饰键字符", "Modifier key legend"), modLegend) { colorPickerTarget = { modLegend = it } }
        ColorEditRow(t("强调键背景", "Accent key background"), accentBg) { colorPickerTarget = { accentBg = it } }
        ColorEditRow(t("强调键字符", "Accent key legend"), accentLegend) { colorPickerTarget = { accentLegend = it } }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                Text(t("取消", "Cancel"))
            }
            TextButton(
                onClick = {
                    val updated = initialTheme.copy(
                        name = name,
                        plateArgb = plateColor.toArgb(),
                        alphaStyle = KeyboardKeyStyle(alphaBg.toArgb(), alphaLegend.toArgb()),
                        modifierStyle = KeyboardKeyStyle(modBg.toArgb(), modLegend.toArgb()),
                        accentStyle = KeyboardKeyStyle(accentBg.toArgb(), accentLegend.toArgb()),
                        editable = true,
                    )
                    onSave(updated)
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("Save")
            }
        }
    }

    if (colorPickerTarget != null) {
        ColorPickerDialog(
            onDismiss = { colorPickerTarget = null },
            onSelect = {
                colorPickerTarget?.invoke(it)
                colorPickerTarget = null
            },
        )
    }
}

@Composable
private fun ColorEditRow(label: String, color: Color, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = LocalHomeColors.current.surfaceVariant.copy(alpha = 0.55f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Spacer(Modifier.width(16.dp))
            Text(label, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun ColorPickerDialog(
    onDismiss: () -> Unit,
    onSelect: (Color) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose color") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PRESET_COLORS.forEach { color ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(color) }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(color),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text("#${color.toArgb().toUInt().toString(16).takeLast(6)}")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(t("取消", "Cancel")) }
        },
    )
}

private fun loadCustomTheme(prefs: AppPreferences, id: String): KeyboardThemeDefinition? {
    val name = prefs.getString("theme_${id}_name", null) ?: return null
    val plate = prefs.getInt("theme_${id}_plate", 0xFF2D2D30.toInt())
    val alphaBg = prefs.getInt("theme_${id}_alpha_bg", 0xFF3A3A3D.toInt())
    val alphaLegend = prefs.getInt("theme_${id}_alpha_legend", 0xFFE8E8E8.toInt())
    val modBg = prefs.getInt("theme_${id}_mod_bg", 0xFF2D2D30.toInt())
    val modLegend = prefs.getInt("theme_${id}_mod_legend", 0xFFE8E8E8.toInt())
    val accentBg = prefs.getInt("theme_${id}_accent_bg", 0xFF0A3D91.toInt())
    val accentLegend = prefs.getInt("theme_${id}_accent_legend", 0xFFFFFFFF.toInt())
    return KeyboardThemeDefinition(
        id = id,
        name = name,
        plateArgb = plate,
        alphaStyle = KeyboardKeyStyle(alphaBg, alphaLegend),
        modifierStyle = KeyboardKeyStyle(modBg, modLegend),
        accentStyle = KeyboardKeyStyle(accentBg, accentLegend),
        editable = true,
    )
}

private fun saveCustomTheme(prefs: AppPreferences, theme: KeyboardThemeDefinition) {
    prefs.putString("theme_${theme.id}_name", theme.name)
    prefs.putInt("theme_${theme.id}_plate", theme.plateArgb)
    prefs.putInt("theme_${theme.id}_alpha_bg", theme.alphaStyle.backgroundArgb)
    prefs.putInt("theme_${theme.id}_alpha_legend", theme.alphaStyle.legendArgb)
    prefs.putInt("theme_${theme.id}_mod_bg", theme.modifierStyle.backgroundArgb)
    prefs.putInt("theme_${theme.id}_mod_legend", theme.modifierStyle.legendArgb)
    prefs.putInt("theme_${theme.id}_accent_bg", theme.accentStyle.backgroundArgb)
    prefs.putInt("theme_${theme.id}_accent_legend", theme.accentStyle.legendArgb)
}
