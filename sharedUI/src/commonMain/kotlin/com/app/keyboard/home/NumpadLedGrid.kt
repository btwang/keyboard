// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun NumpadLedGrid(onKeyPress: (Int, Int, Boolean) -> Unit) {
    // 第三参数是左 Shift 位。* + % 必须带 Shift，否则主键盘会打出 8 = 5。
    val getKey: (String) -> Pair<Int, Int> = { char ->
        when (char) {
            "1" -> 0x1E to 0
            "2" -> 0x1F to 0
            "3" -> 0x20 to 0
            "4" -> 0x21 to 0
            "5" -> 0x22 to 0
            "6" -> 0x23 to 0
            "7" -> 0x24 to 0
            "8" -> 0x25 to 0
            "9" -> 0x26 to 0
            "0" -> 0x27 to 0
            "." -> 0x37 to 0
            "/" -> 0x38 to 0
            "*" -> 0x25 to 0x02
            "-" -> 0x2D to 0
            "+" -> 0x2E to 0x02
            "⌫" -> 0x2A to 0
            "Enter" -> 0x28 to 0
            "%" -> 0x22 to 0x02
            "=" -> 0x2E to 0
            else -> 0x2C to 0
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp, vertical = 8.dp),
        ) {
            val cols = listOf(
                listOf("7", "4", "1", "0"),
                listOf("8", "5", "2", "."),
                listOf("9", "6", "3", "%"),
                listOf("/", "*", "-", "+"),
            )

            cols.forEach { col ->
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    col.forEach { char ->
                        val (code, shift) = getKey(char)
                        NumpadCell(char, Modifier.weight(1f), code, shift, onKeyPress)
                    }
                }
            }

            // 第 5 列：Backspace / Enter / =
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                val keys5th = listOf("⌫" to 2f, "Enter" to 1f, "=" to 1f)
                keys5th.forEach { (char, weight) ->
                    val (code, shift) = getKey(char)
                    NumpadCell(char, Modifier.weight(weight), code, shift, onKeyPress)
                }
            }
        }

        val lineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp, vertical = 8.dp),
        ) {
            val strokeWidth = 1.dp.toPx()
            for (i in 1..4) {
                val x = size.width * (i / 5f)
                drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth)
            }
            for (i in 1..3) {
                val y = size.height * (i / 4f)
                val endX = if (i == 1) size.width * (4f / 5f) else size.width
                drawLine(lineColor, Offset(0f, y), Offset(endX, y), strokeWidth)
            }
        }
    }
}

@Composable
private fun NumpadCell(
    char: String,
    cellModifier: Modifier,
    keyCode: Int,
    shiftBit: Int,
    onKeyPress: (Int, Int, Boolean) -> Unit,
) {
    var isPressed by remember { mutableStateOf(false) }
    val animatedAlpha by animateFloatAsState(
        targetValue = if (isPressed) 0.2f else 0.0f,
        animationSpec = tween(durationMillis = if (isPressed) 50 else 150),
        label = "fill_anim",
    )
    Box(
        modifier = cellModifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = animatedAlpha))
            .pointerInput(char) {
                var owner: PointerId? = null
                try {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            event.changes.forEach { change ->
                                if (change.id == owner) {
                                    if (!change.pressed) {
                                        owner = null
                                        isPressed = false
                                        onKeyPress(keyCode, shiftBit, false)
                                    }
                                    change.consume()
                                } else if (owner == null && change.pressed && !change.previousPressed) {
                                    owner = change.id
                                    isPressed = true
                                    onKeyPress(keyCode, shiftBit, true)
                                    change.consume()
                                }
                            }
                        }
                    }
                } finally {
                    if (owner != null || isPressed) {
                        owner = null
                        isPressed = false
                        onKeyPress(keyCode, shiftBit, false)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = char,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            fontSize = if (char == "Enter") 12.sp else 16.sp,
            fontWeight = FontWeight.Light,
            fontFamily = FontFamily.SansSerif,
        )
    }
}
