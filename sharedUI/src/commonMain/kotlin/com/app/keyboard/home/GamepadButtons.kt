// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 圆形面键（well + 彩色帽）。mappingId 即按钮位索引。 */
@Composable
fun FaceButton(
    label: String,
    color: Color,
    pressed: Boolean,
    modifier: Modifier = Modifier,
) {
    val pressOffset by animateFloatAsState(if (pressed) 0.6f else 0f, tween(65), label = "off")
    val scale by animateFloatAsState(if (pressed) 0.985f else 1f, tween(65), label = "scale")
    Box(
        modifier = modifier.size(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        // well
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Color(0xFF1B1B1C)),
        )
        // cap
        Box(
            modifier = Modifier
                .size(45.dp)
                .offset(y = pressOffset.dp)
                .graphicsLayerScale2(scale)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF333336).let { if (pressed) it.darker2() else it.lighter2() },
                            Color(0xFF2A2A2D),
                        ),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                color = color,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
            )
        }
    }
}

/** 圆角小按钮（bumper/trigger/center）。 */
@Composable
fun PadButton(
    label: String,
    mappingId: Int,
    onPress: (Int) -> Unit,
    onRelease: (Int) -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Color(0xFF3A3D42),
    labelColor: Color = Color.White,
    fontSize: Int = 10,
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (pressed) accent.darker2() else accent)
            .pointerInput(mappingId) {
                var owner: PointerId? = null
                try {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            event.changes.forEach { change ->
                                if (change.id == owner) {
                                    if (!change.pressed) {
                                        owner = null
                                        pressed = false
                                        onRelease(mappingId)
                                    }
                                    change.consume()
                                } else if (owner == null && change.pressed && !change.previousPressed) {
                                    owner = change.id
                                    pressed = true
                                    onPress(mappingId)
                                    change.consume()
                                }
                            }
                        }
                    }
                } finally {
                    if (owner != null || pressed) {
                        owner = null
                        pressed = false
                        onRelease(mappingId)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = labelColor, fontSize = fontSize.sp, fontWeight = FontWeight.Bold)
    }
}

private fun Modifier.graphicsLayerScale2(s: Float): Modifier =
    this.graphicsLayer {
        scaleX = s
        scaleY = s
    }

private fun Color.darker2(): Color = copy(
    red = red * 0.8f, green = green * 0.8f, blue = blue * 0.8f,
)

private fun Color.lighter2(): Color = copy(
    red = red * 1.06f, green = green * 1.06f, blue = blue * 1.06f,
)
