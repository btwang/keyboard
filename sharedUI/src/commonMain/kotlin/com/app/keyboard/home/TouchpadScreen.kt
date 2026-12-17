// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.keyboard.haptic.HapticPlayer
import com.app.keyboard.hid.HidInputController
import com.app.keyboard.keyboard.KeyCap
import com.app.keyboard.keyboard.KeyboardThemeCatalog
import com.app.keyboard.prefs.AppPreferences
import com.app.keyboard.prefs.PrefKeys
import com.app.keyboard.i18n.t

// 偏好键
private const val PREF_VIBRATION = "touchpad_vibration_enabled"
private const val PREF_SENSITIVITY = "touchpad_sensitivity"
private const val PREF_SCROLL_SENS = "touchpad_scroll_sensitivity"
private const val PREF_MOD_POSITION = "touchpad_modifier_position"
private const val PREF_BUTTON_MODE = "touchpad_button_mode"

enum class TrackpadButtonMode(private val zh: String, private val en: String) {
    CLICKPAD("整体点击", "Clickpad"),
    TWO_BUTTONS("左右双键", "2-Button L/R"),
    THREE_BUTTONS("左中右三键", "3-Button L/M/R"),
    ;

    val displayName: String get() = t(zh, en)
}

enum class TouchpadModifierPosition(
    val preferenceValue: String,
    private val zh: String,
    private val en: String,
) {
    OFF("off", "不显示修饰键", "Modifiers off"),
    LEFT("left", "修饰键在左", "Modifiers left"),
    RIGHT("right", "修饰键在右", "Modifiers right"),
    ;

    val displayName: String get() = t(zh, en)

    fun next(): TouchpadModifierPosition = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromPreference(value: String?): TouchpadModifierPosition =
            if (value == "both") LEFT
            else entries.firstOrNull { it.preferenceValue == value } ?: OFF
    }
}

private val speedSteps = listOf(0.25f, 0.5f, 1f, 1.5f, 2f, 2.5f)
internal fun nextSpeed(current: Float): Float =
    speedSteps.firstOrNull { it > current + 0.01f } ?: speedSteps.first()

/**
 * 按旧版设计重写：TouchpadView（自带设置栏 + 玻璃触摸板）。
 */
@Composable
fun TouchpadScreen(
    hidController: HidInputController,
    prefs: AppPreferences,
    haptic: HapticPlayer,
    deviceName: String,
    isConnected: Boolean,
    onClose: () -> Unit,
    onCycleMode: () -> Unit,
) {
    var buttonMode by remember {
        mutableStateOf(
            TrackpadButtonMode.entries.firstOrNull {
                it.name == prefs.getString(PREF_BUTTON_MODE, null)
            } ?: TrackpadButtonMode.CLICKPAD,
        )
    }
    var showNumpadLed by rememberSaveable { mutableStateOf(false) }
    var vibrationEnabled by remember { mutableStateOf(prefs.getBoolean(PREF_VIBRATION, true)) }
    var sensitivity by remember { mutableFloatStateOf(prefs.getFloat(PREF_SENSITIVITY, 1.5f)) }
    var scrollSensitivity by remember { mutableFloatStateOf(prefs.getFloat(PREF_SCROLL_SENS, 1f)) }
    var modifierPosition by remember {
        mutableStateOf(TouchpadModifierPosition.fromPreference(prefs.getString(PREF_MOD_POSITION)))
    }
    val theme = KeyboardThemeCatalog.builtIn(prefs.getString(PrefKeys.KEYBOARD_THEME, null))
        ?: KeyboardThemeCatalog.defaultTheme
    DisposableEffect(hidController) {
        onDispose { hidController.releaseKeyboard() }
    }

    val triggerVibration: (Long) -> Unit = { ms -> if (vibrationEnabled) haptic.buzz(ms) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LocalHomeColors.current.background)
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // ── 设置栏（38dp）──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 左：Close / 模式切换 / LED+名称
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Pill(onClick = onClose) {
                        Icon(HomeIcons.Close, t("退出", "Exit"), tint = Color.White, modifier = Modifier.size(10.dp))
                        Spacer(Modifier.width(4.dp))
                        PillText(t("关闭", "Close"))
                    }
                    Pill(onClick = onCycleMode) {
                        Icon(HomeIcons.Mouse, t("切换模式", "Switch Mode"), tint = Color.White, modifier = Modifier.size(11.dp))
                        Spacer(Modifier.width(4.dp))
                        PillText(t("触控板模式", "Touchpad Mode"))
                    }
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isConnected) Color(0xFF39FF14) else Color(0xFFFF9800)),
                    )
                    Text(
                        deviceName,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                // 右：各配置 pill（对齐 旧版，wrap content 靠 SpaceBetween 贴右）。
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Pill(onClick = {
                        modifierPosition = modifierPosition.next()
                        prefs.putString(PREF_MOD_POSITION, modifierPosition.preferenceValue)
                        triggerVibration(15)
                    }) {
                        Icon(HomeIcons.Keyboard, t("修饰键位置", "Modifier key position"), tint = Color.White, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        PillText(modifierPosition.displayName)
                    }
                    Pill(onClick = {
                        showNumpadLed = !showNumpadLed
                        triggerVibration(30)
                    }) {
                        Icon(
                            HomeIcons.Dialpad,
                            t("数字键盘", "LED Pad"),
                            tint = Color.White,
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        PillText(t("数字键盘", "Numpad"))
                    }
                    Pill(onClick = {
                        buttonMode = TrackpadButtonMode.entries[(buttonMode.ordinal + 1) % TrackpadButtonMode.entries.size]
                        prefs.putString(
                            PREF_BUTTON_MODE,
                            if (buttonMode == TrackpadButtonMode.CLICKPAD) null else buttonMode.name,
                        )
                        triggerVibration(15)
                    }) {
                        Icon(HomeIcons.Mouse, t("按键模式", "Button Mode"), tint = Color.White, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        PillText(buttonMode.displayName)
                    }
                    Pill(onClick = {
                        sensitivity = nextSpeed(sensitivity)
                        prefs.putFloat(PREF_SENSITIVITY, sensitivity)
                        triggerVibration(15)
                    }) {
                        Icon(HomeIcons.Speed, t("灵敏度", "Sensitivity"), tint = Color.White, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        PillText("${sensitivity}x")
                    }
                    Pill(onClick = {
                        scrollSensitivity = nextSpeed(scrollSensitivity)
                        prefs.putFloat(PREF_SCROLL_SENS, scrollSensitivity)
                        triggerVibration(15)
                    }) {
                        Icon(HomeIcons.KeyboardDoubleArrowUp, t("滚动速度", "Scroll Speed"), tint = Color.White, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        PillText("${scrollSensitivity}x")
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.15f))
                            .clickable {
                                vibrationEnabled = !vibrationEnabled
                                prefs.putBoolean(PREF_VIBRATION, vibrationEnabled)
                                if (vibrationEnabled) triggerVibration(50)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (vibrationEnabled) HomeIcons.Vibration else HomeIcons.VibrationOff,
                            t("触感振动", "Haptics Vibration"),
                            tint = Color.White,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }

            // ── 玻璃触摸板主体 ──
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (modifierPosition == TouchpadModifierPosition.LEFT) {
                    TouchpadModifierRail(
                        Modifier.width(72.dp).fillMaxHeight(),
                        rightHandKeys = false,
                        hidController = hidController,
                        theme = theme,
                        triggerVibration = triggerVibration,
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
 .shadow(4.dp, RoundedCornerShape(10.dp), spotColor = Color.Black.copy(alpha = 0.5f), ambientColor = Color.Black)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1E1E1E))
                        .border(1.5.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                ) {
                    TouchGestureLayer(
                        hid = hidController,
                        sensitivity = sensitivity,
                        scrollSensitivity = scrollSensitivity,
                        buttonMode = buttonMode,
                        showNumpadLed = showNumpadLed,
                        triggerVibration = triggerVibration,
                    )
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showNumpadLed,
                        enter = androidx.compose.animation.fadeIn(),
                        exit = androidx.compose.animation.fadeOut(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(if (buttonMode != TrackpadButtonMode.CLICKPAD) 0.82f else 1f)
                                .padding(12.dp),
                        ) {
                            NumpadLedGrid { keyCode, shiftBit, press ->
                                val shift = shiftBit.toByte()
                                if (press) {
                                    if (shiftBit != 0) hidController.onModifierDown(shift)
                                    hidController.onKeyDown(keyCode.toByte())
                                } else {
                                    hidController.onKeyUp(keyCode.toByte())
                                    if (shiftBit != 0) hidController.onModifierUp(shift)
                                }
                            }
                        }
                    }
                }

                if (modifierPosition == TouchpadModifierPosition.RIGHT) {
                    TouchpadModifierRail(
                        Modifier.width(72.dp).fillMaxHeight(),
                        rightHandKeys = true,
                        hidController = hidController,
                        theme = theme,
                        triggerVibration = triggerVibration,
                    )
                }
            }
        }
    }
}

@Composable
private fun Pill(onClick: () -> Unit, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .height(28.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.15f))
            .clickable { onClick() }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        content = content,
    )
}

@Composable
private fun PillText(text: String) {
    Text(text, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
}
