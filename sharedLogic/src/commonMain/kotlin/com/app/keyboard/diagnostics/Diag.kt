// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-18.
package com.app.keyboard.diagnostics

import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.TimeSource

private const val MAX_EVENTS = 800
private const val MAX_SAMPLES = 512

/** 单个指标的汇总（用于界面与报告）。 */
data class DiagSummary(
    val count: Int,
    val p50: Double,
    val p95: Double,
    val max: Double,
    val avg: Double,
)

/** 定长样本环，够算 p50/p95，又不吃内存。 */
internal class DiagSeries {
    var count: Int = 0
        private set
    private var sum: Double = 0.0
    private var min: Double = Double.MAX_VALUE
    private var max: Double = -Double.MAX_VALUE
    private val samples = DoubleArray(MAX_SAMPLES)
    private var cursor = 0

    fun add(value: Double) {
        if (!value.isFinite()) return
        count++
        sum += value
        if (value < min) min = value
        if (value > max) max = value
        samples[cursor] = value
        cursor = (cursor + 1) % MAX_SAMPLES
    }

    fun summary(): DiagSummary {
        if (count == 0) return DiagSummary(0, 0.0, 0.0, 0.0, 0.0)
        val size = if (count < MAX_SAMPLES) count else MAX_SAMPLES
        val sorted = DoubleArray(size) { samples[it] }
        sorted.sort()
        return DiagSummary(
            count = count,
            p50 = sorted[(size - 1) * 50 / 100],
            p95 = sorted[(size - 1) * 95 / 100],
            max = max,
            avg = sum / count,
        )
    }

    fun reset() {
        count = 0
        sum = 0.0
        min = Double.MAX_VALUE
        max = -Double.MAX_VALUE
        cursor = 0
        samples.fill(0.0)
    }
}

/**
 * 轻量诊断日志：只放内存里的环形缓冲 + 指标聚合，导出时才落盘。
 *
 * 用于排查「滑动不跟手 / 滑不动」这类问题：把输入采样、发送队列、GATT 写入三段的时延
 * 分开记录，就能判断卡在手机 UI、排队还是蓝牙链路。
 */
object Diag {
    /** 布尔开关，读写不加锁；个别线程晚一帧看到旧值无影响。 */
    var enabled: Boolean = true

    val sessionId: String = buildSessionId()

    private val start = TimeSource.Monotonic.markNow()
    private val events = ArrayDeque<String>()
    private val series = LinkedHashMap<String, DiagSeries>()
    private val counters = LinkedHashMap<String, Long>()
    private val notes = LinkedHashMap<String, String>()
    private val lastIntervals = HashMap<String, Double>()
    private val lastEventAt = HashMap<String, Double>()

    fun elapsedMs(): Double = start.elapsedNow().inWholeMicroseconds / 1000.0

    /** 关键事件：连接、断线、写入失败、模式切换等。 */
    fun event(tag: String, message: String) {
        if (!enabled) return
        val line = "[${format(elapsedMs())}] $tag · $message"
        DiagLock.run {
            if (events.size >= MAX_EVENTS) events.removeFirst()
            events.addLast(line)
        }
    }

    /** 同一 tag 的事件按最小间隔丢弃，避免每帧错误把缓冲刷满、还拖慢主线程。 */
    fun eventThrottled(tag: String, message: String, minIntervalMs: Double = 500.0) {
        if (!enabled) return
        val now = elapsedMs()
        val last = DiagLock.run { lastEventAt[tag] }
        if (last != null && now - last < minIntervalMs) {
            count("event.suppressed")
            return
        }
        DiagLock.run { lastEventAt[tag] = now }
        event(tag, message)
    }

    /** 计数：丢帧、重连次数、clamp 次数等。 */
    fun count(name: String, by: Long = 1L) {
        if (!enabled) return
        DiagLock.run { counters[name] = (counters[name] ?: 0L) + by }
    }

    /** 计数型快照值（累计量同步进来，避免每帧调用 count）。 */
    fun gauge(name: String, value: Long) {
        if (!enabled) return
        DiagLock.run { counters[name] = value }
    }

    /** 一次性说明：设备名、写入类型、灵敏度等。 */
    fun note(name: String, value: String) {
        if (!enabled) return
        DiagLock.run { notes[name] = value }
    }

    /** 时延样本（毫秒）。 */
    fun mark(name: String, valueMs: Double) {
        if (!enabled) return
        DiagLock.run { series.getOrPut(name) { DiagSeries() }.add(valueMs) }
    }

    /** 记录与上一次调用的间隔（毫秒），用于观察采样频率。 */
    fun markInterval(name: String) {
        if (!enabled) return
        val now = elapsedMs()
        val last = DiagLock.run { lastIntervals.put(name, now) }
        if (last != null) mark(name, now - last)
    }

    fun metricSummaries(): List<Pair<String, DiagSummary>> = DiagLock.run {
        series.map { (name, s) -> name to s.summary() }
    }

    fun counterSnapshot(): Map<String, Long> = DiagLock.run { LinkedHashMap(counters) }

    fun noteSnapshot(): Map<String, String> = DiagLock.run { LinkedHashMap(notes) }

    fun recentEvents(limit: Int = 120): List<String> = DiagLock.run {
        val from = (events.size - limit).coerceAtLeast(0)
        events.drop(from)
    }

    fun eventCount(): Int = DiagLock.run { events.size }

    fun clear() {
        DiagLock.run {
            events.clear()
            series.clear()
            counters.clear()
            notes.clear()
            lastIntervals.clear()
            lastEventAt.clear()
        }
    }

    /** 生成纯文本报告，供导出/分享。 */
    fun report(): String = DiagLock.run {
        val sb = StringBuilder(8192)
        sb.appendLine("Keyboard 诊断日志 / diagnostics")
        sb.appendLine("导出时间: ${DiagPlatform.wallClock()}")
        sb.appendLine("会话 ID: $sessionId")
        sb.appendLine("会话时长: ${format(elapsedMs() / 1000.0)} s")
        DiagPlatform.deviceInfo().forEach { (key, value) -> sb.appendLine("$key: $value") }
        sb.appendLine()
        sb.appendLine("== 时延指标 (ms) ==")
        sb.appendLine("指标\t样本\tp50\tp95\t最大\t平均")
        if (series.isEmpty()) sb.appendLine("(无)")
        series.forEach { (name, s) ->
            val m = s.summary()
            sb.appendLine(
                "$name\t${m.count}\t${format(m.p50)}\t${format(m.p95)}\t" +
                    "${format(m.max)}\t${format(m.avg)}",
            )
        }
        sb.appendLine()
        sb.appendLine("== 计数 ==")
        if (counters.isEmpty()) sb.appendLine("(无)")
        counters.forEach { (name, value) -> sb.appendLine("$name\t$value") }
        sb.appendLine()
        sb.appendLine("== 会话信息 ==")
        if (notes.isEmpty()) sb.appendLine("(无)")
        notes.forEach { (name, value) -> sb.appendLine("$name\t$value") }
        sb.appendLine()
        sb.appendLine("== 事件 (${events.size}) ==")
        if (events.isEmpty()) sb.appendLine("(无)")
        events.forEach { sb.appendLine(it) }
        sb.toString()
    }

    private fun buildSessionId(): String {
        val alphabet = "0123456789abcdefghijklmnopqrstuvwxyz"
        return buildString(6) {
            repeat(6) { append(alphabet[Random.nextInt(alphabet.length)]) }
        }
    }
}

fun format(value: Double): String {
    if (!value.isFinite()) return "-"
    val scaled = (value * 10).roundToInt()
    val absScaled = kotlin.math.abs(scaled)
    val sign = if (scaled < 0) "-" else ""
    return "$sign${absScaled / 10}.${absScaled % 10}"
}
