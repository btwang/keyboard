// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection

@Suppress("UnusedBoxWithConstraintsScope")
@Composable
fun KeyboardView(
    geometry: KeyboardGeometry,
    theme: KeyboardThemeDefinition,
    characterLayout: KeyboardCharacterLayout = KeyboardCharacterLayout.US_QWERTY,
    activePressedKeys: List<Int>,
    isConnected: Boolean = false,
    isCapsLockActive: Boolean,
    isNumLockActive: Boolean,
    isScrollLockActive: Boolean,
    isFnActive: Boolean = false,
    isShiftHeld: Boolean = false,
    keySensitivity: Float = 0f,
    selectedStyleId: String? = null,
    onKeySelected: ((KeyLayoutInfo) -> Unit)? = null,
    onKeyPressChange: (Int, Boolean) -> Unit,
    onMouseMove: ((Float, Float) -> Unit)? = null,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val keyboardRows = KeyboardLayouts.getLayout(geometry, characterLayout)
            val allKeys = keyboardRows.flatten()

        val totalLayoutWidthInUnits = allKeys.maxOfOrNull { it.x + it.widthRatio } ?: 15.0f
        val totalLayoutHeightInUnits = allKeys.maxOfOrNull { it.y + it.heightRatio } ?: 5.0f

        val platePadding = 6.dp
        val outerBoxPadding = 6.dp

        // Adjust constraints perfectly to take up absolutely maximum available space without dead zones
        val usableWidthDp = maxWidth - (outerBoxPadding * 2) - (platePadding * 2)
        val usableHeightDp = maxHeight - (outerBoxPadding * 2) - (platePadding * 2)

        val widthBasedUnit = usableWidthDp / totalLayoutWidthInUnits
        val heightBasedUnit = usableHeightDp / totalLayoutHeightInUnits
        val baseUnitWidth = minOf(widthBasedUnit, heightBasedUnit)

        val plateWidth = baseUnitWidth * totalLayoutWidthInUnits
        val plateHeight = baseUnitWidth * totalLayoutHeightInUnits
        val heldKeys = remember { mutableStateListOf<Int>() }

        // Keyboard Case plate well holding absolutely-positioned keycaps (guarantees perfect grid alignments)
        Box(
            modifier = Modifier
                .width(plateWidth + (platePadding * 2))
                .height(plateHeight + (platePadding * 2))
                .shadow(
                    elevation = 4.dp,
                    shape = RoundedCornerShape(10.dp),
                    spotColor = Color.Black.copy(alpha = 0.5f),
                    ambientColor = Color.Black
                )
                .background(Color(theme.plateArgb), RoundedCornerShape(10.dp))
                .border(1.5.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
                .padding(platePadding)
                .pointerInput(baseUnitWidth, allKeys, onKeySelected, keySensitivity, onMouseMove) {
                        val currentPointers = mutableMapOf<Long, List<Int>>()
                        try {
                        awaitPointerEventScope {
                            if (onKeySelected != null) {
                                var pointerWasDown = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressedChange = event.changes.firstOrNull { it.pressed }
                                    if (pressedChange != null && !pointerWasDown) {
                                        val pos = pressedChange.position
                                        allKeys.lastOrNull { key ->
                                            val keyLeft = baseUnitWidth.toPx() * key.x
                                            val keyRight = keyLeft + baseUnitWidth.toPx() * key.widthRatio
                                            val keyTop = baseUnitWidth.toPx() * key.y
                                            val keyBottom = keyTop + baseUnitWidth.toPx() * key.heightRatio
                                            pos.x in keyLeft..keyRight && pos.y in keyTop..keyBottom
                                        }?.let(onKeySelected)
                                    }
                                    pointerWasDown = pressedChange != null
                                    event.changes.forEach { it.consume() }
                                }
                            }

                            // 滑动转鼠标：每个指针的起点、上一帧位置、是否已进入鼠标模式
                            val dragStartX = mutableMapOf<Long, Float>()
                            val dragStartY = mutableMapOf<Long, Float>()
                            val dragLastX = mutableMapOf<Long, Float>()
                            val dragLastY = mutableMapOf<Long, Float>()
                            val dragIsMouse = mutableSetOf<Long>()
                            val dragPending = mutableMapOf<Long, List<Int>>()
                            val dragCommitted = mutableSetOf<Long>()
                            // 需要「按下即生效、抬手才松开」的长按键：鼠标左右键 ML/MR、Fn
                            val dragHold = mutableSetOf<Long>()
                            val HOLD_KEY_CODES = setOf(
                                KeyboardLayouts.KEY_MOUSE_LEFT,
                                KeyboardLayouts.KEY_MOUSE_RIGHT,
                                KeyboardLayouts.KEY_FN,
                            )
                            val dragDownMark = mutableMapOf<Long, kotlin.time.TimeMark>()
                            val timeSource = kotlin.time.TimeSource.Monotonic
                            val DRAG_THRESHOLD_PX = 10f
                            val AUTO_COMMIT_MS = 80L

                            while (true) {
                                val event = awaitPointerEvent()
                                val eventChanges = event.changes
                                val unitPx = baseUnitWidth.toPx()
                                val touchRadius = keySensitivity.dp.toPx()

                                val newPointerStates = mutableMapOf<Long, List<Int>>()

                                eventChanges.forEach { change ->
                                    val pid = change.id.value
                                    if (change.pressed) {
                                        val pos = change.position
                                        val intersectedKeys = allKeys.filter { key ->
                                            val keyLeft = unitPx * key.x
                                            val keyRight = keyLeft + unitPx * key.widthRatio
                                            val keyTop = unitPx * key.y
                                            val keyBottom = keyTop + unitPx * key.heightRatio
                                            val closestX = pos.x.coerceIn(keyLeft, keyRight)
                                            val closestY = pos.y.coerceIn(keyTop, keyBottom)
                                            val dx = pos.x - closestX
                                            val dy = pos.y - closestY
                                            (dx * dx + dy * dy) <= (touchRadius * touchRadius)
                                        }.map { it.keyCode }

                                        // --- 滑动即鼠标 ---
                                        if (onMouseMove != null) {
                                            if (!change.previousPressed) {
                                                dragStartX[pid] = pos.x
                                                dragStartY[pid] = pos.y
                                                dragLastX[pid] = pos.x
                                                dragLastY[pid] = pos.y
                                                dragDownMark[pid] = timeSource.markNow()
                                                dragPending[pid] = intersectedKeys
                                                if (intersectedKeys.any { it in 0xE0..0xE7 }) {
                                                    dragCommitted.add(pid)
                                                }
                                                // 长按键一按下就提交，不等抬手，这样才能按住不放
                                                if (intersectedKeys.any { it in HOLD_KEY_CODES }) {
                                                    dragCommitted.add(pid)
                                                    dragHold.add(pid)
                                                }
                                            } else {
                                                val startX = dragStartX[pid] ?: pos.x
                                                val startY = dragStartY[pid] ?: pos.y
                                                val totalDx = pos.x - startX
                                                val totalDy = pos.y - startY
                                                if (dragHold.contains(pid)) {
                                                    // 按住鼠标键 / Fn 时移动：照常发位移，但键不释放，实现「按住拖拽」
                                                    val lastX = dragLastX[pid] ?: pos.x
                                                    val lastY = dragLastY[pid] ?: pos.y
                                                    val moveDx = pos.x - lastX
                                                    val moveDy = pos.y - lastY
                                                    if (kotlin.math.abs(moveDx) + kotlin.math.abs(moveDy) > 1f) {
                                                        onMouseMove.invoke(moveDx, moveDy)
                                                        dragLastX[pid] = pos.x
                                                        dragLastY[pid] = pos.y
                                                    }
                                                } else if (dragIsMouse.contains(pid)) {
                                                    val lastX = dragLastX[pid] ?: pos.x
                                                    val lastY = dragLastY[pid] ?: pos.y
                                                    onMouseMove.invoke(pos.x - lastX, pos.y - lastY)
                                                    dragLastX[pid] = pos.x
                                                    dragLastY[pid] = pos.y
                                                } else if (!dragCommitted.contains(pid) &&
                                                    kotlin.math.abs(totalDx) + kotlin.math.abs(totalDy) > DRAG_THRESHOLD_PX) {
                                                    dragIsMouse.add(pid)
                                                    dragPending.remove(pid)
                                                    dragCommitted.remove(pid)
                                                    dragDownMark.remove(pid)
                                                    currentPointers.remove(pid)?.forEach { onKeyPressChange(it, false) }
                                                } else if (dragCommitted.contains(pid) &&
                                                    !dragHold.contains(pid) &&
                                                    kotlin.math.abs(totalDx) + kotlin.math.abs(totalDy) > 20f &&
                                                    (dragPending[pid] ?: emptyList()).none { it in 0xE0..0xE7 }) {
                                                    dragIsMouse.add(pid)
                                                    dragPending.remove(pid)
                                                    dragCommitted.remove(pid)
                                                    dragDownMark.remove(pid)
                                                    currentPointers.remove(pid)?.forEach { onKeyPressChange(it, false) }
                                                } else if (!dragCommitted.contains(pid) &&
                                                    (dragDownMark[pid]?.elapsedNow()?.inWholeMilliseconds ?: 0L) > AUTO_COMMIT_MS &&
                                                    (dragPending[pid] ?: emptyList()).any { it in 0xE0..0xE7 }) {
                                                    dragCommitted.add(pid)
                                                }
                                            }
                                        }

                                        newPointerStates[pid] = when {
                                            dragHold.contains(pid) -> dragPending[pid] ?: emptyList()
                                            dragIsMouse.contains(pid) -> emptyList()
                                            onMouseMove == null -> intersectedKeys
                                            dragCommitted.contains(pid) -> intersectedKeys
                                            else -> emptyList()
                                        }
                                        change.consume()
                                    } else {
                                        if (onMouseMove != null && !dragCommitted.contains(pid) && !dragIsMouse.contains(pid)) {
                                            dragPending[pid]?.forEach {
                                                onKeyPressChange(it, true)
                                                onKeyPressChange(it, false)
                                            }
                                        }
                                        if (dragCommitted.contains(pid)) {
                                            dragPending[pid]?.forEach { onKeyPressChange(it, false) }
                                        }
                                        dragStartX.remove(pid)
                                        dragStartY.remove(pid)
                                        dragLastX.remove(pid)
                                        dragLastY.remove(pid)
                                        dragIsMouse.remove(pid)
                                        dragHold.remove(pid)
                                        dragPending.remove(pid)
                                        dragCommitted.remove(pid)
                                        dragDownMark.remove(pid)
                                        currentPointers.remove(pid)
                                        change.consume()
                                    }
                                }

                                // 检查所有挂起指针：按住不动超时的提交（即使本帧无事件）
                                dragPending.keys.forEach { pid ->
                                    if (!dragCommitted.contains(pid) && !dragIsMouse.contains(pid)) {
                                        val elapsed = dragDownMark[pid]?.elapsedNow()?.inWholeMilliseconds ?: 0L
                                        if (elapsed > AUTO_COMMIT_MS) {
                                            val keys = dragPending[pid] ?: emptyList()
                                            if (keys.any { it in 0xE0..0xE7 }) {
                                                dragCommitted.add(pid)
                                                newPointerStates[pid] = keys
                                            }
                                        }
                                    }
                                }

                                // 已经提交的静止指针也要保留在 newPointerStates 里，否则会被误释放
                                dragCommitted.forEach { pid ->
                                    if (!newPointerStates.containsKey(pid) && !dragIsMouse.contains(pid)) {
                                        newPointerStates[pid] = dragPending[pid] ?: emptyList()
                                    }
                                }

                                // 对比前后帧，发出按下/松开事件
                                val previouslyPressed = currentPointers.values.flatten().toSet()
                                val nowPressed = newPointerStates.values.flatten().toSet()
                                if (previouslyPressed != nowPressed) {
                                    (previouslyPressed - nowPressed).forEach { onKeyPressChange(it, false) }
                                    (nowPressed - previouslyPressed).forEach { onKeyPressChange(it, true) }
                                    heldKeys.clear()
                                    heldKeys.addAll(nowPressed)
                                }
                                currentPointers.putAll(newPointerStates)
                            }
                        }
                        } finally {
                            val stuck = currentPointers.values.flatten().toSet()
                            currentPointers.clear()
                            stuck.forEach { onKeyPressChange(it, false) }
                            heldKeys.clear()
                        }
                    }
            ) {
                allKeys.forEach { key ->
                    val keyX = key.x
                    val keyY = key.y

                    val keyWidth = baseUnitWidth * key.widthRatio
                    val keyHeight = baseUnitWidth * key.heightRatio

                    val keyStyle = theme.styleFor(key)
                    val keyColor = Color(keyStyle.backgroundArgb)
                    val legendColor = Color(keyStyle.legendArgb)

                    val isPressed = activePressedKeys.contains(key.keyCode)

                    val isShiftActive = activePressedKeys.contains(0xE1) || activePressedKeys.contains(0xE5)
                    val isUppercase = isCapsLockActive xor isShiftActive
                    val isAlphabetic = key.legend.length == 1 && key.legend[0].isLetter()
                    val baseDisplayLegend = if (isAlphabetic) {
                        if (isUppercase) key.legend.uppercase() else key.legend.lowercase()
                    } else {
                        key.legend
                    }
                    val fnLegend = if (isFnActive) fnLegendForKey(key.keyCode) else null
                    val displayLegend = fnLegend ?: baseDisplayLegend
                    val displayShiftedLegend = if (fnLegend == null) key.shiftedLegend else ""

                    val isIndicatorActive = when (key.keyCode) {
                        0x39 -> isCapsLockActive
                        0x53 -> isNumLockActive
                        0x47 -> isScrollLockActive
                        else -> false
                    }

                    val finalGlowColor = if (isIndicatorActive) {
                        Color(theme.accentStyle.backgroundArgb).copy(alpha = 0.25f)
                    } else {
                        null
                    }

                    KeyCap(
                        legend = displayLegend,
                        shiftedLegend = displayShiftedLegend,
                        width = keyWidth,
                        height = keyHeight,
                        isPressed = isPressed,
                        keyBgColor = keyColor,
                        legendColor = legendColor,
                        legendScale = keyStyle.legendScale,
                        isSelected = selectedStyleId == key.styleId,
                        baseUnitWidth = baseUnitWidth,
                        modifier = Modifier
                            .offset(
                                x = baseUnitWidth * keyX,
                                y = baseUnitWidth * keyY
                            ),
                        glowColor = finalGlowColor
                    )
                }
            }
        }
    }
}

/**
 * 落在键帽里就只算这一颗，避免边缘被中心更近的邻键抢走。
 * 落在缝里时，才用半径去够最近的键。半径为 0 则缝里不触发。
 */
private fun nearestKey(
    keys: List<KeyLayoutInfo>,
    unitPx: Float,
    x: Float,
    y: Float,
    radiusPx: Float,
): Int? {
    var insideCode: Int? = null
    var insideDistance = Float.POSITIVE_INFINITY
    var gapCode: Int? = null
    var gapDistance = Float.POSITIVE_INFINITY
    for (key in keys) {
        val left = unitPx * key.x
        val right = left + unitPx * key.widthRatio
        val top = unitPx * key.y
        val bottom = top + unitPx * key.heightRatio
        val cx = (left + right) / 2f
        val cy = (top + bottom) / 2f
        val centerDistance = (x - cx) * (x - cx) + (y - cy) * (y - cy)
        if (x in left..right && y in top..bottom) {
            if (centerDistance < insideDistance) {
                insideDistance = centerDistance
                insideCode = key.keyCode
            }
            continue
        }
        val dx = x - x.coerceIn(left, right)
        val dy = y - y.coerceIn(top, bottom)
        if (dx * dx + dy * dy > radiusPx * radiusPx) continue
        if (centerDistance < gapDistance) {
            gapDistance = centerDistance
            gapCode = key.keyCode
        }
    }
    return insideCode ?: gapCode
}
