// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.app.keyboard.hid.HidInputController
import com.app.keyboard.keyboard.KeyCap
import com.app.keyboard.keyboard.KeyboardThemeDefinition

@Composable
fun TouchpadModifierRail(
    modifier: Modifier,
    rightHandKeys: Boolean,
    hidController: HidInputController,
    theme: KeyboardThemeDefinition,
    triggerVibration: (Long) -> Unit,
) {
    val keys = if (rightHandKeys) {
        listOf("Ctrl" to 0xE4, "Shift" to 0xE5, "Alt" to 0xE6, "Meta" to 0xE7)
    } else {
        listOf("Ctrl" to 0xE0, "Shift" to 0xE1, "Alt" to 0xE2, "Meta" to 0xE3)
    }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
    ) {
        keys.forEach { (label, keyCode) ->
            MechanicalModifierKey(
                label = label,
                keyCode = keyCode,
                style = if (label == "Meta") theme.accentStyle else theme.modifierStyle,
                hidController = hidController,
                triggerVibration = triggerVibration,
            )
        }
    }
}

@Composable
private fun MechanicalModifierKey(
    label: String,
    keyCode: Int,
    style: com.app.keyboard.keyboard.KeyboardKeyStyle,
    hidController: HidInputController,
    triggerVibration: (Long) -> Unit,
) {
    var isPressed by remember { mutableStateOf(false) }
    val held = remember(keyCode) { booleanArrayOf(false) }
    val bit = modifierBit(keyCode)
    DisposableEffect(hidController, keyCode) {
        onDispose {
            if (held[0]) hidController.onModifierUp(bit)
        }
    }
    KeyCap(
        legend = label,
        shiftedLegend = "",
        width = 68.dp,
        height = 68.dp,
        isPressed = isPressed,
        keyBgColor = Color(style.backgroundArgb),
        legendColor = Color(style.legendArgb),
        legendScale = style.legendScale,
        baseUnitWidth = 68.dp,
        modifier = Modifier.pointerInput(keyCode) {
            var owner: PointerId? = null
            try {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { change ->
                            if (change.id == owner) {
                                if (!change.pressed) {
                                    owner = null
                                    hidController.onModifierUp(bit)
                                    held[0] = false
                                    isPressed = false
                                }
                                change.consume()
                            } else if (owner == null && change.pressed && !change.previousPressed) {
                                owner = change.id
                                isPressed = true
                                held[0] = true
                                triggerVibration(12)
                                hidController.onModifierDown(bit)
                                change.consume()
                            }
                        }
                    }
                }
            } finally {
                if (owner != null || held[0]) {
                    owner = null
                    if (held[0]) hidController.onModifierUp(bit)
                    held[0] = false
                    isPressed = false
                }
            }
        },
    )
}

private fun modifierBit(usage: Int): Byte = when (usage) {
    0xE0 -> 0x01
    0xE1 -> 0x02
    0xE2 -> 0x04
    0xE3 -> 0x08
    0xE4 -> 0x10
    0xE5 -> 0x20
    0xE6 -> 0x40
    0xE7 -> 0x80.toByte()
    else -> 0
}
