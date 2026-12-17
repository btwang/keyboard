// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

/** mask: bit0=UP bit1=DOWN bit2=LEFT bit3=RIGHT（可组合）。 */
private fun dpadBit(x: Float, y: Float, w: Float, h: Float): Int {
    val minDim = min(w, h)
    val bar = minDim * 0.34f
    val armStart = (minDim - bar) / 2f
    val onCross = y in armStart..(armStart + bar) || x in armStart..(armStart + bar)
    if (!onCross) return 0
    val dx = x - w / 2f
    val dy = y - h / 2f
    if (sqrt(dx * dx + dy * dy) < minDim * 0.08f) return 0
    val half = minDim * 0.15f
    val horizontal = when {
        dx < -half -> 4
        dx > half -> 8
        else -> 0
    }
    val vertical = when {
        dy < -half -> 1
        dy > half -> 2
        else -> 0
    }
    if (horizontal != 0 && vertical != 0) return horizontal or vertical
    if (horizontal != 0) return horizontal
    if (vertical != 0) return vertical
    return if (abs(dx) > abs(dy)) {
        if (dx > 0) 8 else 4
    } else {
        if (dy > 0) 2 else 1
    }
}

/** mask → HID hat（0..7，中立 0xF）。 */
fun dpadMaskToHat(mask: Int): Int = when (mask and 0x0F) {
    0x01 -> 0
    0x09 -> 1
    0x08 -> 2
    0x0A -> 3
    0x02 -> 4
    0x06 -> 5
    0x04 -> 6
    0x05 -> 7
    else -> 0x0F
}

/**
 * 十字方向键（重构自旧版：GamepadDpad）。
 */
@Composable
fun Dpad(
    onMaskChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var active by remember { mutableIntStateOf(0) }
    val current by rememberUpdatedState(onMaskChange)
    val tiltX by animateFloatAsState(
        targetValue = when {
            active and 4 != 0 -> -6f
            active and 8 != 0 -> 6f
            else -> 0f
        },
        spring(stiffness = androidx.compose.animation.core.Spring.StiffnessHigh),
        label = "tiltX",
    )
    val tiltY by animateFloatAsState(
        targetValue = when {
            active and 1 != 0 -> -6f
            active and 2 != 0 -> 6f
            else -> 0f
        },
        spring(stiffness = androidx.compose.animation.core.Spring.StiffnessHigh),
        label = "tiltY",
    )

    Box(
        modifier = modifier
            .size(114.dp)
            .pointerInput(Unit) {
                try {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val pid = down.id
                    var bit = dpadBit(down.position.x, down.position.y, size.width.toFloat(), size.height.toFloat())
                    active = bit
                    current(bit)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pid }
                        if (change == null) continue
                        if (!change.pressed) {
                            active = 0
                            current(0)
                            break
                        }
                        val newBit = dpadBit(change.position.x, change.position.y, size.width.toFloat(), size.height.toFloat())
                        if (newBit != bit) {
                            bit = newBit
                            active = bit
                            current(bit)
                        }
                    }
                }
                } finally {
                    active = 0
                    current(0)
                }
            },
    ) {
        // 十字底座（plus 形）
        Canvas(modifier = Modifier.size(114.dp)) {
            val w = size.width
            val bar = w * 0.34f
            val start = (w - bar) / 2f
            val r = 10.dp.toPx()
            drawRoundBar(0f, start, w, start + bar, r, Color(0xFF1B1B1C))
            drawRoundBar(start, 0f, start + bar, w, r, Color(0xFF1B1B1C))
        }
        // 活动十字帽
        Box(
            modifier = Modifier
                .size(114.dp)
                .graphicsLayer {
                    rotationY = tiltX
                    rotationX = tiltY
                },
        ) {
            Canvas(modifier = Modifier.size(114.dp)) {
                val w = size.width
                val bar = w * 0.27f
                val start = (w - bar) / 2f
                val r = 8.dp.toPx()
                drawRoundBar(0f, start, w, start + bar, r, Color(0xFF3A3D42))
                drawRoundBar(start, 0f, start + bar, w, r, Color(0xFF3A3D42))
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRoundBar(
    left: Float, top: Float, right: Float, bottom: Float, radius: Float, color: Color,
) {
    drawRoundRect(
        color = color,
        topLeft = Offset(left, top),
        size = androidx.compose.ui.geometry.Size(right - left, bottom - top),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
    )
}
