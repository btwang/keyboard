// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble.model

/**
 * 设备选择页聚合 UI 状态。
 *
 * Android Compose / iOS SwiftUI 都直接绑定该状态，保证双端展示逻辑一致。
 */
data class BleSelectionUiState(
    val isBluetoothEnabled: Boolean = false,
    val scanState: BleScanState = BleScanState.Idle,
    val devices: List<BleDevice> = emptyList(),
    val bondedDevices: List<BleDevice> = emptyList(),
    val connectionState: BleConnectionState = BleConnectionState.Idle,
    /** 当前正在连接/已连接的目标设备 ID（对齐旧版：connectionTargetAddress） */
    val connectionTargetId: String? = null,
    val statusMessage: String? = null,
    /** HID 发送/写入失败提示（键盘页 header 单独展示） */
    val transportMessage: String? = null,
    /** BLE→USB HID 桥接模式激活 */
    val bridgeActive: Boolean = false,
)

/** 已连接设备名称；未连接时返回 null */
fun BleSelectionUiState.connectedDeviceName(): String? =
    (connectionState as? BleConnectionState.Connected)?.device?.name
