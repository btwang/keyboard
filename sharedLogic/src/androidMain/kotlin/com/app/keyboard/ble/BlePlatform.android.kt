// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Android 平台工厂实现。
 */
actual fun createBleRepository(platformContext: Any?): BleRepository {
    val context = platformContext as? Context
        ?: error("Android 端创建 BleRepository 必须传入 Context")
    return AndroidBleRepository(context.applicationContext)
}

/**
 * Android 端控制器：接入 benchmarkState。
 */
fun createAndroidDeviceSelectionController(platformContext: Any?): BleDeviceSelectionController {
    val context = platformContext as? Context
        ?: error("Android 端创建控制器必须传入 Context")
    val repo = AndroidBleRepository(context.applicationContext)
    val gattClient = repo.gattClient
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val benchFlow = gattClient.benchmarkState.map {
        BleDeviceSelectionController.BenchmarkState(
            running = it.running,
            sentCount = it.sentCount,
            ackCount = it.ackCount,
            avgLatencyMs = it.avgLatencyMs,
            avgE2eLatencyMs = it.avgE2eLatencyMs,
            writeType = it.writeType,
            notifyCount = it.notifyCount,
            lastNotifyHex = it.lastNotifyHex,
            recentLogs = it.recentLogs,
        )
    }.stateIn(scope, SharingStarted.Lazily, BleDeviceSelectionController.BenchmarkState())

    return object : BleDeviceSelectionController(repo) {
        override val benchmarkState: StateFlow<BleDeviceSelectionController.BenchmarkState> = benchFlow
        override fun startBenchmark() = gattClient.startBenchmark()
        override fun stopBenchmark() = gattClient.stopBenchmark()
    }
}
