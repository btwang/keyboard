// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble

/**
 * BLE 协议层通用常量。
 */
object BleConstants {

    /**
     * Client Characteristic Configuration Descriptor（CCCD）。
     * 写入 0x0001 开启 Notification，0x0002 开启 Indication。
     */
    val CCCD_UUID: BleUuid = BleUuid("00002902-0000-1000-8000-00805f9b34fb")

    /** 默认扫描时长（毫秒） */
    const val DEFAULT_SCAN_DURATION_MS: Long = 10_000L

    /** CCCD：启用 Notification */
    val ENABLE_NOTIFICATION_VALUE: ByteArray = byteArrayOf(0x01, 0x00)

    /** CCCD：关闭 Notification */
    val DISABLE_NOTIFICATION_VALUE: ByteArray = byteArrayOf(0x00, 0x00)
}
