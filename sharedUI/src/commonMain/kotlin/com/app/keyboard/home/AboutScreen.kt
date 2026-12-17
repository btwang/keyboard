// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.app.keyboard.prefs.AppPreferences
import com.app.keyboard.i18n.t

private const val GITHUB_URL = "https://github.com/btwang/keyboard"
private const val UPSTREAM_URL = "https://github.com/arnav-kr/Bluke"

@Composable
fun AboutScreen(
    prefs: AppPreferences,
    onNavigate: (SettingsDestination) -> Unit,
) {
    val openUrl = rememberOpenUrl()
    var tapCount by remember { mutableIntStateOf(0) }
    val version = appVersionName()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(16.dp))

        // Logo：无涟漪，点 5 次开启开发者模式
        Box(
            modifier = Modifier
                .size(100.dp)
                .clip(CircleShape)
                .background(LocalHomeColors.current.primary)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    tapCount += 1
                    if (tapCount == 5) {
                        prefs.putBoolean("is_developer_mode", true)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = HomeIcons.Keyboard,
                contentDescription = null,
                tint = LocalHomeColors.current.onPrimary,
                modifier = Modifier.size(52.dp),
            )
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = t("键盘", "Keyboard"),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = LocalHomeColors.current.onSurface,
        )
        Text(
            text = t("版本 $version", "Version $version"),
            style = MaterialTheme.typography.bodyLarge,
            color = LocalHomeColors.current.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SocialChip(
                icon = HomeIcons.Code,
                label = t("GitHub", "GitHub"),
                containerColor = LocalHomeColors.current.primaryContainer,
                contentColor = LocalHomeColors.current.onPrimaryContainer,
                onClick = { openUrl(GITHUB_URL) },
            )
            SocialChip(
                icon = HomeIcons.BugReport,
                label = t("问题反馈", "Issues"),
                containerColor = LocalHomeColors.current.primaryContainer,
                contentColor = LocalHomeColors.current.onPrimaryContainer,
                onClick = { openUrl("$GITHUB_URL/issues") },
            )
        }

        Spacer(Modifier.height(16.dp))

        SettingsGroup(title = t("开发者", "Developer")) {
            Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .padding(end = 16.dp)
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(LocalHomeColors.current.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            HomeIcons.Code,
                            null,
                            tint = LocalHomeColors.current.onPrimary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "xpwang",
                            style = MaterialTheme.typography.titleMedium,
                            color = LocalHomeColors.current.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "@btwang",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LocalHomeColors.current.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                androidx.compose.material3.HorizontalDivider(
                    color = LocalHomeColors.current.onSurfaceVariant.copy(alpha = 0.12f),
                )
                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SocialChip(
                        icon = HomeIcons.Code,
                        label = t("GitHub", "GitHub"),
                        containerColor = LocalHomeColors.current.secondaryContainer,
                        contentColor = LocalHomeColors.current.onSecondaryContainer,
                        onClick = { openUrl(GITHUB_URL) },
                    )
                    SocialChip(
                        icon = HomeIcons.BugReport,
                        label = t("问题反馈", "Issues"),
                        containerColor = LocalHomeColors.current.tertiaryContainer,
                        contentColor = LocalHomeColors.current.onTertiaryContainer,
                        onClick = { openUrl("$GITHUB_URL/issues") },
                    )
                }
            }
        }

        SettingsCardGroup(
            title = t("应用", "App"),
            items = listOf(
                SettingsItemData(
                    title = t("更新日志", "Changelogs"),
                    subtitle = t("应用的全部更新记录", "History of all the changes made to the app"),
                    icon = {
                        Icon(HomeIcons.History, null, tint = LocalHomeColors.current.primary)
                    },
                    onClick = { openUrl("$GITHUB_URL/releases") },
                ),
                SettingsItemData(
                    title = t("开源许可", "Licenses"),
                    subtitle = t("查看应用与第三方库使用的许可", "View the licenses that the app and libraries are using"),
                    icon = {
                        Icon(HomeIcons.Policy, null, tint = LocalHomeColors.current.primary)
                    },
                    onClick = { onNavigate(SettingsDestination.LICENSES) },
                ),
                SettingsItemData(
                    title = t("反馈问题", "Report issue"),
                    subtitle = t("报告使用过程中遇到的任何问题或缺陷", "Report any issue or bug you have encountered while using the app"),
                    icon = {
                        Icon(HomeIcons.BugReport, null, tint = LocalHomeColors.current.primary)
                    },
                    onClick = {
                        openUrl("$GITHUB_URL/issues/new")
                    },
                ),
                SettingsItemData(
                    title = t("功能建议", "Feature request"),
                    subtitle = t("对应用有任何想法或建议，欢迎告诉我们", "If you have any ideas or suggestions for the app, let us know"),
                    icon = {
                        Icon(HomeIcons.Lightbulb, null, tint = LocalHomeColors.current.primary)
                    },
                    onClick = {
                        openUrl("$GITHUB_URL/issues/new")
                    },
                ),
            ),
        )

        Spacer(Modifier.height(16.dp))

        SettingsGroup(title = t("引用项目", "Based on")) {
            Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .padding(end = 16.dp)
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(LocalHomeColors.current.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            HomeIcons.Code,
                            null,
                            tint = LocalHomeColors.current.onSecondaryContainer,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Bluke",
                            style = MaterialTheme.typography.titleMedium,
                            color = LocalHomeColors.current.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            t("作者 Arnav Kumar（@arnav-kr）· AGPL-3.0", "by Arnav Kumar (@arnav-kr) · AGPL-3.0"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = LocalHomeColors.current.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                androidx.compose.material3.HorizontalDivider(
                    color = LocalHomeColors.current.onSurfaceVariant.copy(alpha = 0.12f),
                )
                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SocialChip(
                        icon = HomeIcons.Code,
                        label = t("原项目", "Upstream"),
                        containerColor = LocalHomeColors.current.secondaryContainer,
                        contentColor = LocalHomeColors.current.onSecondaryContainer,
                        onClick = { openUrl(UPSTREAM_URL) },
                    )
                }
            }
        }

        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun SocialChip(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(CircleShape)
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.size(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = contentColor,
        )
    }
}
