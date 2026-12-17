// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.keyboard.haptic.HapticPlayer
import com.app.keyboard.hid.GamepadDpadMode
import com.app.keyboard.hid.HidGamepadState
import com.app.keyboard.hid.HidInputController
import com.app.keyboard.prefs.AppPreferences
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.app.keyboard.i18n.t

private const val PREF_VIBRATION = "gamepad_vibration_enabled"

private data class FaceDef(val label: String, val id: Int, val color: Color)
private data class ConsoleDef(
    val name: String,
    val top: FaceDef,
    val right: FaceDef,
    val bottom: FaceDef,
    val left: FaceDef,
    val lb: String,
    val rb: String,
    val lt: String,
    val rt: String,
    val select: String,
    val start: String,
    val guide: String,
    val guideColor: Color,
)

private val xbox = ConsoleDef(
    name = "Xbox Series",
    top = FaceDef("Y", 3, Color(0xFFFFCA28)),
    right = FaceDef("B", 1, Color(0xFFEF5350)),
    bottom = FaceDef("A", 0, Color(0xFF66BB6A)),
    left = FaceDef("X", 2, Color(0xFF42A5F5)),
    lb = "LB", rb = "RB", lt = "LT", rt = "RT",
    select = "VIEW", start = "MENU", guide = "XBOX", guideColor = Color(0xFF2E7D32),
)
private val ps = ConsoleDef(
    name = "PlayStation 5",
    top = FaceDef("△", 3, Color(0xFF4DB6AC)),
    right = FaceDef("◯", 1, Color(0xFFEF5350)),
    bottom = FaceDef("✕", 0, Color(0xFF5C6BC0)),
    left = FaceDef("☐", 2, Color(0xFFEC407A)),
    lb = "L1", rb = "R1", lt = "L2", rt = "R2",
    select = "CREATE", start = "OPTIONS", guide = "PS", guideColor = Color(0xFF1565C0),
)
private val consoles = listOf(xbox, ps)

private fun axisValue(v: Float): Int =
    ((v.coerceIn(-1f, 1f) + 1f) * 32767.5f).roundToInt().coerceIn(0, 65535)

/**
 * 按旧版设计重写：GamepadView（NATIVE_HAT，运行态布局）。
 */
@Composable
fun GamepadScreen(
    hidController: HidInputController,
    prefs: AppPreferences,
    haptic: HapticPlayer,
    deviceName: String,
    isConnected: Boolean,
    onClose: () -> Unit,
    onCycleMode: () -> Unit,
) {
    var consoleIndex by rememberSaveable { mutableStateOf(0) }
    val console = consoles[consoleIndex]
    var vibrationEnabled by remember { mutableStateOf(prefs.getBoolean(PREF_VIBRATION, true)) }
    var lx by remember { mutableFloatStateOf(0f) }
    var ly by remember { mutableFloatStateOf(0f) }
    var rx by remember { mutableFloatStateOf(0f) }
    var ry by remember { mutableFloatStateOf(0f) }

    val dpadMode = GamepadDpadMode.fromPreference(prefs.getString("gamepad_dpad_output_mode", null))
    LaunchedEffect(dpadMode) { hidController.setGamepadDpadMode(dpadMode) }
    val vibe: (Long) -> Unit = { ms -> if (vibrationEnabled) haptic.buzz(ms) }
    val press = { id: Int -> hidController.setGamepadButton(id, true); vibe(15) }
    val release = { id: Int -> hidController.setGamepadButton(id, false) }
    val scope = rememberCoroutineScope()
    var leftClicks by remember { mutableIntStateOf(0) }
    var rightClicks by remember { mutableIntStateOf(0) }
    val stickClick = { id: Int ->
        scope.launch {
            val left = id == 10
            if (left) leftClicks++ else rightClicks++
            try {
                press(id)
                delay(100)
            } finally {
                val remaining = if (left) {
                    leftClicks = (leftClicks - 1).coerceAtLeast(0)
                    leftClicks
                } else {
                    rightClicks = (rightClicks - 1).coerceAtLeast(0)
                    rightClicks
                }
                if (remaining == 0) release(id)
            }
        }
    }
    DisposableEffect(hidController) {
        onDispose { hidController.resetGamepad() }
    }

    fun pushAxes() {
        val android = dpadMode == GamepadDpadMode.ANDROID
        hidController.setGamepadAxes(
            x = axisValue(lx),
            y = axisValue(ly),
            z = axisValue(rx),
            rx = axisValue(if (android) rx else ry),
            rz = if (android) axisValue(ry) else HidGamepadState.AXIS_CENTER,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF28282A))
            .navigationBarsPadding(),
    ) {
        Column(Modifier.fillMaxSize()) {
            // ── 顶栏（38dp）──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GpPill(onClick = onClose) {
                        Icon(HomeIcons.Close, t("退出", "Exit"), tint = Color.White, modifier = Modifier.size(10.dp))
                        Spacer(Modifier.width(4.dp))
                        GpText(t("关闭", "Close"))
                    }
                    GpPill(onClick = onCycleMode) {
                        Icon(HomeIcons.Gamepad, t("切换模式", "Switch Mode"), tint = Color.White, modifier = Modifier.size(11.dp))
                        Spacer(Modifier.width(4.dp))
                        GpText(t("手柄模式", "Gamepad Mode"))
                    }
                    Box(
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isConnected) Color(0xFF39FF14) else Color(0xFFFF9800)),
                    )
                    Text(
                        deviceName,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 140.dp),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GpPill(onClick = { consoleIndex = (consoleIndex + 1) % consoles.size }) {
                        Icon(HomeIcons.Gamepad, t("手柄类型", "Consoles"), tint = Color.White, modifier = Modifier.size(11.dp))
                        Spacer(Modifier.width(4.dp))
                        GpText(console.name)
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.15f))
                            .androidxClick {
                                vibrationEnabled = !vibrationEnabled
                                prefs.putBoolean(PREF_VIBRATION, vibrationEnabled)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (vibrationEnabled) HomeIcons.Vibration else HomeIcons.VibrationOff,
                            t("振动", "Vibration"),
                            tint = Color.White,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }

            // ── 主体 ──
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 左列：左摇杆（上）、十字（下）
                Column(
                    modifier = Modifier.weight(0.3f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    AnalogStick(
                        label = "L",
                        isPressed = { leftClicks > 0 },
                        onMove = { x, y -> lx = x; ly = y; pushAxes() },
                        onStickClick = { stickClick(10) },
                    )
                    Spacer(Modifier.height(12.dp))
                    Dpad(onMaskChange = { mask -> hidController.setGamepadDpad(mask) })
                }

                // 中列：扳机/肩键、Guide、中心键
                Column(
                    modifier = Modifier.weight(0.4f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(0.95f),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            PadButton(console.lt, 6, press, release, Modifier.width(56.dp).height(34.dp))
                            Spacer(Modifier.height(4.dp))
                            PadButton(console.lb, 4, press, release, Modifier.width(56.dp).height(30.dp))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            PadButton(console.rt, 7, press, release, Modifier.width(56.dp).height(34.dp))
                            Spacer(Modifier.height(4.dp))
                            PadButton(console.rb, 5, press, release, Modifier.width(56.dp).height(30.dp))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    PadButton(
                        console.guide, 16, press, release,
                        Modifier.size(52.dp), accent = console.guideColor, fontSize = 11,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(0.8f),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        PadButton(console.select, 8, press, release, Modifier.width(58.dp).height(28.dp), fontSize = 9)
                        PadButton("SHARE", 17, press, release, Modifier.width(50.dp).height(28.dp), fontSize = 9)
                        PadButton(console.start, 9, press, release, Modifier.width(58.dp).height(28.dp), fontSize = 9)
                    }
                }

                // 右列：面键（上）、右摇杆（下）
                Column(
                    modifier = Modifier.weight(0.3f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    FaceDiamond(console, press, release)
                    Spacer(Modifier.height(12.dp))
                    AnalogStick(
                        label = "R",
                        isPressed = { rightClicks > 0 },
                        onMove = { x, y -> rx = x; ry = y; pushAxes() },
                        onStickClick = { stickClick(11) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FaceDiamond(
    console: ConsoleDef,
    press: (Int) -> Unit,
    release: (Int) -> Unit,
) {
    val topId = console.top.id
    val leftId = console.left.id
    val rightId = console.right.id
    val bottomId = console.bottom.id
    var held by remember { mutableStateOf(emptySet<Int>()) }
    Box(
        Modifier
            .size(150.dp)
            .pointerInput(topId, leftId, rightId, bottomId) {
                val down = mutableMapOf<PointerId, Int>()
                val inset = 24.dp.toPx()
                try {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val before = down.values.toSet()
                            event.changes.forEach { change ->
                                if (!change.pressed) {
                                    down.remove(change.id)
                                } else if (!change.previousPressed) {
                                    down[change.id] = nearestFace(
                                        change.position.x,
                                        change.position.y,
                                        size.width.toFloat(),
                                        size.height.toFloat(),
                                        inset,
                                        topId,
                                        leftId,
                                        rightId,
                                        bottomId,
                                    )
                                }
                                change.consume()
                            }
                            val now = down.values.toSet()
                            if (before != now) {
                                (before - now).forEach(release)
                                (now - before).forEach(press)
                                held = now
                            }
                        }
                    }
                } finally {
                    down.values.toSet().forEach(release)
                    held = emptySet()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        FaceButton(console.top.label, console.top.color, topId in held, Modifier.align(Alignment.TopCenter))
        FaceButton(console.left.label, console.left.color, leftId in held, Modifier.align(Alignment.CenterStart))
        FaceButton(console.right.label, console.right.color, rightId in held, Modifier.align(Alignment.CenterEnd))
        FaceButton(console.bottom.label, console.bottom.color, bottomId in held, Modifier.align(Alignment.BottomCenter))
    }
}

/** 面键之间的空隙也算最近的那颗，按下后滑动不改键。 */
private fun nearestFace(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    inset: Float,
    top: Int,
    left: Int,
    right: Int,
    bottom: Int,
): Int {
    var best = top
    var bestDistance = Float.POSITIVE_INFINITY
    fun consider(id: Int, cx: Float, cy: Float) {
        val dx = x - cx
        val dy = y - cy
        val distance = dx * dx + dy * dy
        if (distance < bestDistance) {
            bestDistance = distance
            best = id
        }
    }
    consider(top, w / 2f, inset)
    consider(left, inset, h / 2f)
    consider(right, w - inset, h / 2f)
    consider(bottom, w / 2f, h - inset)
    return best
}

@Composable
private fun GpPill(onClick: () -> Unit, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .height(28.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.15f))
            .androidxClick(onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun GpText(text: String) {
    Text(text, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
}

private fun Modifier.androidxClick(onClick: () -> Unit): Modifier =
    this.clickable(onClick = onClick)
