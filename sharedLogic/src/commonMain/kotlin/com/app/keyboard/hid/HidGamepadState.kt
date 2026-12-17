// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.hid

/**
 * 游戏手柄状态（对应经典描述符 Report ID 3）。
 *
 * 报文共 14 字节：
 * - 3 字节：19 个按键位（bit0..bit18），其余 5 bit 填充
 * - 1 字节：低 4 bit 为 Hat Switch（0..7，中立为 0xF），高 4 bit 填充
 * - 10 字节：5 个 16-bit 轴 X/Y/Z/Rx/Rz（0..65535，中位 32768）
 */
class HidGamepadState {
    /** 按下的按键索引（0..18） */
    val buttons = mutableSetOf<Int>()

    /** Hat 方向 0..7；-1 表示中立 */
    var hat: Int = -1

    var axisX: Int = AXIS_CENTER
    var axisY: Int = AXIS_CENTER
    var axisZ: Int = AXIS_CENTER
    var axisRx: Int = AXIS_CENTER
    var axisRz: Int = AXIS_CENTER

    fun setButton(index: Int, pressed: Boolean) {
        if (pressed) buttons.add(index) else buttons.remove(index)
    }

    fun build(mode: GamepadDpadMode = GamepadDpadMode.NATIVE, dpadMask: Int = 0): ByteArray {
        val out = ByteArray(REPORT_SIZE)
        var buttonMask = 0
        for (b in buttons) {
            if (b in 0 until BUTTON_COUNT && b !in 12..15) {
                buttonMask = buttonMask or (1 shl b)
            }
        }
        val encoded = when (mode) {
            GamepadDpadMode.ANDROID -> androidGamepadButtonMask(buttonMask)
            GamepadDpadMode.WEB -> buttonMask or ((dpadMask and 0x0F) shl 12)
            GamepadDpadMode.NATIVE -> buttonMask
        }
        out[0] = (encoded and 0xFF).toByte()
        out[1] = ((encoded shr 8) and 0xFF).toByte()
        out[2] = ((encoded shr 16) and 0x07).toByte()
        val hatValue = if (mode == GamepadDpadMode.WEB) -1 else hat
        out[3] = (if (hatValue in 0..7) hatValue else HAT_NEUTRAL).toByte()
        putAxis(out, 4, axisX)
        putAxis(out, 6, axisY)
        putAxis(out, 8, axisZ)
        putAxis(out, 10, axisRx)
        putAxis(out, 12, axisRz)
        return out
    }

    private fun androidGamepadButtonMask(buttonMask: Int): Int {
        val sources = intArrayOf(0, 1, 3, 4, 6, 7, 8, 9, 10, 11, 13, 14)
        var encoded = 0
        sources.forEachIndexed { source, destination ->
            if (buttonMask and (1 shl source) != 0) encoded = encoded or (1 shl destination)
        }
        if (buttonMask and (1 shl 16) != 0) encoded = encoded or (1 shl 12)
        return encoded or (buttonMask and ((1 shl 17) or (1 shl 18)))
    }

    private fun putAxis(out: ByteArray, offset: Int, value: Int) {
        val v = value.coerceIn(0, 65535)
        out[offset] = (v and 0xff).toByte()
        out[offset + 1] = ((v shr 8) and 0xff).toByte()
    }

    companion object {
        const val BUTTON_COUNT = 19
        const val REPORT_SIZE = 14
        const val AXIS_CENTER = 32768
        const val HAT_NEUTRAL = 0x0F
    }
}

enum class GamepadDpadMode {
    NATIVE,
    ANDROID,
    WEB,
    ;

    companion object {
        fun fromPreference(value: String?): GamepadDpadMode = when (value) {
            "android" -> ANDROID
            "web", "web_buttons" -> WEB
            // "native_hat" 与历史值 "native" 都映射到 NATIVE
            else -> NATIVE
        }
    }
}

/** 方向键掩码 bit0 上、bit1 下、bit2 左、bit3 右，转成 HID hat 0..7。 */
fun dpadMaskToHat(mask: Int): Int = when (mask and 0x0F) {
    0x01 -> 0
    0x09 -> 1
    0x08 -> 2
    0x0A -> 3
    0x02 -> 4
    0x06 -> 5
    0x04 -> 6
    0x05 -> 7
    else -> -1
}
