// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.keyboard.haptic.HapticPlayer
import com.app.keyboard.hid.HidInputController
import com.app.keyboard.hid.HidRemoteCommand
import com.app.keyboard.input.rememberVolumeKeyHost
import com.app.keyboard.keyboard.KeyboardLayouts
import com.app.keyboard.prefs.AppPreferences
import com.app.keyboard.i18n.t

private val CanvasColor = Color(0xFF1D1D1D)
private val ButtonColor = Color(0xFF333333)
private val TouchpadColor = Color(0xFF333333)
private val ContentColor = Color(0xFFF4F4F6)
private const val KEY_APPLICATION = 0x65

private const val PREF_VIBRATION = "touchpad_vibration_enabled"
private const val PREF_SENSITIVITY = "touchpad_sensitivity"
private const val PREF_SCROLL_SENS = "touchpad_scroll_sensitivity"

private sealed interface RemoteAction {
    val label: String
    val icon: ImageVector?

    data class Consumer(
        override val label: String,
        override val icon: ImageVector,
        val command: ByteArray,
    ) : RemoteAction

    data class Key(
        override val label: String,
        override val icon: ImageVector?,
        val keyCode: Int,
    ) : RemoteAction
}

private val muteAction = RemoteAction.Consumer("Mute", HomeIcons.VolumeOff, HidRemoteCommand.MUTE)
private val volumeUpAction = RemoteAction.Consumer(t("音量加", "Volume up"), HomeIcons.VolumeUp, HidRemoteCommand.VOLUME_UP)
private val volumeDownAction = RemoteAction.Consumer(t("音量减", "Volume down"), HomeIcons.VolumeDown, HidRemoteCommand.VOLUME_DOWN)
private val previousAction = RemoteAction.Consumer(t("上一曲", "Previous track"), HomeIcons.SkipPrevious, HidRemoteCommand.PREVIOUS)
private val playAction = RemoteAction.Consumer(t("播放 / 暂停", "Play or pause"), HomeIcons.Play, HidRemoteCommand.PLAY_PAUSE)
private val nextAction = RemoteAction.Consumer(t("下一曲", "Next track"), HomeIcons.SkipNext, HidRemoteCommand.NEXT)
private val escapeAction = RemoteAction.Key("Esc", null, KeyboardLayouts.KEY_ESC)
private val homeAction = RemoteAction.Key("Home", null, KeyboardLayouts.KEY_HOME)
private val endAction = RemoteAction.Key("End", null, KeyboardLayouts.KEY_END)
private val pageUpAction = RemoteAction.Key("PgUp", null, KeyboardLayouts.KEY_PAGEUP)
private val pageDownAction = RemoteAction.Key("PgDn", null, KeyboardLayouts.KEY_PAGEDOWN)
private val blackAction = RemoteAction.Key("Black", null, KeyboardLayouts.KEY_B)

private val mediaRows = listOf(
    listOf(muteAction, volumeUpAction, volumeDownAction),
    listOf(previousAction, playAction, nextAction),
    listOf(escapeAction, homeAction, endAction),
    listOf(pageUpAction, pageDownAction, blackAction),
)

/**
 * 按旧版设计重写：MediaPresentationView（横屏 LANDSCAPE）。
 */
@Composable
fun MediaScreen(
    hidController: HidInputController,
    prefs: AppPreferences,
    haptic: HapticPlayer,
    deviceName: String,
    isConnected: Boolean,
    onClose: () -> Unit,
    onCycleMode: () -> Unit,
) {
    var sensitivity by remember { mutableFloatStateOf(prefs.getFloat(PREF_SENSITIVITY, 1.5f)) }
    var scrollSensitivity by remember { mutableFloatStateOf(prefs.getFloat(PREF_SCROLL_SENS, 1f)) }
    var vibrationEnabled by remember { mutableStateOf(prefs.getBoolean(PREF_VIBRATION, true)) }

    val triggerVibration: (Long) -> Unit = { ms -> if (vibrationEnabled) haptic.buzz(ms) }
    val volumeKeyHost = rememberVolumeKeyHost()
    val routeVolumeKeys = prefs.getBoolean("volume_remote", false)
    DisposableEffect(hidController) {
        onDispose { hidController.releaseKeyboard() }
    }
    DisposableEffect(routeVolumeKeys) {
        if (routeVolumeKeys) {
            volumeKeyHost.setHandler { volumeUp, pressed ->
                if (pressed) {
                    val command = if (volumeUp) HidRemoteCommand.VOLUME_UP else HidRemoteCommand.VOLUME_DOWN
                    hidController.pressRemote(command)
                } else {
                    val command = if (volumeUp) HidRemoteCommand.VOLUME_UP else HidRemoteCommand.VOLUME_DOWN
                    hidController.releaseRemote(command)
                }
            }
        } else {
            volumeKeyHost.setHandler(null)
        }
        onDispose {
            volumeKeyHost.setHandler(null)
            if (routeVolumeKeys) hidController.releaseRemote()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasColor)
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── 顶部栏（42dp）──
            MediaTopBar(
                deviceName = deviceName,
                isConnected = isConnected,
                sensitivity = sensitivity,
                scrollSensitivity = scrollSensitivity,
                vibrationEnabled = vibrationEnabled,
                onClose = onClose,
                onCycleMode = onCycleMode,
                onSensitivity = {
                    sensitivity = nextSpeed(sensitivity)
                    prefs.putFloat(PREF_SENSITIVITY, sensitivity)
                    triggerVibration(15)
                },
                onScroll = {
                    scrollSensitivity = nextSpeed(scrollSensitivity)
                    prefs.putFloat(PREF_SCROLL_SENS, scrollSensitivity)
                    triggerVibration(15)
                },
                onVibration = {
                    vibrationEnabled = !vibrationEnabled
                    prefs.putBoolean(PREF_VIBRATION, vibrationEnabled)
                    triggerVibration(35)
                },
            )

            // ── 控制画布 ──
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 32.dp, top = 4.dp, end = 13.dp, bottom = 22.dp),
            ) {
                val compact = maxHeight < 280.dp
                val controlWidth = if (compact) 46.dp else 52.dp
                val controlHeight = if (compact) 46.dp else 52.dp
                val horizontalGap = if (compact) 7.dp else 8.dp
                val verticalGap = if (compact) 7.dp else 8.dp
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 18.dp else 24.dp),
                ) {
                    // 左：媒体键 + 方向键集群
                    MediaButtonDeck(
                        hidController = hidController,
                        controlWidth = controlWidth,
                        controlHeight = controlHeight,
                        horizontalGap = horizontalGap,
                        verticalGap = verticalGap,
                        triggerVibration = triggerVibration,
                        modifier = Modifier
                            .weight(1.025f)
                            .fillMaxHeight(),
                    )
                    // 右：触摸板 + 鼠标键 + 翻页
                    MediaPointerDeck(
                        hidController = hidController,
                        sensitivity = sensitivity,
                        scrollSensitivity = scrollSensitivity,
                        triggerVibration = triggerVibration,
                        compact = compact,
                        modifier = Modifier
                            .weight(0.975f)
                            .fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaTopBar(
    deviceName: String,
    isConnected: Boolean,
    sensitivity: Float,
    scrollSensitivity: Float,
    vibrationEnabled: Boolean,
    onClose: () -> Unit,
    onCycleMode: () -> Unit,
    onSensitivity: () -> Unit,
    onScroll: () -> Unit,
    onVibration: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TopBarPill(onClick = onClose) {
                Icon(HomeIcons.Close, t("关闭", "Close"), tint = Color.White, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(4.dp))
                TopBarText(t("关闭", "Close"))
            }
            TopBarPill(onClick = onCycleMode) {
                Icon(HomeIcons.Mouse, t("切换模式", "Switch mode"), tint = Color.White, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(4.dp))
                TopBarText(t("多媒体", "Multimedia"))
            }
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (isConnected) Color(0xFF39FF14) else Color(0xFFFF9800)),
            )
            Text(
                deviceName,
                color = Color.White,
                fontSize = 10.sp,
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
            TopBarPill(onClick = onSensitivity) {
                Icon(HomeIcons.Speed, t("灵敏度", "Sensitivity"), tint = Color.White, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(4.dp))
                TopBarText("${sensitivity}x")
            }
            TopBarPill(onClick = onScroll) {
                Icon(HomeIcons.KeyboardDoubleArrowUp, t("滚动速度", "Scroll speed"), tint = Color.White, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(4.dp))
                TopBarText("${scrollSensitivity}x")
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.15f))
                    .clickable { onVibration() },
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
}

@Composable
private fun TopBarPill(onClick: () -> Unit, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .height(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.15f))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun TopBarText(text: String) {
    Text(text, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun MediaButtonDeck(
    hidController: HidInputController,
    controlWidth: Dp,
    controlHeight: Dp,
    horizontalGap: Dp,
    verticalGap: Dp,
    triggerVibration: (Long) -> Unit,
    modifier: Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(horizontalGap * 3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 媒体 4 行 × 3
        Column(verticalArrangement = Arrangement.spacedBy(verticalGap)) {
            mediaRows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(horizontalGap)) {
                    row.forEach { action ->
                        Box(Modifier.width(controlWidth).height(controlHeight)) {
                            ActionButton(action, hidController, triggerVibration, Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }

        // 方向键 + OK + Back/Start/Menu
        Column(verticalArrangement = Arrangement.spacedBy(verticalGap)) {
            Row(
                modifier = Modifier.width(controlWidth * 3 + horizontalGap * 2),
                horizontalArrangement = Arrangement.Center,
            ) {
                Box(Modifier.width(controlWidth).height(controlHeight)) {
                    ActionButton(
                        RemoteAction.Key("Up", HomeIcons.ArrowUp, KeyboardLayouts.KEY_UP),
                        hidController, triggerVibration, Modifier.fillMaxSize(),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(horizontalGap)) {
                ActionBox("Left", HomeIcons.ArrowBack, KeyboardLayouts.KEY_LEFT, hidController, triggerVibration, controlWidth, controlHeight)
                ActionBox("OK", null, KeyboardLayouts.KEY_ENTER, hidController, triggerVibration, controlWidth, controlHeight)
                ActionBox("Right", HomeIcons.ArrowRight, KeyboardLayouts.KEY_RIGHT, hidController, triggerVibration, controlWidth, controlHeight)
            }
            Row(
                modifier = Modifier.width(controlWidth * 3 + horizontalGap * 2),
                horizontalArrangement = Arrangement.Center,
            ) {
                ActionBox("Down", HomeIcons.ArrowDown, KeyboardLayouts.KEY_DOWN, hidController, triggerVibration, controlWidth, controlHeight)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(horizontalGap)) {
                ActionBox("Back", null, KeyboardLayouts.KEY_BACKSPACE, hidController, triggerVibration, controlWidth, controlHeight)
                ActionBox("Start", null, KeyboardLayouts.KEY_F5, hidController, triggerVibration, controlWidth, controlHeight)
                ActionBox("Menu", null, KEY_APPLICATION, hidController, triggerVibration, controlWidth, controlHeight)
            }
        }
    }
}

@Composable
private fun ActionBox(
    label: String,
    icon: ImageVector?,
    keyCode: Int,
    hidController: HidInputController,
    triggerVibration: (Long) -> Unit,
    width: Dp,
    height: Dp,
) {
    Box(Modifier.width(width).height(height)) {
        ActionButton(
            RemoteAction.Key(label, icon, keyCode),
            hidController, triggerVibration, Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun ActionButton(
    action: RemoteAction,
    hidController: HidInputController,
    triggerVibration: (Long) -> Unit,
    modifier: Modifier,
) {
    HoldButton(
        label = action.label,
        icon = action.icon,
        modifier = modifier,
        fillHeight = true,
        showLabel = action.icon == null,
        cornerRadius = 8.dp,
        showBorder = false,
        containerColor = ButtonColor,
        contentColor = ContentColor,
        onPressFeedback = { triggerVibration(15) },
        onPressedChange = { pressed ->
            when (action) {
                is RemoteAction.Consumer -> {
                    if (pressed) hidController.pressRemote(action.command)
                    else hidController.releaseRemote(action.command)
                }
                is RemoteAction.Key -> {
                    if (pressed) hidController.onKeyDown(action.keyCode.toByte())
                    else hidController.onKeyUp(action.keyCode.toByte())
                }
            }
        },
    )
}

@Composable
private fun MediaPointerDeck(
    hidController: HidInputController,
    sensitivity: Float,
    scrollSensitivity: Float,
    triggerVibration: (Long) -> Unit,
    compact: Boolean,
    modifier: Modifier,
) {
    val gap = if (compact) 7.dp else 8.dp
    val navigationWidth = if (compact) 52.dp else 60.dp
    val mouseThickness = if (compact) 38.dp else 42.dp
    var heldButtons by remember { mutableIntStateOf(0) }
    DisposableEffect(hidController) {
        onDispose {
            heldButtons = 0
            hidController.sendMouseReport(0, 0, 0, 0)
        }
    }
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(gap)) {
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(TouchpadColor),
            ) {
                TouchGestureLayer(
                    hid = hidController,
                    sensitivity = sensitivity,
                    scrollSensitivity = scrollSensitivity,
                    buttonMode = TrackpadButtonMode.CLICKPAD,
                    showNumpadLed = false,
                    triggerVibration = triggerVibration,
                    externalButtons = heldButtons,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(mouseThickness),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                MouseHold(t("鼠标左键", "Left mouse button"), triggerVibration, Modifier.weight(1f).fillMaxHeight()) { pressed ->
                    heldButtons = if (pressed) heldButtons or 0x01 else heldButtons and 0x01.inv()
                    hidController.sendMouseReport(heldButtons.toByte(), 0, 0, 0)
                }
                MouseHold(t("鼠标中键", "Middle mouse button"), triggerVibration, Modifier.weight(1f).fillMaxHeight()) { pressed ->
                    heldButtons = if (pressed) heldButtons or 0x04 else heldButtons and 0x04.inv()
                    hidController.sendMouseReport(heldButtons.toByte(), 0, 0, 0)
                }
                MouseHold(t("鼠标右键", "Right mouse button"), triggerVibration, Modifier.weight(1f).fillMaxHeight()) { pressed ->
                    heldButtons = if (pressed) heldButtons or 0x02 else heldButtons and 0x02.inv()
                    hidController.sendMouseReport(heldButtons.toByte(), 0, 0, 0)
                }
            }
        }
        BoxWithConstraints(Modifier.width(navigationWidth).fillMaxHeight()) {
            val slideHeight = (maxHeight - gap) / 2
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                SlideButton(
                    t("上一页", "Previous slide"),
                    HomeIcons.ArrowUp,
                    KeyboardLayouts.KEY_PAGEUP,
                    hidController,
                    triggerVibration,
                    Modifier.fillMaxWidth().height(slideHeight),
                )
                SlideButton(
                    t("下一页", "Next slide"),
                    HomeIcons.ArrowDown,
                    KeyboardLayouts.KEY_PAGEDOWN,
                    hidController,
                    triggerVibration,
                    Modifier.fillMaxWidth().height(slideHeight),
                )
            }
        }
    }
}

@Composable
private fun MouseHold(
    label: String,
    triggerVibration: (Long) -> Unit,
    modifier: Modifier,
    onPressed: (Boolean) -> Unit,
) {
    HoldButton(
        label = label,
        icon = null,
        modifier = modifier,
        fillHeight = true,
        showLabel = false,
        cornerRadius = 8.dp,
        showBorder = false,
        containerColor = ButtonColor,
        contentColor = ContentColor,
        onPressFeedback = { triggerVibration(15) },
        onPressedChange = onPressed,
    )
}

@Composable
private fun SlideButton(
    label: String,
    icon: ImageVector,
    keyCode: Int,
    hidController: HidInputController,
    triggerVibration: (Long) -> Unit,
    modifier: Modifier,
) {
    Box(
        modifier.semantics(mergeDescendants = true) { contentDescription = label },
    ) {
        HoldButton(
            label = label,
            icon = icon,
            modifier = Modifier.fillMaxSize(),
            fillHeight = true,
            showLabel = false,
            cornerRadius = 8.dp,
            showBorder = false,
            containerColor = ButtonColor,
            contentColor = ContentColor,
            reportSemantics = false,
            onPressFeedback = { triggerVibration(15) },
            onPressedChange = { pressed ->
                if (pressed) hidController.onKeyDown(keyCode.toByte())
                else hidController.onKeyUp(keyCode.toByte())
            },
        )
    }
}
