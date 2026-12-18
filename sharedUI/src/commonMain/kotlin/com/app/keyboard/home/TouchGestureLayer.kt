// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.app.keyboard.hid.HidInputController
import kotlin.math.roundToInt

/** 120Hz 设备上一个触摸事件约 8ms，按此节流发送，位移在累加器里保留。 */
private const val TOUCHPAD_FLUSH_INTERVAL_MS = 8L
private const val THUMB_SIZE_DP = 28

/** 起点留给点击和底部按键区判断，当前位置留给滑动和双指滚动。 */
private data class TrackedPointer(
    val downAt: Long,
    val origin: Offset,
    val current: Offset,
)

@Composable
fun TouchGestureLayer(
    hid: HidInputController,
    sensitivity: Float,
    scrollSensitivity: Float,
    buttonMode: TrackpadButtonMode,
    showNumpadLed: Boolean,
    triggerVibration: (Long) -> Unit,
    externalButtons: Int = 0,
) {
    var lastActivePointerId by remember { mutableStateOf<PointerId?>(null) }
    var accumulatedX by remember { mutableFloatStateOf(0f) }
    var accumulatedY by remember { mutableFloatStateOf(0f) }
    var lastPointX by remember { mutableFloatStateOf(0f) }
    var lastPointY by remember { mutableFloatStateOf(0f) }

    var isTwoFingerActive by remember { mutableStateOf(false) }
    var lastTwoFingerY by remember { mutableFloatStateOf(0f) }
    var accumulatedScrollY by remember { mutableFloatStateOf(0f) }

    val pointerDownInfo = remember { mutableMapOf<PointerId, TrackedPointer>() }
    var maxPointersInTap by remember { mutableIntStateOf(0) }
    val gestureScope = rememberCoroutineScope()
    val currentVibration by rememberUpdatedState(triggerVibration)
    val externalButtonsState by rememberUpdatedState(externalButtons)
    var activeMouseButton by remember { mutableIntStateOf(0) }
    var syntheticButtons by remember { mutableIntStateOf(0) }

    fun report(btn: Int, x: Int = 0, y: Int = 0, w: Int = 0) {
        // 轻点的按下只有几十毫秒。这段时间里的滑动不能把这次点击清掉，底部键和媒体键也不清。
        val mask = (btn or activeMouseButton or syntheticButtons or externalButtonsState) and 0xFF
        hid.sendMouseReport(mask.toByte(), x, y, w)
    }

    fun releasePointer() {
        hid.sendMouseReport(0, 0, 0, 0)
    }

    fun flushAxis(send: (Int, Int) -> Unit) {
        while (true) {
            val sendX = accumulatedX.roundToInt().coerceIn(-127, 127)
            val sendY = accumulatedY.roundToInt().coerceIn(-127, 127)
            if (sendX == 0 && sendY == 0) return
            send(sendX, sendY)
            accumulatedX -= sendX
            accumulatedY -= sendY
        }
    }

    fun flushWheel(button: Int) {
        while (true) {
            val sendScroll = accumulatedScrollY.roundToInt().coerceIn(-127, 127)
            if (sendScroll == 0) return
            report(button, w = sendScroll)
            accumulatedScrollY -= sendScroll
        }
    }

    val tapDrag = remember(hid, sensitivity, scrollSensitivity, buttonMode, showNumpadLed) {
        TouchpadTapDragGesture(
            gestureScope,
            sendButton = { button ->
                syntheticButtons = button.toInt() and 0xFF
                report(0)
            },
            vibrate = { currentVibration(it) },
        )
    }

    var isTouchActive by remember { mutableStateOf(false) }
    var activeTouchPoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var touchCount by remember { mutableIntStateOf(0) }

    DisposableEffect(hid, tapDrag) {
        onDispose {
            syntheticButtons = 0
            tapDrag.cancel()
            releasePointer()
        }
    }

    val density = LocalDensity.current
    val thumbActiveAlpha by animateFloatAsState(
        targetValue = if (isTouchActive && !showNumpadLed) 0.85f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "thumbAlpha",
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (touchCount >= 2) 0.78f else (if (isTouchActive) 0.88f else 1.0f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "thumbScale",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(sensitivity, scrollSensitivity, buttonMode, showNumpadLed) {
                val tapSlopPx = with(density) { TouchpadGesturePolicy.TAP_SLOP_DP.dp.toPx() }
                var scrollTravel = 0f
                // 120Hz 屏幕每毫秒都有事件，按 8ms 节流：位移留在累加器里，链路不再被无谓帧塞满。
                var lastFlushUptime = 0L
                try {
                    awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val changes = event.changes

                                if (showNumpadLed) {
                                    isTouchActive = false
                                    touchCount = 0
                                    changes.forEach { it.consume() }
                                    continue
                                }

                                val releasingIds = changes.mapNotNull { change ->
                                    if (!change.pressed && change.previousPressed) change.id else null
                                }.toSet()

                                // 1. Down。先登记，再用还按着的手指计数。本帧的 changes 往往只有动过的那一根。
                                changes.forEach { change ->
                                    if (change.pressed && !change.previousPressed) {
                                        pointerDownInfo[change.id] = TrackedPointer(
                                            downAt = change.uptimeMillis,
                                            origin = change.position,
                                            current = change.position,
                                        )
                                        val inButtonZone = change.position.y > size.height * 0.82f
                                        if (pointerDownInfo.size == 1 && !inButtonZone) {
                                            tapDrag.down(change.uptimeMillis, change.position.x, change.position.y)
                                        } else {
                                            // 底部按键自己按下鼠标键。再走点击手势会补一发左键，把右键盖掉。
                                            tapDrag.cancel()
                                        }
                                    }
                                }

                                val activeIds = pointerDownInfo.keys.filter { it !in releasingIds }
                                val activeCount = activeIds.size
                                // 本帧往往只有一根手指的新坐标。先记下旧位置，再刷新，双指滚动用两者的差。
                                val prevPositions = activeIds.associateWith { pointerDownInfo[it]?.current }
                                changes.forEach { change ->
                                    if (change.pressed) {
                                        val old = pointerDownInfo[change.id]
                                        if (old != null) pointerDownInfo[change.id] = old.copy(current = change.position)
                                    }
                                }
                                if (activeCount != touchCount) {
                                    touchCount = activeCount
                                    isTouchActive = activeCount > 0
                                }
                                activeTouchPoints = activeIds.mapNotNull { pointerDownInfo[it]?.current }
                                if (activeCount > maxPointersInTap) maxPointersInTap = activeCount

                                if (activeCount == 1) {
                                    val leavingScroll = isTwoFingerActive
                                    isTwoFingerActive = false
                                    accumulatedScrollY = 0f
                                    if (leavingScroll) {
                                        // 这一帧经常只有抬起的那根手指。先作废旧基准，等剩下的手指下一帧再重新取样。
                                        lastActivePointerId = null
                                        accumulatedX = 0f
                                        accumulatedY = 0f
                                    }
                                    val pointer = changes.firstOrNull { it.id == activeIds[0] && it.pressed }
                                    if (pointer == null) {
                                        // 这一帧没有这根手指的新位置，不要改基准点，否则下一帧会跳。
                                    } else if (
                                        leavingScroll ||
                                        lastActivePointerId != pointer.id ||
                                        !pointer.previousPressed
                                    ) {
                                        // 双指滚动结束后，旧基准点还停在第二根手指按下之前，直接拿来算会把整段滚动变成光标跳动。
                                        lastActivePointerId = pointer.id
                                        accumulatedX = 0f
                                        accumulatedY = 0f
                                        lastPointX = pointer.position.x
                                        lastPointY = pointer.position.y
                                    } else {
                                        val origin = pointerDownInfo[pointer.id]?.origin
                                        val fromButton = origin != null && origin.y > size.height * 0.82f
                                        val travelX = if (origin == null) 0f else pointer.position.x - origin.x
                                        val travelY = if (origin == null) 0f else pointer.position.y - origin.y
                                        val holdingStill = fromButton &&
                                            travelX * travelX + travelY * travelY <= tapSlopPx * tapSlopPx
                                        if (!holdingStill) {
                                            accumulatedX += (pointer.position.x - lastPointX) * sensitivity
                                            accumulatedY += (pointer.position.y - lastPointY) * sensitivity
                                            val button = if (tapDrag.move()) 1 else activeMouseButton
                                            val nowUptime = changes.firstOrNull()?.uptimeMillis ?: 0L
                                            if (nowUptime - lastFlushUptime >= TOUCHPAD_FLUSH_INTERVAL_MS) {
                                                lastFlushUptime = nowUptime
                                                flushAxis { x, y -> report(button, x, y) }
                                            }
                                        }
                                        lastPointX = pointer.position.x
                                        lastPointY = pointer.position.y
                                    }

                                    if (pointer != null && !pointer.previousPressed) {
                                        val touchY = pointer.position.y
                                        val touchX = pointer.position.x
                                        val h = size.height
                                        val w = size.width
                                        if (touchY > h * 0.82f && !tapDrag.isArmed) {
                                            triggerVibration(25)
                                            val btnMask = when (buttonMode) {
                                                TrackpadButtonMode.TWO_BUTTONS ->
                                                    if (touchX < w / 2f) 1 else 2
                                                TrackpadButtonMode.THREE_BUTTONS -> when {
                                                    touchX < w * 0.35f -> 1
                                                    touchX < w * 0.65f -> 4
                                                    else -> 2
                                                }
                                                TrackpadButtonMode.CLICKPAD -> 1
                                            }
                                            activeMouseButton = btnMask
                                            report(btnMask)
                                        }
                                    }
                                } else if (activeCount == 2) {
                                    val prev = activeIds.mapNotNull { prevPositions[it] }
                                    val next = activeIds.mapNotNull { pointerDownInfo[it]?.current }
                                    if (prev.size == 2 && next.size == 2) {
                                        val prevAvg = (prev[0].y + prev[1].y) / 2f
                                        val nextAvg = (next[0].y + next[1].y) / 2f
                                        if (!isTwoFingerActive) {
                                            isTwoFingerActive = true
                                            accumulatedScrollY = 0f
                                            accumulatedX = 0f
                                            accumulatedY = 0f
                                            lastTwoFingerY = nextAvg
                                        } else {
                                            val deltaY = nextAvg - prevAvg
                                            scrollTravel += kotlin.math.abs(deltaY)
                                            accumulatedScrollY += deltaY * 0.06f * scrollSensitivity
                                            flushWheel(activeMouseButton)
                                            lastTwoFingerY = nextAvg
                                        }
                                    }
                                } else {
                                    isTwoFingerActive = false
                                    lastActivePointerId = null
                                    val button = if (tapDrag.move()) 1 else activeMouseButton
                                    flushAxis { x, y -> report(button, x, y) }
                                    flushWheel(activeMouseButton)
                                    accumulatedX = 0f
                                    accumulatedY = 0f
                                    accumulatedScrollY = 0f
                                }

                                // 3. Up
                                changes.forEach { change ->
                                    if (!change.pressed && change.previousPressed) {
                                        val downInfo = pointerDownInfo.remove(change.id)
                                        if (tapDrag.release()) {
                                            activeMouseButton = 0
                                            report(0)
                                        } else if (downInfo != null) {
                                            val h = size.height
                                            val startY = downInfo.origin.y
                                            if (startY > h * 0.82f) {
                                                activeMouseButton = 0
                                                report(0)
                                                triggerVibration(15)
                                            } else {
                                                val duration = change.uptimeMillis - downInfo.downAt
                                                val dx = change.position.x - downInfo.origin.x
                                                val dy = change.position.y - downInfo.origin.y
                                                val distanceSq = dx * dx + dy * dy
                                                val scrolled = scrollTravel > tapSlopPx
                                                if (!scrolled && TouchpadGesturePolicy.isTap(duration, distanceSq, tapSlopPx)) {
                                                    if (activeCount == 0) {
                                                        triggerVibration(20)
                                                        val clickButton = when {
                                                            maxPointersInTap >= 3 -> 4
                                                            maxPointersInTap == 2 -> 2
                                                            else -> 1
                                                        }
                                                        if (clickButton == 1) {
                                                            tapDrag.queueClick(change.uptimeMillis, change.position.x, change.position.y)
                                                        } else {
                                                            report(clickButton)
                                                            report(0)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (activeCount == 0) {
                                    maxPointersInTap = 0
                                    scrollTravel = 0f
                                }
                                if (pointerDownInfo.isEmpty()) {
                                    // 节流可能留下不足 8ms 的尾段位移，抬手时一次性发完。
                                    flushAxis { x, y -> report(activeMouseButton, x, y) }
                                    accumulatedScrollY = 0f
                                }
                                // 按下就吃掉这根手指，滑出触摸板仍能收到松开，避免鼠标键粘住。
                                changes.forEach { it.consume() }
                            }
                        }
                } finally {
                    tapDrag.cancel()
                    syntheticButtons = 0
                    releasePointer()
                    activeMouseButton = 0
                    pointerDownInfo.clear()
                    lastActivePointerId = null
                    maxPointersInTap = 0
                    accumulatedX = 0f
                    accumulatedY = 0f
                    accumulatedScrollY = 0f
                    isTwoFingerActive = false
                    isTouchActive = false
                    touchCount = 0
                    activeTouchPoints = emptyList()
                }
            }
    ) {
        // 底部按钮分区提示
        Box(modifier = Modifier.fillMaxSize()) {
            if (buttonMode != TrackpadButtonMode.CLICKPAD) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.18f)
                        .align(Alignment.BottomCenter),
                ) {
                    when (buttonMode) {
                        TrackpadButtonMode.TWO_BUTTONS -> {
                            Row(modifier = Modifier.fillMaxSize()) {
                                Box(Modifier.weight(1f).fillMaxHeight())
                                Box(Modifier.width(1.dp).fillMaxHeight().background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.15f)))
                                Box(Modifier.weight(1f).fillMaxHeight())
                            }
                        }
                        TrackpadButtonMode.THREE_BUTTONS -> {
                            Row(modifier = Modifier.fillMaxSize()) {
                                Box(Modifier.weight(0.35f).fillMaxHeight())
                                Box(Modifier.width(1.dp).fillMaxHeight().background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.15f)))
                                Box(Modifier.weight(0.3f).fillMaxHeight())
                                Box(Modifier.width(1.dp).fillMaxHeight().background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.15f)))
                                Box(Modifier.weight(0.35f).fillMaxHeight())
                            }
                        }
                        else -> {}
                    }
                }
            }
        }

        // 触摸点 thumb：放在 Canvas 里，位移只触发重绘，不再整层重组（120Hz 高刷屏关键）。
        Canvas(modifier = Modifier.fillMaxSize()) {
            val alpha = thumbActiveAlpha
            if (alpha <= 0.01f || showNumpadLed) return@Canvas
            val radius = with(density) { (THUMB_SIZE_DP.dp / 2).toPx() } * thumbScale
            val border = with(density) { 1.dp.toPx() }
            val dot = with(density) { 3.dp.toPx() }
            activeTouchPoints.forEach { point ->
                drawCircle(
                    brush = Brush.verticalGradient(
                        listOf(
                            androidx.compose.ui.graphics.Color(0xFF38383B),
                            androidx.compose.ui.graphics.Color(0xFF232325),
                        ),
                        startY = point.y - radius,
                        endY = point.y + radius,
                    ),
                    radius = radius,
                    center = point,
                    alpha = alpha,
                )
                drawCircle(
                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.12f * alpha),
                    radius = radius,
                    center = point,
                    style = Stroke(width = border),
                )
                drawCircle(
                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.25f * alpha),
                    radius = dot,
                    center = point,
                )
            }
        }
    }
}
