// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object TouchpadGesturePolicy {
    const val TAP_TIMEOUT_MILLIS = 250L
    const val DOUBLE_TAP_TIMEOUT_MILLIS = 300L
    const val TAP_SLOP_DP = 12f

    fun isTap(durationMillis: Long, distanceSquaredPx: Float, tapSlopPx: Float): Boolean =
        durationMillis in 0 until TAP_TIMEOUT_MILLIS &&
            distanceSquaredPx <= tapSlopPx * tapSlopPx

    fun isSecondTap(elapsedSinceReleaseMillis: Long): Boolean =
        elapsedSinceReleaseMillis in 0..DOUBLE_TAP_TIMEOUT_MILLIS
}

/** 延迟点击 / 点按拖拽序列（移植 旧版）。 */
internal class TouchpadTapDragGesture(
    private val scope: CoroutineScope,
    private val sendButton: (Byte) -> Unit,
    private val vibrate: (Long) -> Unit,
) {
    companion object {
        const val SINGLE_CLICK_DELAY_MILLIS = 180L
        private const val CLICK_HOLD_MILLIS = 50L
        private const val SECOND_TAP_DISTANCE_SQUARED = 10_000f
    }

    private var pendingClick: Job? = null
    private var clickChain: Job? = null
    private var clickHolding = false
    private var lastReleaseTime: Long? = null
    private var lastX = 0f
    private var lastY = 0f
    var isArmed = false
        private set
    private var moved = false

    fun down(timeMillis: Long, x: Float, y: Float) {
        val release = lastReleaseTime
        val dx = x - lastX
        val dy = y - lastY
        val secondTap = release != null && TouchpadGesturePolicy.isSecondTap(timeMillis - release) &&
            dx * dx + dy * dy < SECOND_TAP_DISTANCE_SQUARED
        pendingClick?.cancel()
        pendingClick = null
        stopClick()
        lastReleaseTime = null
        if (release != null && !secondTap) click()
        isArmed = secondTap
        moved = false
        if (secondTap) vibrate(15)
    }

    fun queueClick(timeMillis: Long, x: Float, y: Float) {
        pendingClick?.cancel()
        lastReleaseTime = timeMillis
        lastX = x
        lastY = y
        pendingClick = scope.launch {
            delay(SINGLE_CLICK_DELAY_MILLIS)
            click()
            pendingClick = null
            lastReleaseTime = null
        }
    }

    /** 在移动报告前调用，保证 button-down 先于首个拖拽增量。 */
    fun move(): Boolean {
        if (!isArmed) return false
        if (!moved) {
            sendButton(1)
            moved = true
        }
        return true
    }

    fun release(): Boolean {
        if (!isArmed) return false
        if (moved) {
            sendButton(0)
            vibrate(15)
        } else {
            click()
            click()
            vibrate(20)
        }
        isArmed = false
        moved = false
        return true
    }

    fun cancel() {
        pendingClick?.cancel()
        pendingClick = null
        stopClick()
        lastReleaseTime = null
        if (moved) sendButton(0)
        isArmed = false
        moved = false
    }

    private fun stopClick() {
        val holding = clickHolding
        clickHolding = false
        clickChain?.cancel()
        clickChain = null
        if (holding) sendButton(0)
    }

    private fun click() {
        val previous = clickChain
        clickChain = scope.launch {
            previous?.join()
            try {
                clickHolding = true
                sendButton(1)
                delay(CLICK_HOLD_MILLIS)
            } finally {
                if (clickHolding) {
                    clickHolding = false
                    sendButton(0)
                }
            }
        }
    }
}
