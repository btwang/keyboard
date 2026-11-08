package com.app.keyboard.ble

/**
 * 跨平台 BLE UUID 值对象。
 *
 * 使用字符串承载 UUID，避免在 common 层依赖 JVM / iOS 平台类型。
 */
data class BleUuid(val value: String) {
    init {
        require(value.isNotBlank()) { "BLE UUID 不能为空" }
    }

    override fun toString(): String = value
}
