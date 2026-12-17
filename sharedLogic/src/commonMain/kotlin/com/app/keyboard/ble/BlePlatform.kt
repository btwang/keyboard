// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble

/**
 * 平台工厂：在各自 target 中创建 [BleRepository] 实例。
 *
 * Android 需要 [android.content.Context]；
 * iOS 由系统蓝牙栈自动管理，无需额外上下文。
 */
expect fun createBleRepository(platformContext: Any? = null): BleRepository
