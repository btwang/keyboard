// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble.model

/**
 * GATT 连接状态机。
 *
 * UI 层只需订阅该状态即可渲染连接中 / 已连接 / 失败等界面。
 */
sealed interface BleConnectionState {

    /** 当前未连接任何外设 */
    data object Idle : BleConnectionState

    /** 正在建立 GATT 连接 */
    data class Connecting(val device: BleDevice) : BleConnectionState

    /** 已成功连接并完成基础服务发现 */
    data class Connected(val device: BleDevice) : BleConnectionState

    /** 连接或通信失败 */
    data class Failed(val device: BleDevice?, val message: String) : BleConnectionState

    /** 正在主动断开 */
    data class Disconnecting(val device: BleDevice) : BleConnectionState
}
