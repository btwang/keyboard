// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-18.
package com.app.keyboard.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.keyboard.i18n.t
import com.app.keyboard.prefs.AppPreferences
import com.app.keyboard.update.UpdateInfo
import com.app.keyboard.update.UpdateManager
import com.app.keyboard.update.UpdatePlatform
import com.app.keyboard.update.UpdateState

private const val KEY_SKIP_VERSION = "update_skip_version"

/**
 * 启动即检查一次更新；发现新版本直接弹窗，由用户选择：
 * 下载并安装 / 以后再说（本次忽略）/ 跳过此版本（该版本不再提示）。
 */
@Composable
fun UpdatePromptHost(prefs: AppPreferences) {
    if (!UpdatePlatform.supported) return
    val state by UpdateManager.state.collectAsState()
    var info by remember { mutableStateOf<UpdateInfo?>(null) }

    LaunchedEffect(Unit) {
        if (UpdateManager.state.value is UpdateState.Idle) UpdateManager.check()
    }

    LaunchedEffect(state) {
        when (val s = state) {
            is UpdateState.Available -> info = s.info
            UpdateState.Idle, UpdateState.UpToDate -> info = null
            else -> Unit
        }
    }

    val current = info ?: return
    if (prefs.getString(KEY_SKIP_VERSION) == current.versionName) return

    UpdateDialog(
        info = current,
        state = state,
        onInstall = { UpdateManager.downloadAndInstall() },
        onLater = { UpdateManager.reset() },
        onSkip = {
            prefs.putString(KEY_SKIP_VERSION, current.versionName)
            UpdateManager.reset()
        },
    )
}

@Composable
private fun UpdateDialog(
    info: UpdateInfo,
    state: UpdateState,
    onInstall: () -> Unit,
    onLater: () -> Unit,
    onSkip: () -> Unit,
) {
    val colors = LocalHomeColors.current
    val downloading = state as? UpdateState.Downloading
    val failed = state as? UpdateState.Failed
    val sizeMb = info.sizeBytes / 1024 / 1024
    val shape = RoundedCornerShape(28.dp)

    Dialog(
        onDismissRequest = { if (downloading == null) onLater() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 28.dp)
                .widthIn(max = 360.dp)
                .shadow(20.dp, shape)
                .clip(shape)
                .background(colors.surfaceVariant)
                .padding(24.dp),
        ) {
            // 标题区：图标 + 版本号
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = HomeIcons.SystemUpdate,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = t("发现新版本", "Update available"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.primary)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "v${info.versionName}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onPrimary,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = t(
                                "当前 v${UpdatePlatform.currentVersionName()}",
                                "Installed v${UpdatePlatform.currentVersionName()}",
                            ),
                            fontSize = 12.sp,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // 更新说明
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surface)
                    .padding(14.dp),
            ) {
                Column(
                    modifier = Modifier
                        .heightIn(max = 150.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = info.notes.ifBlank {
                            t("修复问题并提升稳定性。", "Bug fixes and stability improvements.")
                        },
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = t("安装包 $sizeMb MB · 覆盖安装，数据不丢失", "$sizeMb MB · updates in place"),
                fontSize = 11.sp,
                color = colors.onSurfaceVariant.copy(alpha = 0.7f),
            )

            if (downloading != null) {
                Spacer(Modifier.height(14.dp))
                LinearProgressIndicator(
                    progress = { downloading.percent / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = colors.primary,
                    trackColor = colors.surface,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = t("下载中 ${downloading.percent}%", "Downloading ${downloading.percent}%"),
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant,
                )
            }

            if (failed != null) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = HomeIcons.ErrorOutline,
                        contentDescription = null,
                        tint = colors.error,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = failed.message,
                        fontSize = 12.sp,
                        color = colors.error,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            Button(
                onClick = onInstall,
                enabled = downloading == null,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Icon(HomeIcons.ArrowDown, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (failed != null) {
                        t("重试", "Retry")
                    } else {
                        t("下载并安装", "Download & install")
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                TextButton(onClick = onLater, enabled = downloading == null) {
                    Text(
                        text = t("以后再说", "Not now"),
                        fontSize = 13.sp,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onSkip, enabled = downloading == null) {
                    Text(
                        text = t("跳过此版本", "Skip this version"),
                        fontSize = 13.sp,
                        color = colors.onSurfaceVariant.copy(alpha = 0.75f),
                    )
                }
            }
        }
    }
}
