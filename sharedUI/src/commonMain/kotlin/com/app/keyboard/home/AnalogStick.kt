// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * 模拟摇杆（重构自旧版：GamepadAnalogStick）。
 * 输出归一化 -1..1；点击触发 onStickClick。
 */
@Composable
fun AnalogStick(
    label: String,
    onMove: (Float, Float) -> Unit,
    onStickClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPressed: () -> Boolean = { false },
) {
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    val currentOnMove by rememberUpdatedState(onMove)
    val currentOnClick by rememberUpdatedState(onStickClick)
    val pressed = isPressed()
    val capScale by animateFloatAsState(
        if (pressed) 0.9f else 1f,
        spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMedium),
        label = "capScale",
    )

    Box(
        modifier = modifier
            .size(108.dp)
            .pointerInput(Unit) {
                val centerPx = size.width / 2f
                val maxInput = 32.dp.toPx()
                val maxVisual = 22.dp.toPx()
                val tapSlop = 8.dp.toPx()
                try {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val pointerId = down.id
                        var dragging = false
                        fun update(pos: Offset) {
                            val dx = pos.x - centerPx
                            val dy = pos.y - centerPx
                            val dist = sqrt(dx * dx + dy * dy)
                            if (dist == 0f) {
                                offsetX = 0f
                                offsetY = 0f
                                currentOnMove(0f, 0f)
                            } else {
                                val norm = (dist / maxInput).coerceIn(0f, 1f)
                                currentOnMove((dx / dist) * norm, (dy / dist) * norm)
                                val visual = dist.coerceAtMost(maxVisual)
                                offsetX = (dx / dist) * visual
                                offsetY = (dy / dist) * visual
                            }
                        }
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId }
                            if (change == null) continue
                            if (!change.pressed) {
                                if (!dragging) currentOnClick()
                                offsetX = 0f
                                offsetY = 0f
                                currentOnMove(0f, 0f)
                                break
                            }
                            val travel = sqrt(
                                (change.position.x - down.position.x).let { it * it } +
                                    (change.position.y - down.position.y).let { it * it },
                            )
                            if (!dragging) {
                                if (travel < tapSlop) continue
                                dragging = true
                            }
                            update(change.position)
                        }
                    }
                } finally {
                    offsetX = 0f
                    offsetY = 0f
                    currentOnMove(0f, 0f)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // 底座
        Box(
            modifier = Modifier
                .size(90.dp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF141416), Color(0xFF222224))),
                ),
        )
        Canvas(modifier = Modifier.size(90.dp)) {
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = size.minDimension / 2f - 2.dp.toPx(),
            )
        }

        // 帽
        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .size(46.dp)
                .graphicsLayer {
                    scaleX = capScale
                    scaleY = capScale
                }
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF3B3B3E), Color(0xFF1B1B1C)),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 14.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            )
        }
    }
}
