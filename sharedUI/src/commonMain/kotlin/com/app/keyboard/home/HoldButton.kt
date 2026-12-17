// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 通用按住按钮（重构自旧版：RemoteHoldButton）。
 */
@Composable
fun HoldButton(
    label: String,
    icon: ImageVector?,
    modifier: Modifier,
    fillHeight: Boolean = false,
    showLabel: Boolean = true,
    contentRotation: Float = 0f,
    cornerRadius: Dp = 16.dp,
    showBorder: Boolean = true,
    containerColor: Color? = null,
    contentColor: Color? = null,
    onPressFeedback: () -> Unit = {},
    onPressedChange: (Boolean) -> Unit,
    reportSemantics: Boolean = true,
) {
    val currentHandler by rememberUpdatedState(onPressedChange)
    val currentFeedback by rememberUpdatedState(onPressFeedback)
    val resolvedContainer = containerColor ?: MaterialTheme.colorScheme.secondaryContainer
    val resolvedContent = contentColor ?: MaterialTheme.colorScheme.onSecondaryContainer
    var isPressed by remember { mutableStateOf(false) }
    val animatedColor by animateColorAsState(
        targetValue = if (isPressed) lerp(resolvedContainer, resolvedContent, 0.16f) else resolvedContainer,
        animationSpec = tween(60),
        label = "holdButtonColor",
    )
    Column(
        modifier = modifier
            .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(cornerRadius))
            .background(animatedColor)
            .pointerInput(Unit) {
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
                                        currentHandler(false)
                                    }
                                    change.consume()
                                } else if (owner == null && change.pressed && !change.previousPressed) {
                                    owner = change.id
                                    isPressed = true
                                    currentFeedback()
                                    currentHandler(true)
                                    change.consume()
                                }
                            }
                        }
                    }
                } finally {
                    if (owner != null || isPressed) {
                        owner = null
                        isPressed = false
                        currentHandler(false)
                    }
                }
            }
            .then(
                if (reportSemantics) {
                    Modifier.semantics(mergeDescendants = true) { contentDescription = label }
                } else {
                    Modifier
                },
            ),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (icon != null) {
            Icon(
                icon,
                null,
                tint = resolvedContent,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = contentRotation },
            )
        }
        if (showLabel) {
            Text(
                label,
                modifier = Modifier.graphicsLayer { rotationZ = contentRotation },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = resolvedContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
