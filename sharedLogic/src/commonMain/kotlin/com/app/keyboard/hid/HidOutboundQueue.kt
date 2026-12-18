// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.hid

private const val GAMEPAD_REPORT_SIZE = 14
private const val MAX_QUEUED_REPORTS = 32

/**
 * 键盘和鼠标分开排。
 *
 * 键盘报告是完整状态（当前按下的键），按下和松开都必须各自送到主机。
 * 鼠标只累加位移。静止帧由调用方在一段移动真正结束后再取，避免插在滑动中间把速度砍掉。
 */
class HidOutboundQueue {
    private val priority = ArrayDeque<ByteArray>()
    private val keyboard = ArrayDeque<ByteArray>()
    private val staged = ArrayDeque<ByteArray>()

    private var accDx = 0
    private var accDy = 0
    private var accWheel = 0
    private var buttons = 0
    private var mouseDirty = false
    private var needsSettle = false

    /** 诊断统计：只做自增，热路径开销可忽略。 */
    class Stats {
        var keyboardFrames: Int = 0
        var mouseFrames: Int = 0
        var wheelFrames: Int = 0
        var gamepadFrames: Int = 0
        var clamps: Int = 0
        var dropped: Int = 0
    }

    val stats = Stats()

    /** 当前积压的帧数（含累加器里的未拆分位移）。 */
    fun pendingCount(): Int =
        priority.size + keyboard.size + staged.size + if (mouseDirty) 1 else 0

    fun offer(frame: ByteArray) {
        when (frame.size) {
            HidConstants.MOUSE_REPORT_SIZE -> {
                stats.mouseFrames++
                if (frame[3].toInt() != 0) stats.wheelFrames++
                offerMouse(frame)
            }
            GAMEPAD_REPORT_SIZE -> {
                stats.gamepadFrames++
                offerGamepad(frame)
            }
            else -> {
                stats.keyboardFrames++
                offerKeyboard(frame)
            }
        }
    }

    fun offerFront(frame: ByteArray) {
        priority.addFirst(frame.copyOf())
    }

    fun hasKeyboard(): Boolean = priority.isNotEmpty() || keyboard.isNotEmpty()

    fun hasMouse(): Boolean = mouseDirty || staged.isNotEmpty()

    fun hasPending(): Boolean = hasKeyboard() || hasMouse() || needsSettle

    /**
     * @param includeMouse 为 false 时只取键盘，避免按键被鼠标帧挡住。
     */
    fun poll(includeMouse: Boolean, mouseStep: Int = 127): ByteArray? {
        priority.removeFirstOrNull()?.let { return it }
        keyboard.removeFirstOrNull()?.let { return it }
        if (!includeMouse) return null
        staged.removeFirstOrNull()?.let { packet ->
            mouseDirty = staged.isNotEmpty() || accDx != 0 || accDy != 0 || accWheel != 0
            if (!mouseDirty) needsSettle = false
            return packet
        }
        if (!mouseDirty) return null
        val step = mouseStep.coerceIn(1, 127)
        if (accDx > step || accDx < -step || accDy > step || accDy < -step) stats.clamps++
        if (accDx != 0 || accDy != 0) {
            val cx = accDx.coerceIn(-step, step)
            val cy = accDy.coerceIn(-step, step)
            accDx -= cx
            accDy -= cy
            mouseDirty = accDx != 0 || accDy != 0 || accWheel != 0
            if (!mouseDirty) needsSettle = true
            return byteArrayOf(buttons.toByte(), cx.toByte(), cy.toByte(), 0)
        }
        if (accWheel != 0) {
            val wheel = accWheel.coerceIn(-step, step)
            accWheel -= wheel
            mouseDirty = accDx != 0 || accDy != 0 || accWheel != 0
            if (!mouseDirty) needsSettle = true
            return byteArrayOf(buttons.toByte(), 0, 0, wheel.toByte())
        }
        mouseDirty = false
        needsSettle = false
        return byteArrayOf(buttons.toByte(), 0, 0, 0)
    }

    /** 移动停止后的一帧全 0。滑动过程中不要调用。 */
    fun pollSettled(): ByteArray? {
        if (mouseDirty || hasKeyboard()) return null
        if (!needsSettle) return null
        needsSettle = false
        return byteArrayOf(buttons.toByte(), 0, 0, 0)
    }

    fun clear() {
        priority.clear()
        keyboard.clear()
        staged.clear()
        accDx = 0
        accDy = 0
        accWheel = 0
        buttons = 0
        mouseDirty = false
        needsSettle = false
    }

    private fun offerMouse(frame: ByteArray) {
        val nextButtons = frame[0].toInt() and 0x07
        val dx = frame[1].toInt()
        val dy = frame[2].toInt()
        val wheel = frame[3].toInt()
        // 只有按键变化、没有位移时不能并进累加器，否则按下和松开会合成一帧，点击丢失。
        if (dx == 0 && dy == 0 && wheel == 0) {
            if (nextButtons == buttons && accDx == 0 && accDy == 0 && accWheel == 0) return
            drainMotion()
            buttons = nextButtons
            staged.addLast(byteArrayOf(nextButtons.toByte(), 0, 0, 0))
            mouseDirty = true
            needsSettle = false
            return
        }
        if (nextButtons != buttons) drainMotion()
        buttons = nextButtons
        accDx += dx
        accDy += dy
        accWheel += wheel
        mouseDirty = true
    }

    /** 把已经积下的位移拆成独立帧，排在新的按键帧前面。 */
    private fun drainMotion() {
        while (accDx != 0 || accDy != 0) {
            val cx = accDx.coerceIn(-127, 127)
            val cy = accDy.coerceIn(-127, 127)
            accDx -= cx
            accDy -= cy
            staged.addLast(byteArrayOf(buttons.toByte(), cx.toByte(), cy.toByte(), 0))
        }
        while (accWheel != 0) {
            val wheel = accWheel.coerceIn(-127, 127)
            accWheel -= wheel
            staged.addLast(byteArrayOf(buttons.toByte(), 0, 0, wheel.toByte()))
        }
        mouseDirty = staged.isNotEmpty()
    }

    private fun offerKeyboard(frame: ByteArray) {
        val copy = frame.copyOf()
        val last = keyboard.lastOrNull()
        when {
            last == null || last.size == GAMEPAD_REPORT_SIZE -> keyboard.addLast(copy)
            // 媒体键是单次用法，不是整份键盘状态。不同指令不能互相覆盖。
            copy.size == 2 || last.size == 2 -> {
                if (!last.contentEquals(copy)) keyboard.addLast(copy)
            }
            isRelease(last) == isRelease(copy) && keyboardCoveredBy(last, copy) -> {
                // 新状态仍包含上一帧的每个键时，才可以丢掉上一帧。
                // 按住 Shift 再点一个字母，按下和松开都不是“全松开”，不能互相覆盖。
                keyboard.removeLast()
                keyboard.addLast(copy)
            }
            else -> keyboard.addLast(copy)
        }
        trimQueue()
    }

    /** 摇杆只保留最新一帧。按键或帽子变了必须留下上一帧，否则点一下会在发出去之前被松手盖掉。 */
    private fun offerGamepad(frame: ByteArray) {
        val copy = frame.copyOf()
        val last = keyboard.lastOrNull()
        if (last != null && last.size == GAMEPAD_REPORT_SIZE && sameGamepadButtons(last, copy)) {
            keyboard.removeLast()
        }
        keyboard.addLast(copy)
        trimQueue()
    }

    /**
     * 队首的松开帧必须留着：按下已经发给主机之后，再把松开丢掉，键就会粘住。
     * 队列满了先丢还没发出去的按下，相邻的松开帧再合成一帧。
     */
    private fun trimQueue() {
        while (keyboard.size > MAX_QUEUED_REPORTS) {
            val drop = (0 until keyboard.lastIndex).firstOrNull { !clearsInput(keyboard[it]) }
            if (drop == null) break
            keyboard.removeAt(drop)
            stats.dropped++
            collapseAdjacentClears()
        }
    }

    private fun collapseAdjacentClears() {
        var index = 0
        while (index < keyboard.lastIndex) {
            val current = keyboard[index]
            val next = keyboard[index + 1]
            if (clearsInput(current) && clearsInput(next) && current.size == next.size) {
                keyboard.removeAt(index)
            } else {
                index++
            }
        }
    }

    private fun clearsInput(frame: ByteArray): Boolean = when (frame.size) {
        HidConstants.KEYBOARD_REPORT_SIZE -> isRelease(frame)
        2 -> frame[0].toInt() == 0 && frame[1].toInt() == 0
        GAMEPAD_REPORT_SIZE ->
            frame[0].toInt() == 0 &&
                frame[1].toInt() == 0 &&
                frame[2].toInt() == 0 &&
                (frame[3].toInt() and 0x0F) == HidGamepadState.HAT_NEUTRAL
        else -> false
    }

    private fun sameGamepadButtons(a: ByteArray, b: ByteArray): Boolean =
        a[0] == b[0] && a[1] == b[1] && a[2] == b[2] && a[3] == b[3]

    /** 新帧是否还按着旧帧里的修饰键和普通键。 */
    private fun keyboardCoveredBy(older: ByteArray, newer: ByteArray): Boolean {
        if (older.size < HidConstants.KEYBOARD_REPORT_SIZE || newer.size < HidConstants.KEYBOARD_REPORT_SIZE) {
            return false
        }
        val olderMods = older[0].toInt() and 0xFF
        val newerMods = newer[0].toInt() and 0xFF
        if (olderMods and newerMods != olderMods) return false
        val newerKeys = (2 until HidConstants.KEYBOARD_REPORT_SIZE)
            .map { newer[it].toInt() and 0xFF }
            .filter { it != 0 }
            .toSet()
        return (2 until HidConstants.KEYBOARD_REPORT_SIZE).all { index ->
            val key = older[index].toInt() and 0xFF
            key == 0 || key in newerKeys
        }
    }

    private fun isRelease(frame: ByteArray): Boolean {
        return when {
            frame.size >= HidConstants.KEYBOARD_REPORT_SIZE ->
                frame[0].toInt() == 0 &&
                    (2 until HidConstants.KEYBOARD_REPORT_SIZE).all { frame[it].toInt() == 0 }
            frame.size == 2 -> frame[0].toInt() == 0 && frame[1].toInt() == 0
            else -> false
        }
    }
}
