package com.app.keyboard.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.keyboard.haptic.gated
import com.app.keyboard.haptic.rememberHapticPlayer
import com.app.keyboard.hid.HidInputController
import com.app.keyboard.keyboard.KeyboardCharacterLayout
import com.app.keyboard.keyboard.KeyboardGeometry
import com.app.keyboard.keyboard.KeyboardThemeCatalog
import com.app.keyboard.keyboard.KeyboardThemeDefinition
import com.app.keyboard.prefs.PrefKeys
import com.app.keyboard.sound.KeyClickProfile

/**
 * 已连接后的输入模式容器：顶部磨砂状态栏 + 当前模式内容。
 */
@Composable
fun InputModeScreen(
    mode: InputMode,
    deviceName: String,
    isConnected: Boolean,
    hidController: HidInputController,
    keyClickPlayer: com.app.keyboard.sound.KeyClickPlayer,
    prefs: com.app.keyboard.prefs.AppPreferences,
    onModeChange: (InputMode) -> Unit,
    onDisconnect: () -> Unit,
) {
    val soundEnabled = prefs.getBoolean("key_sound_enabled", true)
    var soundProfile by remember {
        mutableStateOf(
            KeyClickProfile.entries.firstOrNull { it.name == prefs.getString(PrefKeys.KEY_CLICK_PROFILE, null) }
                ?: KeyClickProfile.CHERRY_MX_BROWN,
        )
    }
    SideEffect {
        keyClickPlayer.setMuted(!soundEnabled)
        keyClickPlayer.setProfile(soundProfile)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, hidController) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) hidController.releaseAllHeldInput()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val cycleMode = {
        val all = InputMode.entries
        onModeChange(all[(all.indexOf(mode) + 1) % all.size])
    }
    var characterLayout by remember {
        mutableStateOf(
            KeyboardCharacterLayout.fromPreference(prefs.getString(PrefKeys.CHARACTER_LAYOUT, null)),
        )
    }
    var geometry by remember {
        mutableStateOf(
            KeyboardGeometry.fromPreference(prefs.getString(PrefKeys.KEYBOARD_GEOMETRY, null)),
        )
    }
    var theme by remember {
        mutableStateOf(
            KeyboardThemeCatalog.builtIn(prefs.getString(PrefKeys.KEYBOARD_THEME, null))
                ?: KeyboardThemeCatalog.defaultTheme,
        )
    }
    var capsLock by remember { mutableStateOf(false) }
    var numLock by remember { mutableStateOf(true) }
    var scrollLock by remember { mutableStateOf(false) }
    val lockSync = prefs.getString("lock_sync_mode", "device") ?: "device"
    val toggleLock = { usage: Int ->
        // 跟主机时，已连接就不在本地翻灯，等主机的 LED 回报。没连上或选了本机跟踪才翻。
        if (!(isConnected && lockSync == "host")) {
            when (usage) {
                0x39 -> capsLock = !capsLock
                0x53 -> numLock = !numLock
                0x47 -> scrollLock = !scrollLock
            }
        }
    }
    val pulseLock = { usage: Int, toggle: () -> Unit ->
        toggle()
        val code = usage.toByte()
        hidController.onKeyDown(code)
        hidController.onKeyUp(code)
        keyClickPlayer.playPress(usage)
        keyClickPlayer.playRelease(usage)
    }

    if (mode == InputMode.TOUCHPAD) {
        TouchpadScreen(
            hidController = hidController,
            prefs = prefs,
            haptic = rememberHapticPlayer().gated { prefs.getBoolean("haptics_enabled", true) },
            deviceName = deviceName,
            isConnected = isConnected,
            onClose = onDisconnect,
            onCycleMode = cycleMode,
        )
        return
    }

    if (mode == InputMode.MEDIA) {
        MediaScreen(
            hidController = hidController,
            prefs = prefs,
            haptic = rememberHapticPlayer().gated { prefs.getBoolean("haptics_enabled", true) },
            deviceName = deviceName,
            isConnected = isConnected,
            onClose = onDisconnect,
            onCycleMode = cycleMode,
        )
        return
    }

    if (mode == InputMode.GAMEPAD) {
        GamepadScreen(
            hidController = hidController,
            prefs = prefs,
            haptic = rememberHapticPlayer().gated { prefs.getBoolean("haptics_enabled", true) },
            deviceName = deviceName,
            isConnected = isConnected,
            onClose = onDisconnect,
            onCycleMode = cycleMode,
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .consumeWindowInsets(WindowInsets(0, 0, 0, 0)),
    ) {
        ConnectionTopBar(
            mode = mode,
            deviceName = deviceName,
            isConnected = isConnected,
            initialMuted = !soundEnabled,
            onMuteChange = {
                keyClickPlayer.setMuted(it)
                prefs.putBoolean("key_sound_enabled", !it)
            },
            onClose = onDisconnect,
            onCycleMode = cycleMode,
            geometry = geometry,
            onCycleGeometry = {
                val all = KeyboardGeometry.entries
                geometry = all[(all.indexOf(geometry) + 1) % all.size]
                prefs.putString(PrefKeys.KEYBOARD_GEOMETRY, geometry.name)
            },
            theme = theme,
            onCycleTheme = {
                val all = KeyboardThemeCatalog.builtIns
                val index = all.indexOfFirst { it.id == theme.id }.coerceAtLeast(0)
                theme = all[(index + 1) % all.size]
                prefs.putString(PrefKeys.KEYBOARD_THEME, theme.id)
            },
            soundLabel = soundProfile.label,
            onCycleSound = {
                val all = KeyClickProfile.entries
                val index = all.indexOf(soundProfile)
                soundProfile = all[(index + 1) % all.size]
                keyClickPlayer.setProfile(soundProfile)
                prefs.putString(PrefKeys.KEY_CLICK_PROFILE, soundProfile.name)
            },
            capsLock = capsLock,
            numLock = numLock,
            scrollLock = scrollLock,
            onCapsLock = { pulseLock(0x39) { toggleLock(0x39) } },
            onNumLock = { pulseLock(0x53) { toggleLock(0x53) } },
            onScrollLock = { pulseLock(0x47) { toggleLock(0x47) } },
        )

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (mode) {
                InputMode.KEYBOARD -> KeyboardModeContent(
                    hidController,
                    keyClickPlayer,
                    geometry,
                    theme,
                    capsLock = capsLock,
                    numLock = numLock,
                    scrollLock = scrollLock,
                    characterLayout = characterLayout,
                    onCharacterLayout = {
                        characterLayout = it
                        prefs.putString(PrefKeys.CHARACTER_LAYOUT, it.preferenceValue)
                    },
                    keySensitivity = prefs.getFloat(com.app.keyboard.prefs.PrefKeys.KEY_SENSITIVITY, 6f),
                    onToggleLock = { usage -> toggleLock(usage) },
                )
                InputMode.GAMEPAD -> {}
                InputMode.MEDIA -> {}
                InputMode.TOUCHPAD -> {}
            }
        }
    }
}

/**
 * 磨砂玻璃顶部状态栏（对齐 bluke-main 38dp 设置条）。
 */
@Composable
private fun ConnectionTopBar(
    mode: InputMode,
    deviceName: String,
    isConnected: Boolean,
    initialMuted: Boolean,
    onMuteChange: (Boolean) -> Unit,
    onClose: () -> Unit,
    onCycleMode: () -> Unit,
    geometry: KeyboardGeometry,
    onCycleGeometry: () -> Unit,
    theme: KeyboardThemeDefinition,
    onCycleTheme: () -> Unit,
    soundLabel: String,
    onCycleSound: () -> Unit,
    capsLock: Boolean,
    numLock: Boolean,
    scrollLock: Boolean,
    onCapsLock: () -> Unit,
    onNumLock: () -> Unit,
    onScrollLock: () -> Unit,
) {
    var muted by remember { mutableStateOf(initialMuted) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 左侧：Close + 模式 + 连接状态 + 设备名
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FrostedPill(onClick = onClose) {
                Icon(
                    HomeIcons.Close,
                    contentDescription = "Exit",
                    tint = Color.White,
                    modifier = Modifier.size(10.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("Close", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }

            FrostedPill(onClick = onCycleMode) {
                Icon(
                    mode.topBarIcon(),
                    contentDescription = "Switch Mode",
                    tint = Color.White,
                    modifier = Modifier.size(11.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("${mode.displayName} Mode", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 100.dp),
            )
        }

        // 右侧：锁灯面板 + 布局/声音/主题选择器 + 静音
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // 1. 锁定 LED 面板
            Row(
                modifier = Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White.copy(alpha = 0.15f))
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LockLed("CAPS", capsLock, onCapsLock)
                LockLed("NUM", numLock, onNumLock)
                LockLed("SCR", scrollLock, onScrollLock)
            }

            // 2. 布局选择器
            FrostedPill(onClick = onCycleGeometry) {
                Icon(
                    HomeIcons.Keyboard,
                    contentDescription = "Layout",
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(10.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    geometry.displayName,
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            // 3. 声音选择器
            FrostedPill(onClick = onCycleSound) {
                Icon(
                    HomeIcons.MusicNote,
                    contentDescription = "Switch",
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(10.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(soundLabel, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }

            // 4. 主题选择器
            FrostedPill(onClick = onCycleTheme) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color(theme.accentStyle.backgroundArgb))
                        .border(0.5.dp, Color.White, CircleShape),
                )
                Spacer(Modifier.width(4.dp))
                Text(theme.name, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }

            // 5. 静音按钮
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White.copy(alpha = 0.15f))
                    .clickable {
                        muted = !muted
                        onMuteChange(muted)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (muted) HomeIcons.VolumeOff else HomeIcons.VolumeUp,
                    contentDescription = "Mute",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun FrostedPill(
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier
            .height(28.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.15f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun LockLed(label: String, active: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxHeight()
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(if (active) Color(0xFF39FF14) else Color.White.copy(alpha = 0.15f)),
        )
        Text(
            label,
            color = if (active) Color.White else Color.White.copy(alpha = 0.4f),
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

private fun InputMode.topBarIcon() = when (this) {
    InputMode.KEYBOARD -> HomeIcons.Keyboard
    InputMode.TOUCHPAD -> HomeIcons.Mouse
    InputMode.GAMEPAD -> HomeIcons.Laptop
    InputMode.MEDIA -> HomeIcons.Headphones
}
