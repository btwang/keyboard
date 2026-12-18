// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-18.
package com.app.keyboard.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.keyboard.i18n.t
import com.app.keyboard.update.RemoteVersion
import com.app.keyboard.update.UpdateManager
import com.app.keyboard.update.UpdatePlatform
import com.app.keyboard.update.UpdateState
import kotlinx.coroutines.launch

/**
 * 历史版本列表：从服务端 history 目录拉取全部 apk，可任选一版下载并安装（支持降级）。
 */
@Composable
fun VersionHistoryDialog(onDismiss: () -> Unit) {
    val colors = LocalHomeColors.current
    var versions by remember { mutableStateOf<List<RemoteVersion>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    var chosen by remember { mutableStateOf<RemoteVersion?>(null) }
    var savingPercent by remember { mutableStateOf<Int?>(null) }
    var savedPath by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val state by UpdateManager.state.collectAsState()
    val downloading = state as? UpdateState.Downloading
    val failed = state as? UpdateState.Failed
    val current = UpdatePlatform.currentVersionName()
    val openUrl = rememberOpenUrl()
    val shape = RoundedCornerShape(28.dp)

    LaunchedEffect(reload) {
        versions = null
        error = null
        try {
            versions = UpdatePlatform.fetchHistory()
        } catch (e: Exception) {
            error = e.message ?: t("获取版本列表失败", "Failed to load versions")
        }
    }

    Dialog(
        onDismissRequest = { if (downloading == null) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 360.dp)
                .shadow(20.dp, shape)
                .clip(shape)
                .background(colors.surfaceVariant)
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        HomeIcons.History,
                        null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        t("历史版本", "Version history"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                    )
                    Text(
                        t("当前 v$current", "Installed v$current"),
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onDismiss, enabled = downloading == null) {
                    Text(t("关闭", "Close"), fontSize = 13.sp, color = colors.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(12.dp))

            when {
                error != null -> Column(Modifier.fillMaxWidth()) {
                    Text(error!!, fontSize = 12.sp, color = colors.error)
                    TextButton(onClick = { reload += 1 }) {
                        Text(t("重试", "Retry"), fontSize = 13.sp, color = colors.primary)
                    }
                }

                versions == null -> Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = colors.primary,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(t("读取版本列表…", "Loading versions…"), fontSize = 13.sp, color = colors.onSurfaceVariant)
                }

                versions!!.isEmpty() -> Text(
                    t("服务端没有可用的历史版本", "No historical builds on the server"),
                    fontSize = 13.sp,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp),
                )

                else -> LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(versions!!, key = { it.versionName }) { v ->
                        VersionRow(
                            version = v,
                            isCurrent = compareVersionsSafe(v.versionName, current) == 0,
                            enabled = downloading == null,
                            onClick = {
                                chosen = v
                                UpdateManager.installVersion(v)
                            },
                        )
                    }
                }
            }

            if (chosen != null) {
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surface)
                        .padding(12.dp),
                ) {
                    Column {
                        Text(
                            t(
                                "正在安装 v${chosen!!.versionName}",
                                "Installing v${chosen!!.versionName}",
                            ),
                            fontSize = 12.sp,
                            color = colors.onSurface,
                        )
                        if (downloading != null) {
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { downloading.percent / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = colors.primary,
                                trackColor = colors.surfaceVariant,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                t("下载中 ${downloading.percent}%", "Downloading ${downloading.percent}%"),
                                fontSize = 11.sp,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        if (failed != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(failed!!.message, fontSize = 11.sp, color = colors.error)
                            Row {
                                TextButton(
                                    enabled = savingPercent == null,
                                    onClick = {
                                        val target = chosen ?: return@TextButton
                                        savingPercent = 0
                                        scope.launch {
                                            runCatching {
                                                UpdatePlatform.saveToDownloads(target) { savingPercent = it }
                                            }.onSuccess { savedPath = it }
                                                .onFailure { savedPath = t("保存失败：${it.message}", "Save failed: ${it.message}") }
                                            savingPercent = null
                                        }
                                    },
                                ) {
                                    Text(
                                        text = if (savingPercent != null) {
                                            t("保存中 ${savingPercent}%", "Saving ${savingPercent}%")
                                        } else {
                                            t("存到下载", "Save to Downloads")
                                        },
                                        fontSize = 12.sp,
                                        color = colors.primary,
                                    )
                                }
                                TextButton(onClick = { chosen?.let { openUrl(it.url) } }) {
                                    Text(t("用浏览器打开", "Open in browser"), fontSize = 12.sp, color = colors.primary)
                                }
                                TextButton(onClick = {
                                    savedPath = null
                                    chosen?.let { UpdateManager.installVersion(it) }
                                }) {
                                    Text(t("重试", "Retry"), fontSize = 12.sp, color = colors.primary)
                                }
                            }
                            if (savedPath == null) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    t(
                                        "先点「存到下载」，再卸载当前版本，从文件管理器点开该 apk 安装",
                                        "Tap \"Save to Downloads\", uninstall this version, then open that apk from Files",
                                    ),
                                    fontSize = 11.sp,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            savedPath?.let { path ->
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    t("已保存到「$path」", "Saved to \"$path\""),
                                    fontSize = 11.sp,
                                    color = colors.onSurfaceVariant,
                                )
                                Text(
                                    t(
                                        "卸载后从文件管理器点开该 apk 即可安装",
                                        "After uninstalling, open that apk from Files to install",
                                    ),
                                    fontSize = 11.sp,
                                    color = colors.onSurfaceVariant,
                                )
                                TextButton(onClick = { UpdatePlatform.requestUninstall() }) {
                                    Text(t("卸载当前版本", "Uninstall current"), fontSize = 12.sp, color = colors.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VersionRow(
    version: RemoteVersion,
    isCurrent: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalHomeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled && !isCurrent, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "v${version.versionName}",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = if (isCurrent) colors.onSurfaceVariant else colors.onSurface,
            )
            Text(
                t("${version.sizeBytes / 1024 / 1024} MB", "${version.sizeBytes / 1024 / 1024} MB"),
                fontSize = 11.sp,
                color = colors.onSurfaceVariant.copy(alpha = 0.75f),
            )
        }
        if (isCurrent) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.primaryContainer)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    t("当前", "Current"),
                    fontSize = 11.sp,
                    color = colors.onPrimaryContainer,
                )
            }
        } else {
            Text(
                t("安装", "Install"),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = colors.primary,
            )
        }
    }
}

private fun compareVersionsSafe(a: String, b: String): Int {
    fun parts(v: String) = v.trim().removePrefix("v").split('.', '-', '+')
        .map { seg -> seg.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
    val x = parts(a)
    val y = parts(b)
    for (i in 0 until maxOf(x.size, y.size)) {
        val p = x.getOrElse(i) { 0 }
        val q = y.getOrElse(i) { 0 }
        if (p != q) return p - q
    }
    return 0
}
