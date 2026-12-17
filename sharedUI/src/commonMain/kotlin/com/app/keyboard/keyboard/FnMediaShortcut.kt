// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.keyboard

enum class ConsumerControl(val code: Int) {
    MUTE(0xE2),
    VOLUME_DOWN(0xEA),
    VOLUME_UP(0xE9),
    PREVIOUS_TRACK(0xB6),
    PLAY_PAUSE(0xCD),
    NEXT_TRACK(0xB5),
    BRIGHTNESS_DOWN(0x70),
    BRIGHTNESS_UP(0x6F),
    SLEEP(0x32),
}

fun consumerControlForFnKey(keyCode: Int): ConsumerControl? = when (keyCode) {
    KeyboardLayouts.KEY_F1 -> ConsumerControl.MUTE
    KeyboardLayouts.KEY_F2 -> ConsumerControl.VOLUME_DOWN
    KeyboardLayouts.KEY_F3 -> ConsumerControl.VOLUME_UP
    KeyboardLayouts.KEY_F4 -> ConsumerControl.PREVIOUS_TRACK
    KeyboardLayouts.KEY_F5 -> ConsumerControl.PLAY_PAUSE
    KeyboardLayouts.KEY_F6 -> ConsumerControl.NEXT_TRACK
    KeyboardLayouts.KEY_F7 -> ConsumerControl.BRIGHTNESS_DOWN
    KeyboardLayouts.KEY_F8 -> ConsumerControl.BRIGHTNESS_UP
    KeyboardLayouts.KEY_F12 -> ConsumerControl.SLEEP
    else -> null
}

fun fnLegendForKey(keyCode: Int): String? = when (consumerControlForFnKey(keyCode)) {
    ConsumerControl.MUTE -> "Mute"
    ConsumerControl.VOLUME_DOWN -> "Vol −"
    ConsumerControl.VOLUME_UP -> "Vol +"
    ConsumerControl.PREVIOUS_TRACK -> "Prev"
    ConsumerControl.PLAY_PAUSE -> "Play"
    ConsumerControl.NEXT_TRACK -> "Next"
    ConsumerControl.BRIGHTNESS_DOWN -> "Dim"
    ConsumerControl.BRIGHTNESS_UP -> "Bright"
    ConsumerControl.SLEEP -> "Sleep"
    null -> null
}
