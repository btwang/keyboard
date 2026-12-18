// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-18.
package com.app.keyboard.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
    val downloading = state as? UpdateState.Downloading
    val failed = state as? UpdateState.Failed
    AlertDialog(
        onDismissRequest = { if (downloading == null) onLater() },
        title = { Text(t("发现新版本 ${info.versionName}", "Version ${info.versionName} available")) },
        text = {
            Column {
                Text(
                    text = t(
                        "当前版本 ${UpdatePlatform.currentVersionName()}，安装包 ${info.sizeBytes / 1024 / 1024} MB",
                        "Installed ${UpdatePlatform.currentVersionName()}, package ${info.sizeBytes / 1024 / 1024} MB",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalHomeColors.current.onSurfaceVariant,
                )
                if (info.notes.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(text = info.notes.take(400), style = MaterialTheme.typography.bodySmall)
                }
                if (downloading != null) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { downloading.percent / 100f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(t("下载中 ${downloading.percent}%", "Downloading ${downloading.percent}%"))
                }
                if (failed != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = failed.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onInstall, enabled = downloading == null) {
                Text(if (failed != null) t("重试", "Retry") else t("下载并安装", "Download & install"))
            }
        },
        dismissButton = {
            Column {
                TextButton(onClick = onLater, enabled = downloading == null) {
                    Text(t("以后再说", "Not now"))
                }
                TextButton(onClick = onSkip, enabled = downloading == null) {
                    Text(t("跳过此版本", "Skip this version"))
                }
            }
        },
    )
}
