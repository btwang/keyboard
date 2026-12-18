// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.hid

import com.app.keyboard.diagnostics.Diag

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 物理键盘状态：按下立刻进入报告，按住保持，松开立刻从报告里拿掉。
 * 同时最多 6 个普通键，修饰键用位标记，和 HID Boot Keyboard 一致。
 */
class HidInputController(
    private val sender: HidReportSender,
    private val scope: CoroutineScope? = null,
) {
    private var modifierState: Int = 0
    private val modifierCounts = IntArray(8)
    private val pressedKeys = ArrayDeque<Byte>()
    private val overflowKeys = ArrayDeque<Byte>()
    private val keyCounts = IntArray(256)

    constructor(
        bleRepository: com.app.keyboard.ble.BleRepository,
        wireFormat: HidWireFormat = HidWireFormat.BOOT_RAW,
        scope: CoroutineScope? = null,
    ) : this(HidReportSender(bleRepository, wireFormat), scope)

    // region 键盘（BtRemote 2 字节：[Modifier, KeyCode]）

    /** 修饰键按下。同一位可以来自键盘和数字键，松开一个时另一个还留着。 */
    fun onModifierDown(modifierBit: Byte) {
        val index = modifierIndex(modifierBit)
        if (index < 0) return
        val wasDown = modifierCounts[index] > 0
        modifierCounts[index]++
        if (wasDown) return
        modifierState = modifierState or (1 shl index)
        sendCurrentKeyboard()
    }

    /** 修饰键抬起。还有别的手指按着这一位时不松开。 */
    fun onModifierUp(modifierBit: Byte) {
        val index = modifierIndex(modifierBit)
        if (index < 0 || modifierCounts[index] == 0) return
        modifierCounts[index]--
        if (modifierCounts[index] > 0) return
        modifierState = modifierState and (1 shl index).inv()
        sendCurrentKeyboard()
    }

    fun isModifierActive(modifierBit: Byte): Boolean =
        modifierState and (modifierBit.toInt() and 0xFF) != 0

    /** 普通键按下。同一个用法被两处按住时，松开一处另一处还留着。最多 6 个键。 */
    fun onKeyDown(keyCode: Byte) {
        val code = keyCode.toInt() and 0xFF
        if (code == 0) return
        if (keyCounts[code] > 0) {
            keyCounts[code]++
            return
        }
        keyCounts[code] = 1
        if (pressedKeys.size >= HidConstants.MAX_KEYS_IN_REPORT) {
            overflowKeys.addLast(pressedKeys.removeFirst())
        }
        pressedKeys.addLast(keyCode)
        sendCurrentKeyboard()
    }

    /** 普通键抬起：只清掉这一个来源，其它按住的键还在。被挤出报告的键还按着，腾出空位就回来。 */
    fun onKeyUp(keyCode: Byte) {
        val code = keyCode.toInt() and 0xFF
        if (code == 0 || keyCounts[code] == 0) return
        keyCounts[code]--
        if (keyCounts[code] > 0) return
        if (pressedKeys.remove(keyCode)) {
            overflowKeys.removeFirstOrNull()?.let { pressedKeys.addLast(it) }
            sendCurrentKeyboard()
        } else {
            overflowKeys.remove(keyCode)
        }
    }

    /** 直接发送单键组合（如 Enter = [0x00, 0x28]），抬起时保留 modifier 参数 */
    fun tapKey(modifier: Byte, keyCode: Byte) {
        sender.sendKeyboard(byteArrayOf(modifier, keyCode))
        sender.sendKeyboard(byteArrayOf(modifier, 0))
    }

    // endregion

    // region 遥控（Consumer 指令，2 字节）

    fun sendRemoteCommand(command: ByteArray) {
        pressRemote(command)
        scope?.launch {
            delay(HidConstants.KEY_RELEASE_DELAY_MS)
            releaseRemote(command)
        } ?: releaseRemote(command)
    }

    private val remoteHeld = ArrayDeque<ByteArray>()

    /** 按住 consumer 键。同一条指令可以有多处按住，后按下的盖住先按下的。 */
    fun pressRemote(command: ByteArray) {
        val copy = command.copyOf()
        remoteHeld.addLast(copy)
        sender.sendRemote(copy)
    }

    /** 松开全部 consumer 键。 */
    fun releaseRemote() {
        remoteHeld.clear()
        sender.sendRemoteRelease()
    }

    /** 只松开这一处。相同指令还被别的手指按着，或下面还有别的指令，就发回那一个。 */
    fun releaseRemote(command: ByteArray) {
        val index = remoteHeld.indexOfLast { it.contentEquals(command) }
        if (index < 0) return
        remoteHeld.removeAt(index)
        val top = remoteHeld.lastOrNull()
        if (top == null) sender.sendRemoteRelease() else sender.sendRemote(top)
    }

    // endregion

    // region 鼠标（4 字节 [Buttons, deltaX, deltaY, Wheel]）

    fun sendMouseReport(buttons: Byte, deltaX: Int, deltaY: Int, wheel: Int = 0) {
        if (Diag.enabled) {
            Diag.markInterval("input.mouseIntervalMs")
            when {
                wheel != 0 -> Diag.count("input.wheelFrames")
                buttons.toInt() != 0 -> Diag.count("input.buttonFrames")
                deltaX != 0 || deltaY != 0 -> Diag.count("input.moveFrames")
                else -> Diag.count("input.idleFrames")
            }
        }
        val payload = HidReportBuilder.buildMouseReport(buttons, deltaX, deltaY, wheel)
        sender.sendMouse(payload)
    }

    /** 鼠标键单击：按下后延迟释放 */
    fun clickMouse(button: Byte) {
        sendMouseReport(button, 0, 0)
        scope?.launch {
            delay(HidConstants.KEY_RELEASE_DELAY_MS)
            sendMouseReport(0, 0, 0)
        } ?: sendMouseReport(0, 0, 0)
    }

    // endregion

    // region 游戏手柄（Report ID 3，14 字节）

    private val gamepadState = HidGamepadState()
    private var dpadMode = GamepadDpadMode.NATIVE
    private var dpadMask = 0

    fun setGamepadDpadMode(mode: GamepadDpadMode) {
        if (dpadMode == mode) return
        dpadMode = mode
        publishGamepad()
    }

    fun setGamepadButton(index: Int, pressed: Boolean) {
        gamepadState.setButton(index, pressed)
        publishGamepad()
    }

    fun setGamepadDpad(mask: Int) {
        dpadMask = mask and 0x0F
        gamepadState.hat = if (dpadMode == GamepadDpadMode.WEB) -1 else dpadMaskToHat(dpadMask)
        publishGamepad()
    }

    fun setGamepadHat(hat: Int) {
        gamepadState.hat = hat
        publishGamepad()
    }

    fun setGamepadAxes(
        x: Int = gamepadState.axisX,
        y: Int = gamepadState.axisY,
        z: Int = gamepadState.axisZ,
        rx: Int = gamepadState.axisRx,
        rz: Int = gamepadState.axisRz,
    ) {
        gamepadState.axisX = x
        gamepadState.axisY = y
        gamepadState.axisZ = z
        gamepadState.axisRx = rx
        gamepadState.axisRz = rz
        publishGamepad()
    }

    fun resetGamepad() {
        gamepadState.buttons.clear()
        gamepadState.hat = -1
        dpadMask = 0
        gamepadState.axisX = HidGamepadState.AXIS_CENTER
        gamepadState.axisY = HidGamepadState.AXIS_CENTER
        gamepadState.axisZ = HidGamepadState.AXIS_CENTER
        gamepadState.axisRx = HidGamepadState.AXIS_CENTER
        gamepadState.axisRz = HidGamepadState.AXIS_CENTER
        publishGamepad()
    }

    private fun publishGamepad() {
        sender.sendGamepad(gamepadState.build(dpadMode, dpadMask))
    }

    // endregion

    /** 切到后台时松开键盘、鼠标、媒体键和手柄，避免电脑上的键粘住。 */
    fun releaseAllHeldInput() {
        releaseKeyboard()
        sendMouseReport(0, 0, 0, 0)
        resetGamepad()
    }

    /** 离开键盘或触摸板时清掉还按着的键和媒体键。 */
    fun releaseKeyboard() {
        val dirty = modifierState != 0 || pressedKeys.isNotEmpty() || overflowKeys.isNotEmpty()
        modifierState = 0
        modifierCounts.fill(0)
        pressedKeys.clear()
        overflowKeys.clear()
        keyCounts.fill(0)
        if (dirty) sendCurrentKeyboard()
        releaseRemote()
        // 鼠标键（ML/MR）可能还按着，一并释放，避免主机端卡住左/右键
        sendMouseReport(0, 0, 0)
    }

    private fun sendCurrentKeyboard() {
        sender.sendKeyboardState(
            HidReportBuilder.buildKeyboardReport((modifierState and 0xFF).toByte(), pressedKeys),
        )
    }

    private fun modifierIndex(modifierBit: Byte): Int {
        var bit = modifierBit.toInt() and 0xFF
        if (bit == 0) return -1
        var index = 0
        while (bit and 1 == 0) {
            bit = bit shr 1
            index++
        }
        return if (bit == 1 && index < modifierCounts.size) index else -1
    }

}
