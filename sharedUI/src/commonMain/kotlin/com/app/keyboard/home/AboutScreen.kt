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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import com.app.keyboard.update.UpdateManager
import com.app.keyboard.update.UpdatePlatform
import com.app.keyboard.update.UpdateState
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
    var showHistory by remember { mutableStateOf(false) }

    val version = appVersionName()
    val updateState by UpdateManager.state.collectAsState()

    // 已是最新时，直接给出历史版本列表，方便挑一版装
    LaunchedEffect(updateState) {
        if (updateState is UpdateState.UpToDate) showHistory = true
    }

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

        val updateSubtitle = when (val s = updateState) {
            UpdateState.Idle -> t("当前版本 $version", "Current version $version")
            UpdateState.Checking -> t("正在检查…", "Checking…")
            UpdateState.UpToDate -> t("已是最新版本", "You are on the latest version")
            is UpdateState.Available -> t("发现新版本 ${s.info.versionName}", "Version ${s.info.versionName} available")
            is UpdateState.Downloading -> t("正在下载 ${s.percent}%", "Downloading ${s.percent}%")
            is UpdateState.Ready -> t("安装包已就绪", "Installer ready")
            is UpdateState.Failed -> t("检查失败：${s.message}", "Failed: ${s.message}")
        }

        SettingsCardGroup(
            title = t("应用", "App"),
            items = listOfNotNull(
                SettingsItemData(
                    title = t("检查更新", "Check for updates"),
                    subtitle = if (UpdatePlatform.supported) {
                        updateSubtitle
                    } else {
                        t("iOS 版本随 App Store 更新，不含历史版本", "iOS versions ship through the App Store")
                    },
                    icon = {
                        Icon(HomeIcons.Refresh, null, tint = LocalHomeColors.current.primary)
                    },
                    onClick = {
                        if (UpdatePlatform.supported) {
                            UpdateManager.check()
                        } else {
                            openUrl("$GITHUB_URL/releases")
                        }
                    },
                ),
                // 历史版本/回退只有 Android 支持（iOS 无侧载安装能力，只能走 App Store）
                if (UpdatePlatform.supported) {
                    SettingsItemData(
                        title = t("历史版本", "Version history"),
                        subtitle = t(
                            "选择任意历史版本下载安装（支持回退）",
                            "Install any previous build (rollback supported)"
                        ),
                        icon = {
                            Icon(HomeIcons.History, null, tint = LocalHomeColors.current.primary)
                        },
                        onClick = { showHistory = true },
                    )
                } else {
                    null
                },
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

        SettingsCardGroup(
            title = t("引用项目", "Based on"),
            items = listOf(
                SettingsItemData(
                    title = "Bluke",
                    subtitle = t(
                        "作者 Arnav Kumar（@arnav-kr）· AGPL-3.0",
                        "by Arnav Kumar (@arnav-kr) · AGPL-3.0",
                    ),
                    icon = {
                        Icon(HomeIcons.Code, null, tint = LocalHomeColors.current.primary)
                    },
                    onClick = { openUrl(UPSTREAM_URL) },
                ),
            ),
        )

        Spacer(Modifier.height(32.dp))
    }

    if (showHistory && UpdatePlatform.supported) {
        VersionHistoryDialog(onDismiss = {
            showHistory = false
            UpdateManager.reset()
        })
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
