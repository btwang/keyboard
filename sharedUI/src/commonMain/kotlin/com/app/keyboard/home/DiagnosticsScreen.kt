// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-18.
package com.app.keyboard.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.keyboard.diagnostics.Diag
import com.app.keyboard.diagnostics.DiagPlatform
import com.app.keyboard.diagnostics.format
import com.app.keyboard.i18n.t
import com.app.keyboard.prefs.AppPreferences
import kotlinx.coroutines.delay

/**
 * 诊断日志页：观察滑动/点击链路的时延，导出报告给开发者定位问题。
 *
 * 日志只存在本机内存（环形缓冲），点「导出并分享」才生成文件，不自动上传。
 */
@Composable
fun DiagnosticsScreen(prefs: AppPreferences) {
    var enabled by remember { mutableStateOf(prefs.getBoolean(KEY_DIAG_ENABLED, Diag.enabled)) }
    var tick by remember { mutableIntStateOf(0) }
    var savedPath by remember { mutableStateOf<String?>(null) }
    Diag.enabled = enabled

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            tick++
        }
    }

    // tick 只用来驱动重绘，真正的数据每次从 Diag 里取。
    val metrics = remember(tick) { Diag.metricSummaries() }
    val counters = remember(tick) { Diag.counterSnapshot() }
    val notes = remember(tick) { Diag.noteSnapshot() }
    val events = remember(tick) { Diag.recentEvents(80) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.height(8.dp))

        SettingsCardGroup(
            title = t("记录", "Recording"),
            items = listOf(
                SettingsItemData(
                    title = t("记录诊断日志", "Record diagnostics"),
                    subtitle = t(
                        "只在内存里保留最近事件与指标，导出时才写文件",
                        "Keeps recent events and metrics in memory; a file is written only on export",
                    ),
                    icon = { Icon(HomeIcons.BugReport, null, tint = LocalHomeColors.current.primary) },
                    action = {
                        Switch(enabled, {
                            enabled = it
                            Diag.enabled = it
                            prefs.putBoolean(KEY_DIAG_ENABLED, it)
                        })
                    },
                ),
            ),
        )

        SettingsCardGroup(
            title = t("操作", "Actions"),
            items = listOf(
                SettingsItemData(
                    title = t("导出并分享", "Export and share"),
                    subtitle = t(
                        "生成 txt 报告，可发到 GitHub issues 或邮件",
                        "Generate a txt report and send it via GitHub issues or email",
                    ),
                    icon = { Icon(HomeIcons.ListAlt, null, tint = LocalHomeColors.current.primary) },
                    onClick = {
                        val name = "keyboard-diag-${Diag.sessionId}.txt"
                        val path = DiagPlatform.saveReport(name, Diag.report())
                        savedPath = path
                        if (path != null) DiagPlatform.shareReport(path)
                    },
                ),
                SettingsItemData(
                    title = t("清空日志", "Clear log"),
                    subtitle = t("丢弃当前会话的指标与事件", "Drop metrics and events of this session"),
                    icon = { Icon(HomeIcons.Delete, null, tint = LocalHomeColors.current.primary) },
                    onClick = {
                        Diag.clear()
                        savedPath = null
                        tick++
                    },
                ),
            ),
        )

        SettingsCardGroup(
            title = t("当前会话", "Current session"),
            items = buildList {
                add(infoItem(t("会话 ID", "Session ID"), Diag.sessionId))
                add(infoItem(t("时长", "Duration"), "${format(Diag.elapsedMs() / 1000.0)} s"))
                add(infoItem(t("事件", "Events"), "${Diag.eventCount()}"))
                add(infoItem(t("保存目录", "Folder"), DiagPlatform.reportDirectoryLabel()))
                notes.forEach { (name, value) -> add(infoItem(name, value)) }
            },
        )

        savedPath?.let { path ->
            SettingsCardGroup(
                title = t("最近导出", "Last export"),
                items = listOf(infoItem(t("文件", "File"), path)),
            )
        }

        SettingsCardGroup(
            title = t("关键指标（毫秒，p50 / p95 / 最大）", "Key metrics (ms, p50 / p95 / max)"),
            items = metrics.map { (name, summary) ->
                infoItem(
                    metricLabel(name),
                    "${format(summary.p50)} / ${format(summary.p95)} / ${format(summary.max)}" +
                        "  (n=${summary.count})",
                )
            }.ifEmpty { listOf(infoItem(t("暂无样本", "No samples yet"), "-")) },
        )

        SettingsCardGroup(
            title = t("计数", "Counters"),
            items = counters.map { (name, value) -> infoItem(counterLabel(name), value.toString()) }
                .ifEmpty { listOf(infoItem(t("暂无计数", "No counters yet"), "-")) },
        )

        if (events.isNotEmpty()) {
            SettingsCardGroup(
                title = t("最近事件", "Recent events"),
                items = listOf(SettingsItemData(title = events.joinToString("\n"))),
            )
        }

        Text(
            text = t(
                "报告里只有设备型号、系统版本、蓝牙写入时延和操作计数，不含按键内容和任何账号信息。",
                "The report contains only device model, OS version, BLE write latency and counters — no key contents or account data.",
            ),
            style = MaterialTheme.typography.bodySmall,
            fontSize = 12.sp,
            color = LocalHomeColors.current.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
        )

        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun infoItem(title: String, value: String) = SettingsItemData(
    title = title,
    subtitle = value,
)

private fun metricLabel(name: String): String = t(
    when (name) {
        "input.mouseIntervalMs" -> "输入采样间隔"
        "gatt.writeGapMs" -> "两次写入间隔"
        "gatt.blockMs" -> "单帧占用时长"
        else -> name
    },
    when (name) {
        "input.mouseIntervalMs" -> "Input sample interval"
        "gatt.writeGapMs" -> "Gap between writes"
        "gatt.blockMs" -> "Per-frame block time"
        else -> name
    },
)

private fun counterLabel(name: String): String = t(
    when (name) {
        "input.moveFrames" -> "光标移动帧"
        "input.wheelFrames" -> "滚轮帧"
        "input.buttonFrames" -> "按键帧"
        "input.idleFrames" -> "静止帧"
        "queue.pending" -> "当前积压帧数"
        "queue.clampedFrames" -> "位移被截断的帧"
        "queue.droppedFrames" -> "被丢弃的帧"
        "queue.mouseFrames" -> "队列收到的鼠标帧"
        "queue.wheelFrames" -> "队列收到的滚轮帧"
        "gatt.noResponseFrames" -> "无应答写帧"
        "gatt.ackFrames" -> "有应答写帧"
        "gatt.errors" -> "传输错误"
        else -> name
    },
    when (name) {
        "input.moveFrames" -> "Cursor move frames"
        "input.wheelFrames" -> "Wheel frames"
        "input.buttonFrames" -> "Button frames"
        "input.idleFrames" -> "Idle frames"
        "queue.pending" -> "Pending frames now"
        "queue.clampedFrames" -> "Clamped motion frames"
        "queue.droppedFrames" -> "Dropped frames"
        "queue.mouseFrames" -> "Mouse frames queued"
        "queue.wheelFrames" -> "Wheel frames queued"
        "gatt.noResponseFrames" -> "Write-without-response frames"
        "gatt.ackFrames" -> "Write-with-response frames"
        "gatt.errors" -> "Transport errors"
        else -> name
    },
)

private const val KEY_DIAG_ENABLED = "diag_enabled"
