// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.hid

/**
 * 完整键盘布局定义（对齐 Keyboard_Mouse activity_main.xml 六行结构）。
 */
object KeyboardLayout {

    data class Key(val label: String, val code: Byte, val weight: Float = 1f)

    data class ModifierKey(val label: String, val bit: Byte)

    val functionRow: List<Key> = listOf(
        Key("Esc", HidKeyCode.ESC),
        Key("F1", HidKeyCode.F1), Key("F2", HidKeyCode.F2), Key("F3", HidKeyCode.F3),
        Key("F4", HidKeyCode.F4), Key("F5", HidKeyCode.F5), Key("F6", HidKeyCode.F6),
        Key("F7", HidKeyCode.F7), Key("F8", HidKeyCode.F8), Key("F9", HidKeyCode.F9),
        Key("F10", HidKeyCode.F10), Key("F11", HidKeyCode.F11), Key("F12", HidKeyCode.F12),
    )

    val numberRow: List<Key> = listOf(
        Key("`", HidKeyCode.GRAVE),
        Key("1", HidKeyCode.KEY_1), Key("2", HidKeyCode.KEY_2), Key("3", HidKeyCode.KEY_3),
        Key("4", HidKeyCode.KEY_4), Key("5", HidKeyCode.KEY_5), Key("6", HidKeyCode.KEY_6),
        Key("7", HidKeyCode.KEY_7), Key("8", HidKeyCode.KEY_8), Key("9", HidKeyCode.KEY_9),
        Key("0", HidKeyCode.KEY_0), Key("-", HidKeyCode.MINUS), Key("=", HidKeyCode.EQUAL),
        Key("⌫", HidKeyCode.BACKSPACE, weight = 1.4f),
    )

    val qwertyRow: List<Key> = listOf(
        Key("Tab", HidKeyCode.TAB, weight = 1.2f),
        Key("Q", HidKeyCode.Q), Key("W", HidKeyCode.W), Key("E", HidKeyCode.E),
        Key("R", HidKeyCode.R), Key("T", HidKeyCode.T), Key("Y", HidKeyCode.Y),
        Key("U", HidKeyCode.U), Key("I", HidKeyCode.I), Key("O", HidKeyCode.O),
        Key("P", HidKeyCode.P), Key("[", HidKeyCode.LEFT_BRACKET), Key("]", HidKeyCode.RIGHT_BRACKET),
    )

    val homeRow: List<Key> = listOf(
        Key("Caps", HidKeyCode.CAPS_LOCK, weight = 1.3f),
        Key("A", HidKeyCode.A), Key("S", HidKeyCode.S), Key("D", HidKeyCode.D),
        Key("F", HidKeyCode.F), Key("G", HidKeyCode.G), Key("H", HidKeyCode.H),
        Key("J", HidKeyCode.J), Key("K", HidKeyCode.K), Key("L", HidKeyCode.L),
        Key(";", HidKeyCode.SEMICOLON), Key("'", HidKeyCode.APOSTROPHE),
        Key("Enter", HidKeyCode.ENTER, weight = 1.5f),
    )

    val bottomAlphaRow: List<Key> = listOf(
        Key("Z", HidKeyCode.Z), Key("X", HidKeyCode.X), Key("C", HidKeyCode.C),
        Key("V", HidKeyCode.V), Key("B", HidKeyCode.B), Key("N", HidKeyCode.N),
        Key("M", HidKeyCode.M), Key(",", HidKeyCode.COMMA), Key(".", HidKeyCode.PERIOD),
        Key("/", HidKeyCode.SLASH),
    )

    val shiftModifier = ModifierKey("Shift", HidConstants.MOD_LEFT_SHIFT)

    val modifiers: List<ModifierKey> = listOf(
        ModifierKey("Ctrl", HidConstants.MOD_LEFT_CTRL),
        ModifierKey("Alt", HidConstants.MOD_LEFT_ALT),
        ModifierKey("Cmd", HidConstants.MOD_LEFT_GUI),
    )

    val spaceKey = Key("Space", HidKeyCode.SPACE, weight = 3f)

    val arrowKeys: List<Key> = listOf(
        Key("←", HidKeyCode.LEFT),
        Key("↓", HidKeyCode.DOWN),
        Key("↑", HidKeyCode.UP),
        Key("→", HidKeyCode.RIGHT),
    )
}
