// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-18.
package com.app.keyboard.diagnostics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DiagTest {
    @Test
    fun reportContainsMetricsAndEvents() {
        Diag.clear()
        repeat(10) { Diag.mark("gatt.blockMs", it.toDouble()) }
        Diag.count("gatt.errors", 2)
        Diag.note("设备", "XP_TEST / AA:BB")
        Diag.event("连接", "通道就绪 XP_TEST")

        val rows = Diag.metricSummaries().toMap()
        val block = rows.getValue("gatt.blockMs")
        assertEquals(10, block.count)
        assertEquals(9.0, block.max)
        assertEquals(4.5, block.avg)
        assertEquals(2L, Diag.counterSnapshot()["gatt.errors"])

        val report = Diag.report()
        assertTrue(report.contains("gatt.blockMs"))
        assertTrue(report.contains("通道就绪"))
        assertTrue(report.contains("XP_TEST"))
    }
}
