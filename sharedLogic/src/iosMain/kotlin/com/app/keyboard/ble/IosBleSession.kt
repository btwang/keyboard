// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble

import com.app.keyboard.ble.model.BleSelectionUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * iOS BLE 会话入口：组合 [IosBleRepository] + [BleDeviceSelectionController]。
 *
 * Swift UI 通过 [observeUiState] 订阅共享 UI 状态，通过 [controller] 转发用户操作。
 */
class IosBleSession(
    nativeHandler: IosBleNativeHandler,
) {
    val repository: IosBleRepository = IosBleRepository(nativeHandler)
    val controller: BleDeviceSelectionController = BleDeviceSelectionController(repository)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var observeJob: Job? = null

    fun observeUiState(onState: (BleSelectionUiState) -> Unit) {
        observeJob?.cancel()
        observeJob = scope.launch {
            controller.uiState.collect { onState(it) }
        }
    }

    fun close() {
        observeJob?.cancel()
        controller.close()
        scope.cancel()
    }
}
