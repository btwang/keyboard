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
