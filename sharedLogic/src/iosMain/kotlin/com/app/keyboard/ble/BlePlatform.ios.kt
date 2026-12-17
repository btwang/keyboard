// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble

/**
 * iOS 平台工厂实现。
 *
 * BLE 由纯 Kotlin 的 [CoreBleNativeHandler]（直接调用 CoreBluetooth）+
 * [IosBleRepository] 提供，无需 Swift 侧实现。
 */
actual fun createBleRepository(platformContext: Any?): BleRepository {
    val handler = CoreBleNativeHandler()
    val repository = IosBleRepository(handler)
    handler.repository = repository
    return repository
}
