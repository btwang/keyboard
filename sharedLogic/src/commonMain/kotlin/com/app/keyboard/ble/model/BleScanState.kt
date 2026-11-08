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
