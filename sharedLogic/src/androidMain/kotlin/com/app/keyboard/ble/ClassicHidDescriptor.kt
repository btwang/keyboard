// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble

/**
 * 复合 HID 描述符（移植自 旧版 GamepadDescriptor.SHARED_HID_DESCRIPTOR）。
 *
 * 一个 SDP 注册同时暴露四类设备，Report ID 分配：
 * - 1 键盘（8 字节报告体：mod + reserved + 6 keycode）
 * - 2 鼠标（4 字节报告体：buttons + dx + dy + wheel）
 * - 3 游戏手柄
 * - 4 Consumer Control（2 字节报告体）
 */
internal object ClassicHidDescriptor {

    private const val GAMEPAD_BUTTON_COUNT = 19
    private const val GAMEPAD_BUTTON_PADDING_BITS = 5

    /** 把 Int 字面量（含 0x80 以上）按低 8 位转成 Byte。 */
    private fun b(vararg values: Int): ByteArray =
        ByteArray(values.size) { values[it].toByte() }

    val bytes: ByteArray = b(
        // ------------------------------------------------ Keyboard (Report ID 1)
        0x05, 0x01,             // USAGE_PAGE (Generic Desktop)
        0x09, 0x06,             // USAGE (Keyboard)
        0xA1, 0x01,             // COLLECTION (Application)
        0x85, 0x01,             //   REPORT_ID (1)
        0x05, 0x07,             //   USAGE_PAGE (Keyboard)
        0x19, 0xE0,             //   USAGE_MINIMUM (LeftControl)
        0x29, 0xE7,             //   USAGE_MAXIMUM (Right GUI)
        0x15, 0x00,             //   LOGICAL_MINIMUM (0)
        0x25, 0x01,             //   LOGICAL_MAXIMUM (1)
        0x75, 0x01,             //   REPORT_SIZE (1)
        0x95, 0x08,             //   REPORT_COUNT (8)
        0x81, 0x02,             //   INPUT (Data,Var,Abs) - Modifier
        0x95, 0x01,             //   REPORT_COUNT (1)
        0x75, 0x08,             //   REPORT_SIZE (8)
        0x81, 0x03,             //   INPUT (Cnst,Var,Abs) - Reserved
        0x95, 0x05,             //   REPORT_COUNT (5)
        0x75, 0x01,             //   REPORT_SIZE (1)
        0x05, 0x08,             //   USAGE_PAGE (LEDs)
        0x19, 0x01,             //   USAGE_MINIMUM (Num Lock)
        0x29, 0x05,             //   USAGE_MAXIMUM (Kana)
        0x91, 0x02,             //   OUTPUT (Data,Var,Abs) - LED
        0x95, 0x01,             //   REPORT_COUNT (1)
        0x75, 0x03,             //   REPORT_SIZE (3)
        0x91, 0x03,             //   OUTPUT (Cnst,Var,Abs) - LED padding
        0x95, 0x06,             //   REPORT_COUNT (6)
        0x75, 0x08,             //   REPORT_SIZE (8)
        0x15, 0x00,             //   LOGICAL_MINIMUM (0)
        0x25, 0x65,             //   LOGICAL_MAXIMUM (101)
        0x05, 0x07,             //   USAGE_PAGE (Keyboard)
        0x19, 0x00,             //   USAGE_MINIMUM (Reserved)
        0x29, 0x65,             //   USAGE_MAXIMUM (Application)
        0x81, 0x00,             //   INPUT (Data,Ary,Abs) - Keycodes
        0xC0,                   // END_COLLECTION

        // ------------------------------------------------ Mouse (Report ID 2)
        0x05, 0x01,             // USAGE_PAGE (Generic Desktop)
        0x09, 0x02,             // USAGE (Mouse)
        0xA1, 0x01,             // COLLECTION (Application)
        0x85, 0x02,             //   REPORT_ID (2)
        0x09, 0x01,             //   USAGE (Pointer)
        0xA1, 0x00,             //   COLLECTION (Physical)
        0x05, 0x09,             //     USAGE_PAGE (Button)
        0x19, 0x01,             //     USAGE_MINIMUM (Button 1)
        0x29, 0x03,             //     USAGE_MAXIMUM (Button 3)
        0x15, 0x00,             //     LOGICAL_MINIMUM (0)
        0x25, 0x01,             //     LOGICAL_MAXIMUM (1)
        0x95, 0x03,             //     REPORT_COUNT (3)
        0x75, 0x01,             //     REPORT_SIZE (1)
        0x81, 0x02,             //     INPUT (Data,Var,Abs)
        0x95, 0x01,             //     REPORT_COUNT (1)
        0x75, 0x05,             //     REPORT_SIZE (5)
        0x81, 0x03,             //     INPUT (Cnst,Var,Abs)
        0x05, 0x01,             //     USAGE_PAGE (Generic Desktop)
        0x09, 0x30,             //     USAGE (X)
        0x09, 0x31,             //     USAGE (Y)
        0x15, 0x81,             //     LOGICAL_MINIMUM (-127)
        0x25, 0x7F,             //     LOGICAL_MAXIMUM (127)
        0x75, 0x08,             //     REPORT_SIZE (8)
        0x95, 0x02,             //     REPORT_COUNT (2)
        0x81, 0x06,             //     INPUT (Data,Var,Rel)
        0x09, 0x38,             //     USAGE (Wheel)
        0x15, 0x81,             //     LOGICAL_MINIMUM (-127)
        0x25, 0x7F,             //     LOGICAL_MAXIMUM (127)
        0x75, 0x08,             //     REPORT_SIZE (8)
        0x95, 0x01,             //     REPORT_COUNT (1)
        0x81, 0x06,             //     INPUT (Data,Var,Rel)
        0xC0,                   //   END_COLLECTION
        0xC0,                   // END_COLLECTION

        // ------------------------------------------------ Gamepad (Report ID 3)
        0x05, 0x01,             // USAGE_PAGE (Generic Desktop)
        0x09, 0x05,             // USAGE (Gamepad)
        0xA1, 0x01,             // COLLECTION (Application)
        0x85, 0x03,             //   REPORT_ID (3)
        0x05, 0x09,             //   USAGE_PAGE (Button)
        0x19, 0x01,             //     USAGE_MINIMUM (Button 1)
        0x29, GAMEPAD_BUTTON_COUNT,
        0x15, 0x00,             //     LOGICAL_MINIMUM (0)
        0x25, 0x01,             //     LOGICAL_MAXIMUM (1)
        0x75, 0x01,             //     REPORT_SIZE (1)
        0x95, GAMEPAD_BUTTON_COUNT,
        0x81, 0x02,             //     INPUT (Data,Var,Abs)
        0x75, 0x01,             //     REPORT_SIZE (1)
        0x95, GAMEPAD_BUTTON_PADDING_BITS,
        0x81, 0x03,             //     INPUT (Cnst,Var,Abs)
        0x05, 0x01,             //     USAGE_PAGE (Generic Desktop)
        0x09, 0x39,             //     USAGE (Hat Switch)
        0x15, 0x00,             //     LOGICAL_MINIMUM (0)
        0x25, 0x07,             //     LOGICAL_MAXIMUM (7)
        0x35, 0x00,             //     PHYSICAL_MINIMUM (0)
        0x46, 0x3B, 0x01,       //     PHYSICAL_MAXIMUM (315)
        0x65, 0x14,             //     UNIT (English Rotation)
        0x75, 0x04,             //     REPORT_SIZE (4)
        0x95, 0x01,             //     REPORT_COUNT (1)
        0x81, 0x42,             //     INPUT (Data,Var,Abs,Null)
        0x65, 0x00,             //     UNIT (None)
        0x75, 0x04,             //     REPORT_SIZE (4)
        0x95, 0x01,             //     REPORT_COUNT (1)
        0x81, 0x03,             //     INPUT (Cnst,Var,Abs)
        0x05, 0x01,             //     USAGE_PAGE (Generic Desktop)
        0x09, 0x30,             //     USAGE (X)
        0x09, 0x31,             //     USAGE (Y)
        0x09, 0x32,             //     USAGE (Z)
        0x09, 0x33,             //     USAGE (Rx)
        0x09, 0x35,             //     USAGE (Rz)
        0x15, 0x00,             //     LOGICAL_MINIMUM (0)
        0x27, 0xFF, 0xFF, 0x00, 0x00, // LOGICAL_MAXIMUM (65535)
        0x75, 0x10,             //     REPORT_SIZE (16)
        0x95, 0x05,             //     REPORT_COUNT (5)
        0x81, 0x02,             //     INPUT (Data,Var,Abs)
        0xC0,                   // END_COLLECTION

        // ------------------------------------------------ Consumer (Report ID 4)
        0x05, 0x0C,             // USAGE_PAGE (Consumer)
        0x09, 0x01,             // USAGE (Consumer Control)
        0xA1, 0x01,             // COLLECTION (Application)
        0x85, 0x04,             //   REPORT_ID (4)
        0x15, 0x00,             //   LOGICAL_MINIMUM (0)
        0x26, 0xFF, 0x03,       //   LOGICAL_MAXIMUM (1023)
        0x19, 0x00,             //   USAGE_MINIMUM (Unassigned)
        0x2A, 0xFF, 0x03,       //   USAGE_MAXIMUM (1023)
        0x75, 0x10,             //   REPORT_SIZE (16)
        0x95, 0x01,             //   REPORT_COUNT (1)
        0x81, 0x00,             //   INPUT (Data,Ary,Abs)
        0xC0,                   // END_COLLECTION
    )
}
