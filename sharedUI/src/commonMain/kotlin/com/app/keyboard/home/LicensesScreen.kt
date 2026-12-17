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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import com.app.keyboard.i18n.t
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class LibraryData(
    val name: String,
    val author: String,
    val version: String,
    val license: String,
    val artifactId: String,
    val githubUrl: String,
)

private val AllLibraries = listOf(
    LibraryData(
        "KBSim",
        "tplai",
        "1.0.0-master",
        "AGPL-3.0",
        "project:kbsim",
        "https://github.com/tplai/kbsim",
    ),
    LibraryData(
        "AboutLibraries Core Android",
        "Mike Penz",
        "14.2.0",
        "Apache-2.0",
        "com.mikepenz:aboutlibraries-core-android:14.2.0",
        "https://github.com/mikepenz/AboutLibraries",
    ),
    LibraryData(
        "Activity Compose",
        "Android Open Source Project",
        "1.7.0",
        "Apache-2.0",
        "androidx.activity:activity-compose:1.7.0",
        "https://developer.android.com/jetpack/androidx/releases/activity",
    ),
    LibraryData(
        "Compose Material 3",
        "Android Open Source Project",
        "1.1.2",
        "Apache-2.0",
        "androidx.compose.material3:material3:1.1.2",
        "https://developer.android.com/jetpack/androidx/releases/compose-material3",
    ),
    LibraryData(
        "Kotlinx Serialization JSON",
        "JetBrains",
        "1.6.0",
        "Apache-2.0",
        "org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.0",
        "https://github.com/Kotlin/kotlinx.serialization",
    ),
)

@Composable
fun LicensesScreen() {
    val openUrl = rememberOpenUrl()
    var searchQuery by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(setOf<String>()) }
    var showAgpl by remember { mutableStateOf(false) }

    val filtered = if (searchQuery.isBlank()) AllLibraries else AllLibraries.filter {
        it.name.contains(searchQuery, true) ||
            it.author.contains(searchQuery, true) ||
            it.license.contains(searchQuery, true) ||
            it.artifactId.contains(searchQuery, true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // App 许可证卡片
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = LocalHomeColors.current.primaryContainer.copy(alpha = 0.5f),
            ),
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(LocalHomeColors.current.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            HomeIcons.Code,
                            contentDescription = null,
                            tint = LocalHomeColors.current.onPrimary,
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(
                            "Keyboard",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge,
                            color = LocalHomeColors.current.onPrimaryContainer,
                        )
                        Text(
                            "This application",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LocalHomeColors.current.onPrimaryContainer.copy(alpha = 0.7f),
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                Surface(
                    color = LocalHomeColors.current.primary,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        "AGPL-3.0",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        color = LocalHomeColors.current.onPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                    )
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    "This is free software: you can redistribute it and/or modify it under the terms of the GNU Affero General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalHomeColors.current.onPrimaryContainer,
                )

                Spacer(Modifier.height(24.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Text(
                        "View on GitHub",
                        color = LocalHomeColors.current.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable {
                            openUrl("https://github.com/arnav-kr/Bluke")
                        },
                    )
                    Text(
                        "Full license text",
                        color = LocalHomeColors.current.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { showAgpl = true },
                    )
                }
            }
        }

        // 第三方库标题
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                "Third-party libraries",
                style = MaterialTheme.typography.titleMedium,
                color = LocalHomeColors.current.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "${filtered.size} libraries detected",
                style = MaterialTheme.typography.bodyMedium,
                color = LocalHomeColors.current.onSurfaceVariant,
            )
        }

        // 搜索框
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            placeholder = { Text("Search libraries, authors, licenses...") },
            leadingIcon = { Icon(HomeIcons.Search, contentDescription = null) },
            shape = RoundedCornerShape(24.dp),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = Color.Transparent,
                focusedBorderColor = Color.Transparent,
                unfocusedContainerColor = LocalHomeColors.current.surfaceVariant.copy(alpha = 0.5f),
                focusedContainerColor = LocalHomeColors.current.surfaceVariant.copy(alpha = 0.5f),
            ),
        )

        Spacer(Modifier.height(4.dp))

        // 可展开库卡片
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            filtered.forEachIndexed { index, lib ->
                val isExpanded = expanded.contains(lib.name)
                val topRadius = if (index == 0) 28.dp else 4.dp
                val bottomRadius = if (index == filtered.size - 1) 28.dp else 4.dp
                Card(
                    onClick = {
                        expanded = if (isExpanded) expanded - lib.name else expanded + lib.name
                    },
                    shape = RoundedCornerShape(
                        topStart = topRadius,
                        topEnd = topRadius,
                        bottomStart = bottomRadius,
                        bottomEnd = bottomRadius,
                    ),
                    colors = CardDefaults.cardColors(
                        containerColor = LocalHomeColors.current.surfaceVariant.copy(alpha = 0.3f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(LocalHomeColors.current.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    lib.name.first().toString(),
                                    color = LocalHomeColors.current.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    lib.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LocalHomeColors.current.onSurface,
                                )
                                Text(
                                    "${lib.version} • ${lib.license}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LocalHomeColors.current.onSurfaceVariant,
                                )
                            }
                            Icon(
                                if (isExpanded) HomeIcons.KeyboardArrowUp
                                else HomeIcons.KeyboardArrowDown,
                                contentDescription = if (isExpanded) "Collapse" else "Expand",
                                tint = LocalHomeColors.current.onSurfaceVariant,
                            )
                        }

                        if (isExpanded) {
                            Spacer(Modifier.height(12.dp))
                            HorizontalDivider(
                                color = LocalHomeColors.current.onSurfaceVariant.copy(alpha = 0.12f),
                            )
                            Spacer(Modifier.height(12.dp))

                            Text(
                                "ARTIFACT ID",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = LocalHomeColors.current.primary,
                            )
                            Text(
                                lib.artifactId,
                                style = MaterialTheme.typography.bodyMedium,
                                color = LocalHomeColors.current.onSurface,
                            )
                            Spacer(Modifier.height(8.dp))

                            Text(
                                "DEVELOPER",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = LocalHomeColors.current.primary,
                            )
                            Text(
                                lib.author,
                                style = MaterialTheme.typography.bodyMedium,
                                color = LocalHomeColors.current.onSurface,
                            )
                            Spacer(Modifier.height(8.dp))

                            Text(
                                "LICENSE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = LocalHomeColors.current.primary,
                            )
                            Text(
                                lib.license,
                                style = MaterialTheme.typography.bodyMedium,
                                color = LocalHomeColors.current.onSurface,
                            )
                            Spacer(Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TextButton(onClick = { openUrl(lib.githubUrl) }) {
                                    Text("View on GitHub")
                                }
                                Spacer(Modifier.width(8.dp))
                                TextButton(onClick = {
                                    val licenseUrl = if (lib.name == "KBSim") {
                                        "https://raw.githubusercontent.com/tplai/kbsim/master/LICENSE.md"
                                    } else when (lib.license) {
                                        "AGPL-3.0" ->
                                            "https://raw.githubusercontent.com/arnav-kr/Bluke/main/LICENSE"
                                        else -> "https://www.apache.org/licenses/LICENSE-2.0.txt"
                                    }
                                    openUrl(licenseUrl)
                                }) { Text("Full license text") }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    // 离线许可证全文：接收者随时可读到 AGPL-3.0 完整条款
    if (showAgpl) {
        Dialog(onDismissRequest = { showAgpl = false }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = LocalHomeColors.current.surface,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "GNU Affero General Public License v3.0",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = LocalHomeColors.current.onSurface,
                    )
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Text(
                            AgplLicenseText,
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 10.sp,
                            color = LocalHomeColors.current.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = { showAgpl = false },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text(t("关闭", "Close"))
                    }
                }
            }
        }
    }
}
