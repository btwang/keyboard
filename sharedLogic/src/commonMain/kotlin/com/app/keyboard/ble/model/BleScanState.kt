// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble.model

/**
 * BLE 扫描状态。
 */
sealed interface BleScanState {

    /** 未在扫描 */
    data object Idle : BleScanState

    /** 正在扫描附近外设 */
    data object Scanning : BleScanState

    /** 扫描失败（常见原因：蓝牙未开启、权限不足） */
    data class Failed(val message: String) : BleScanState
}
