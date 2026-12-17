// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.keyboard.hid.HidInputController
import com.app.keyboard.keyboard.KeyboardCharacterLayout
import com.app.keyboard.keyboard.KeyboardGeometry
import com.app.keyboard.keyboard.KeyboardLayouts
import com.app.keyboard.keyboard.KeyboardThemeCatalog
import com.app.keyboard.keyboard.KeyboardThemeDefinition
import com.app.keyboard.keyboard.KeyboardView
import com.app.keyboard.keyboard.consumerControlForFnKey

/** 修饰键 HID usage → modifier bit */
private fun modifierBit(usage: Int): Byte = when (usage) {
    0xE0 -> 0x01.toByte()  // L Ctrl
    0xE1 -> 0x02.toByte()  // L Shift
    0xE2 -> 0x04.toByte()  // L Alt
    0xE3 -> 0x08.toByte()  // L Win
    0xE4 -> 0x10.toByte()  // R Ctrl
    0xE5 -> 0x20.toByte()  // R Shift
    0xE6 -> 0x40.toByte()  // R Alt
    0xE7 -> 0x80.toByte()  // R Win
    else -> 0.toByte()
}

@Composable
fun KeyboardModeContent(
    hidController: HidInputController,
    keyClickPlayer: com.app.keyboard.sound.KeyClickPlayer,
    geometry: KeyboardGeometry = KeyboardGeometry.COMPACT_75,
    theme: KeyboardThemeDefinition = KeyboardThemeCatalog.defaultTheme,
    capsLock: Boolean = false,
    numLock: Boolean = true,
    scrollLock: Boolean = false,
    fnLocked: Boolean = false,
    onToggleLock: (Int) -> Unit = {},
    characterLayout: KeyboardCharacterLayout = KeyboardCharacterLayout.US_QWERTY,
    onCharacterLayout: (KeyboardCharacterLayout) -> Unit = {},
    keySensitivity: Float = 6f,
) {
    var fnHeld by remember { mutableStateOf(false) }
    val fnRouted = remember { mutableListOf<Int>() }
    var shiftHeld by remember { mutableStateOf(false) }
    var spaceCycling by remember { mutableStateOf(false) }
    var pendingLayout by remember { mutableStateOf<KeyboardCharacterLayout?>(null) }
    var showSwitcher by remember { mutableStateOf(false) }
    val shownLayout = pendingLayout ?: characterLayout
    val activePressedKeys = remember { mutableStateListOf<Int>() }
    // ML / MR 按住时保持的鼠标按键位（0x01 左键，0x02 右键），移动报文要带上它
    var mouseButtonsHeld by remember { mutableStateOf(0) }
    // fnLocked 关闭时，释放所有正在路由的媒体键，避免粘键
    LaunchedEffect(fnLocked) {
        if (!fnLocked && fnRouted.isNotEmpty()) {
            fnRouted.toList().forEach { routed ->
                consumerControlForFnKey(routed)?.let {
                    hidController.releaseRemote(byteArrayOf(it.code.toByte(), 0))
                }
            }
            fnRouted.clear()
        }
    }
    DisposableEffect(hidController) {
        onDispose {
            hidController.releaseKeyboard()
            // 鼠标键的报文由 releaseKeyboard 统一发零释放，这里只清本地按住态
            mouseButtonsHeld = 0
            activePressedKeys.clear()
        }
    }
    Box(Modifier.fillMaxSize()) {
    KeyboardView(
        geometry = geometry,
        theme = theme,
        characterLayout = shownLayout,
        keySensitivity = keySensitivity,
        activePressedKeys = activePressedKeys,
        isConnected = true,
        isCapsLockActive = capsLock,
        isNumLockActive = numLock,
        isScrollLockActive = scrollLock,
        isFnActive = fnHeld || fnLocked,
        onKeyPressChange = { usage, pressed ->
            fun commitLayout() {
                if (spaceCycling || shiftHeld) return
                val next = pendingLayout ?: return
                pendingLayout = null
                showSwitcher = false
                onCharacterLayout(next)
            }
            if (pressed) {
                if (!activePressedKeys.contains(usage)) activePressedKeys.add(usage)
            } else {
                activePressedKeys.remove(usage)
            }
            if (usage == 0xE1 || usage == 0xE5) shiftHeld = pressed
            if (pressed) keyClickPlayer.playPress(usage) else keyClickPlayer.playRelease(usage)
            if (usage == KeyboardLayouts.KEY_SPACE && pressed && shiftHeld && !spaceCycling) {
                spaceCycling = true
                pendingLayout = (pendingLayout ?: characterLayout).next()
                showSwitcher = true
                return@KeyboardView
            }
            if (usage == KeyboardLayouts.KEY_SPACE && !pressed && spaceCycling) {
                spaceCycling = false
                commitLayout()
                return@KeyboardView
            }
            if ((usage == 0xE1 || usage == 0xE5) && !pressed) commitLayout()
            if (usage == KeyboardLayouts.KEY_FN) {
                fnHeld = pressed
                if (!pressed) {
                    fnRouted.toList().forEach { routed ->
                        consumerControlForFnKey(routed)?.let {
                            hidController.releaseRemote(byteArrayOf(it.code.toByte(), 0))
                        }
                    }
                    fnRouted.clear()
                }
                return@KeyboardView
            }
            if (usage == KeyboardLayouts.KEY_MOUSE_LEFT || usage == KeyboardLayouts.KEY_MOUSE_RIGHT) {
                // 底行 ML / MR 键：走 4 字节鼠标报文，按住保持、松开释放
                val bit = if (usage == KeyboardLayouts.KEY_MOUSE_LEFT) 0x01 else 0x02
                val next = if (pressed) mouseButtonsHeld or bit else mouseButtonsHeld and bit.inv()
                if (next != mouseButtonsHeld) {
                    mouseButtonsHeld = next
                    hidController.sendMouseReport(next.toByte(), 0, 0)
                }
                return@KeyboardView
            }
            val media = consumerControlForFnKey(usage)
            if (pressed && (fnHeld || fnLocked) && media != null) {
                if (!fnRouted.contains(usage)) {
                    fnRouted.add(usage)
                    hidController.pressRemote(byteArrayOf(media.code.toByte(), 0))
                }
                return@KeyboardView
            }
            if (!pressed && fnRouted.remove(usage)) {
                consumerControlForFnKey(usage)?.let {
                    hidController.releaseRemote(byteArrayOf(it.code.toByte(), 0))
                }
                return@KeyboardView
            }
            if (pressed && (usage == 0x39 || usage == 0x53 || usage == 0x47)) onToggleLock(usage)
            if (usage in 0xE0..0xE7) {
                val bit = modifierBit(usage)
                if (pressed) hidController.onModifierDown(bit)
                else hidController.onModifierUp(bit)
            } else {
                val code = usage.toByte()
                if (pressed) hidController.onKeyDown(code)
                else hidController.onKeyUp(code)
            }
        },
        onMouseMove = { dx, dy ->
            // 键盘面滑动转鼠标，简单映射；带上 ML/MR 按住的键位，拖动时才不会把按住态丢掉
            val scale = 1.5f
            val mx = (dx * scale).toInt().coerceIn(-127, 127)
            val my = (dy * scale).toInt().coerceIn(-127, 127)
            hidController.sendMouseReport(mouseButtonsHeld.toByte(), mx, my)
        },
    )
    KeyboardLayoutSwitcherOverlay(
        visible = showSwitcher,
        selectedLayout = shownLayout,
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
    )
    }
}
