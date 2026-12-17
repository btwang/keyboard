// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.app.keyboard.prefs.AppPreferences
import com.app.keyboard.sound.KeyClickProfile
import com.app.keyboard.i18n.t

data class CustomSoundPackInfo(
    val id: String,
    val name: String,
)

@Composable
fun SoundPacksScreen(prefs: AppPreferences) {
    val builtInProfiles = KeyClickProfile.entries.toList()
    val customIds = remember {
        prefs.getString("custom_sound_pack_ids", null)
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?: emptyList()
    }
    var customPacks by remember {
        mutableStateOf(customIds.map { id ->
            CustomSoundPackInfo(
                id = id,
                name = prefs.getString("soundpack_${id}_name", id) ?: id,
            )
        })
    }

    val allChoices = customPacks.map { it.id } + builtInProfiles.map { it.name }

    val savedCycle = remember {
        prefs.getString("cycle_key_sound_packs", null)
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: builtInProfiles.map { it.name }.toSet()
    }
    var cycleSelection by remember { mutableStateOf(savedCycle) }

    val storedProfile = remember {
        prefs.getString("key_click_profile", null)
            ?.let { name -> builtInProfiles.firstOrNull { it.name == name } }
            ?: KeyClickProfile.CHERRY_MX_BROWN
    }
    var selectedId by remember {
        mutableStateOf(
            prefs.getString("key_click_profile", null)
                ?: storedProfile.name
        )
    }
    var pendingDelete by remember { mutableStateOf<CustomSoundPackInfo?>(null) }
    var importing by remember { mutableStateOf(false) }
    val filePicker = rememberFilePicker()

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    t("为每次按键选择一个音效。导入的音效包与内置轴体音并列，可在键盘工具栏的轮换里切换。", "Choose one sound profile for every key press. Imported packs live beside the built-in switch sounds and can be reached by the keyboard toolbar cycle."),
                    style = MaterialTheme.typography.bodyLarge,
                    color = LocalHomeColors.current.onSurfaceVariant,
                )
            }

            if (customPacks.isNotEmpty()) {
                item {
                    Text(
                        t("我的音效包", "Your packs"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = LocalHomeColors.current.onSurface,
                    )
                }
                customPacks.forEach { pack ->
                    item {
                        SoundPackRow(
                            title = pack.name,
                            subtitle = t("已导入音效包", "Imported pack"),
                            selected = selectedId == pack.id,
                            includedInCycle = pack.id in cycleSelection,
                            canRemoveFromCycle = cycleSelection.size > 1,
                            onSelect = {
                                selectedId = pack.id
                                prefs.putString("key_click_profile", pack.id)
                                val nextCycle = cycleSelection + pack.id
                                cycleSelection = nextCycle
                                prefs.putString("cycle_key_sound_packs", nextCycle.joinToString(","))
                            },
                            onDelete = { pendingDelete = pack },
                            onCycleToggle = {
                                val nextCycle = if (pack.id in cycleSelection) {
                                    cycleSelection - pack.id
                                } else {
                                    cycleSelection + pack.id
                                }
                                cycleSelection = nextCycle
                                prefs.putString("cycle_key_sound_packs", nextCycle.joinToString(","))
                                if (selectedId == pack.id && pack.id !in nextCycle) {
                                    val nextSelected = allChoices.first { it in nextCycle }
                                    selectedId = nextSelected
                                    prefs.putString("key_click_profile", nextSelected)
                                }
                            },
                        )
                    }
                }
            }

            item {
                Text(
                    t("内置音效", "Built-in sounds"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = LocalHomeColors.current.onSurface,
                )
            }
            builtInProfiles.forEach { profile ->
                item {
                    SoundPackRow(
                        title = profile.label,
                        subtitle = t("加入工具栏轮换", "Include in toolbar cycle"),
                        selected = selectedId == profile.name,
                        includedInCycle = profile.name in cycleSelection,
                        canRemoveFromCycle = cycleSelection.size > 1,
                        onSelect = {
                            selectedId = profile.name
                            prefs.putString("key_click_profile", profile.name)
                            val nextCycle = cycleSelection + profile.name
                            cycleSelection = nextCycle
                            prefs.putString("cycle_key_sound_packs", nextCycle.joinToString(","))
                        },
                        onDelete = null,
                        onCycleToggle = {
                            val nextCycle = if (profile.name in cycleSelection) {
                                cycleSelection - profile.name
                            } else {
                                cycleSelection + profile.name
                            }
                            cycleSelection = nextCycle
                            prefs.putString("cycle_key_sound_packs", nextCycle.joinToString(","))
                            if (selectedId == profile.name && profile.name !in nextCycle) {
                                val nextSelected = allChoices.first { it in nextCycle }
                                selectedId = nextSelected
                                prefs.putString("key_click_profile", nextSelected)
                            }
                        },
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = {
                if (!importing) {
                    importing = true
                    filePicker.launch(
                        listOf("application/zip", "application/octet-stream"),
                    ) { filePath ->
                        importing = false
                        if (filePath != null) {
                            // TODO: 实际的 zip 解析和导入逻辑
                            // 目前先创建一个占位条目
                            val newId = "custom_${customPacks.size + 1}"
                            val newPack = CustomSoundPackInfo(newId, t("已导入音效包", "Imported pack"))
                            val currentIds = customPacks.map { it.id }.toMutableList()
                            currentIds.add(newId)
                            prefs.putString("custom_sound_pack_ids", currentIds.joinToString(","))
                            prefs.putString("soundpack_${newId}_name", t("已导入音效包", "Imported pack"))
                            customPacks = currentIds.map { id ->
                                CustomSoundPackInfo(
                                    id = id,
                                    name = prefs.getString("soundpack_${id}_name", id) ?: id,
                                )
                            }
                            selectedId = newId
                            prefs.putString("key_click_profile", newId)
                            val nextCycle = cycleSelection + newId
                            cycleSelection = nextCycle
                            prefs.putString("cycle_key_sound_packs", nextCycle.joinToString(","))
                        }
                    }
                }
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp),
            icon = {
                Icon(HomeIcons.Add, contentDescription = null)
            },
            text = { Text(if (importing) t("导入中…", "Importing…") else t("导入音效包", "Import pack")) },
        )
    }

    pendingDelete?.let { pack ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(t("删除 ${pack.name}？", "Delete ${pack.name}?")) },
            text = { Text(t("将从本应用中移除这个导入的音效包，内置音效不受影响。", "This removes the imported pack from this app. Built-in sounds are not affected.")) },
            confirmButton = {
                TextButton(onClick = {
                    val currentIds = customPacks.map { it.id }.toMutableList()
                    currentIds.remove(pack.id)
                    prefs.putString("custom_sound_pack_ids", currentIds.joinToString(","))
                    prefs.putString("soundpack_${pack.id}_name", null)
                    customPacks = currentIds.map { id ->
                        CustomSoundPackInfo(
                            id = id,
                            name = prefs.getString("soundpack_${id}_name", id) ?: id,
                        )
                    }
                    if (selectedId == pack.id) {
                        val nextSelected = KeyClickProfile.CHERRY_MX_BROWN.name
                        selectedId = nextSelected
                        prefs.putString("key_click_profile", nextSelected)
                    }
                    val nextCycle = cycleSelection - pack.id
                    cycleSelection = nextCycle
                    prefs.putString("cycle_key_sound_packs", nextCycle.joinToString(","))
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
private fun SoundPackRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    includedInCycle: Boolean,
    canRemoveFromCycle: Boolean,
    onSelect: () -> Unit,
    onDelete: (() -> Unit)?,
    onCycleToggle: () -> Unit,
) {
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                HomeIcons.GraphicEq,
                null,
                tint = LocalHomeColors.current.primary,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Checkbox(
                checked = includedInCycle,
                enabled = canRemoveFromCycle,
                onCheckedChange = { onCycleToggle() },
            )
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(HomeIcons.Close, t("删除", "Delete"))
                }
            }
        }
    }
}
