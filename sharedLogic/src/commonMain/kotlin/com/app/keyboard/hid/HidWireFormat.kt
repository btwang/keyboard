package com.app.keyboard.hid

/**
 * BLE GATT 写入时的报文编码策略。
 *
 * | 模式 | 说明 | 适用场景 |
 * |------|------|----------|
 * | BOOT_RAW | 8B 键盘 / 4B 鼠标，无 Report ID | Keyboard_Mouse 类 BLE 透传 dongle |
 * | WITH_REPORT_ID | 首字节为 Report ID | 部分 BLE HID 固件 |
 * | BTREMOTE_COMPAT | 保持 BtRemote 原始 2B 键盘/2B 遥控 | 固件与 BtRemote payload 一致时 |
 */
enum class HidWireFormat {
    BOOT_RAW,
    WITH_REPORT_ID,
    BTREMOTE_COMPAT,
}
