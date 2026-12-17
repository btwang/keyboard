// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.hid

/**
 * 将 BtRemote 风格的 [reportId + payload] 编码为 BLE GATT 可写入的字节数组。
 *
 * 经典蓝牙与 BLE 的核心差异：
 * - 经典：`BluetoothHidDevice.sendReport(device, reportId, bytes)`，Report ID 由系统栈处理
 * - BLE：只能 `writeCharacteristic(rawBytes)`，需在此手动编码
 */
object HidWireEncoder {

    fun encode(
        reportId: Int,
        payload: ByteArray,
        format: HidWireFormat = HidWireFormat.BOOT_RAW,
    ): ByteArray {
        return when (format) {
            HidWireFormat.BTREMOTE_COMPAT -> payload
            HidWireFormat.WITH_REPORT_ID -> byteArrayOf(reportId.toByte()) + payload
            HidWireFormat.BOOT_RAW -> encodeBootRaw(reportId, payload)
        }
    }

    private fun encodeBootRaw(reportId: Int, payload: ByteArray): ByteArray {
        return when (reportId) {
            HidReportId.KEYBOARD -> encodeKeyboardBoot(payload)
            HidReportId.MOUSE -> encodeMouseBoot(payload)
            HidReportId.REMOTE -> payload // 遥控指令多数 dongle 不支持，原样透传
            else -> payload
        }
    }

    /**
     * BtRemote 键盘 payload 为 2 字节 [Modifier, KeyCode]，
     * BLE Boot 键盘需展开为 8 字节 [Mod, 0x00, Key1..Key6]。
     */
    private fun encodeKeyboardBoot(payload: ByteArray): ByteArray {
        if (payload.size >= HidConstants.KEYBOARD_REPORT_SIZE) {
            return payload.copyOf(HidConstants.KEYBOARD_REPORT_SIZE)
        }
        if (payload.size == 2) {
            val modifier = payload[0]
            val key = payload[1]
            return if (key.toInt() == 0) {
                HidReportBuilder.buildKeyboardReport(modifier, emptyList())
            } else {
                HidReportBuilder.buildKeyboardReport(modifier, listOf(key))
            }
        }
        return HidReportBuilder.buildKeyboardReport(0, emptyList())
    }

    /** BtRemote 鼠标 payload 已是 4 字节 [Buttons, X, Y, Wheel] */
    private fun encodeMouseBoot(payload: ByteArray): ByteArray {
        if (payload.size >= HidConstants.MOUSE_REPORT_SIZE) {
            return payload.copyOf(HidConstants.MOUSE_REPORT_SIZE)
        }
        return HidReportBuilder.buildMouseReport(0, 0, 0)
    }
}
