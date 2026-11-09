package com.app.keyboard.home

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.app.keyboard.input.PlatformBackHandler
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.keyboard.ble.BleDeviceSelectionController
import com.app.keyboard.ble.model.BleConnectionState
import com.app.keyboard.ble.model.BleDevice
import com.app.keyboard.ble.model.connectedDeviceName
import com.app.keyboard.hid.HidInputController
import com.app.keyboard.prefs.PrefKeys
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 应用主界面（KMP 共享）。
 *
 * 两种状态：
 * 1. 未连接：状态卡片 + 设备列表
 * 2. 已连接：输入模式（键盘/触摸板/游戏/媒体）
 */
@Composable
fun HomeScreen(
    controller: BleDeviceSelectionController,
    prefs: com.app.keyboard.prefs.AppPreferences,
    onEnableBluetooth: (() -> Unit)? = null,
) {
    val uiState by controller.uiState.collectAsState()
    val isConnected = uiState.connectionState is BleConnectionState.Connected
    val lockState by controller.repository.lockState.collectAsState()

    val themeState = remember { HomeThemeState(prefs) }

    var inputMode by remember {
        mutableStateOf(InputMode.fromId(prefs.getInt(PrefKeys.LAUNCH_MODE, InputMode.KEYBOARD.id)))
    }
    var previewMode by remember { mutableStateOf<InputMode?>(null) }
    var inKeyboardMode by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    val keyClickPlayer = com.app.keyboard.sound.rememberKeyClickPlayer()
    val autoConnectAttempted = remember { mutableStateOf(false) }
    // 启动自动连接成功后，需要自动进入键盘
    var autoEnterOnConnect by remember { mutableStateOf(false) }
    // 键盘页内断开后的重连阶段：NONE 正常 / AUTO 自动重连中 / MANUAL 超时等手动
    var reconnectPhase by remember { mutableStateOf(ReconnectPhase.NONE) }
    var reconnectSession by remember { mutableStateOf(0) }

    val connectedDevice = (uiState.connectionState as? BleConnectionState.Connected)?.device
    LaunchedEffect(connectedDevice?.id) {
        val device = connectedDevice ?: return@LaunchedEffect
        prefs.putString(PrefKeys.LAST_DEVICE_ID, device.id)
        prefs.putString(PrefKeys.LAST_DEVICE_NAME, device.name)
    }
    // 启动后自动连接最后一次设备：凭保存的 id 直接发起，不依赖已配对列表
    LaunchedEffect(uiState.isBluetoothEnabled) {
        if (autoConnectAttempted.value) return@LaunchedEffect
        if (!uiState.isBluetoothEnabled) return@LaunchedEffect
        autoConnectAttempted.value = true
        if (!prefs.getBoolean(PrefKeys.AUTO_CONNECT, true)) return@LaunchedEffect
        val lastId = prefs.getString(PrefKeys.LAST_DEVICE_ID, null) ?: return@LaunchedEffect
        val lastName = prefs.getString(PrefKeys.LAST_DEVICE_NAME, null) ?: "Device"
        autoEnterOnConnect = true
        controller.connect(BleDevice(id = lastId, name = lastName, rssi = 0))
    }
    // 启动自动连接结果：成功直接进键盘，失败停留连接页
    LaunchedEffect(uiState.connectionState) {
        if (!autoEnterOnConnect) return@LaunchedEffect
        when (uiState.connectionState) {
            is BleConnectionState.Connected -> {
                autoEnterOnConnect = false
                inputMode = InputMode.KEYBOARD
                inKeyboardMode = true
            }
            is BleConnectionState.Failed -> autoEnterOnConnect = false
            else -> Unit
        }
    }

    // 键盘页内意外断开：从正常阶段进入自动重连，开启一个新会话
    LaunchedEffect(inKeyboardMode, isConnected) {
        if (inKeyboardMode && !isConnected && reconnectPhase == ReconnectPhase.NONE) {
            reconnectPhase = ReconnectPhase.AUTO
            reconnectSession++
        }
    }
    // 重连成功后回到正常阶段
    LaunchedEffect(isConnected) {
        if (isConnected && reconnectPhase != ReconnectPhase.NONE) {
            reconnectPhase = ReconnectPhase.NONE
        }
    }
    // 自动重连编排：硬性 60 秒总超时，时间一到无论平台连接是否阻塞都转手动 Reconnect
    LaunchedEffect(reconnectSession) {
        val mySession = reconnectSession
        if (mySession == 0) return@LaunchedEffect
        val targetId = prefs.getString(PrefKeys.LAST_DEVICE_ID, null)
        if (targetId == null) {
            if (reconnectSession == mySession) reconnectPhase = ReconnectPhase.MANUAL
            return@LaunchedEffect
        }
        val target = BleDevice(
            id = targetId,
            name = prefs.getString(PrefKeys.LAST_DEVICE_NAME, null) ?: "Device",
            rssi = 0,
        )
        var attempt = 0
        var recovered = false
        try {
            withTimeoutOrNull(AUTO_RECONNECT_WINDOW_MS) {
                while (inKeyboardMode) {
                    controller.connect(target)
                    // 等待本次连接终态：connect 同步已置 Connecting，直接失败则立即终态；
                    // 单次尝试加 CAP 兜底，防止平台异常导致永久阻塞
                    val terminal = withTimeoutOrNull(ATTEMPT_CAP_MS) {
                        controller.repository.connectionState
                            .first { it !is BleConnectionState.Connecting }
                    }
                    if (!inKeyboardMode) break
                    if (terminal is BleConnectionState.Connected) {
                        recovered = true
                        break
                    }
                    attempt++
                    delay(reconnectBackoffMs(attempt))
                }
            }
        } finally {
            // 仅当本协程仍是当前会话时才转手动，避免被新会话取消时覆盖其状态
            if (!recovered && inKeyboardMode && reconnectSession == mySession) {
                reconnectPhase = ReconnectPhase.MANUAL
            }
        }
    }

    // 横屏锁定：只有进入键盘模式或预览模式时才横屏，连接页面保持竖屏
    LockScreenOrientation(landscape = (inKeyboardMode || previewMode != null) && !showSettings)

    val dynamicColor = themeState.dynamicColor
    val darkTheme = when (themeState.themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val palette = themeState.paletteStyle
    val isMonochrome = palette == "Monochrome"
    val isVibrant = palette == "Vibrant"
    val baseColor = if (isMonochrome) {
        if (darkTheme) androidx.compose.ui.graphics.Color(0xFF6E6E6E)
        else androidx.compose.ui.graphics.Color(0xFF424242)
    } else {
        HomeAccentColors.getOrElse(themeState.accentColorIndex) { HomeAccentColors.first() }
    }
    val colors = platformHomeColors(dynamicColor = dynamicColor, darkTheme = darkTheme).let { base ->
        if (dynamicColor) {
            base.applyDynamicHighContrast(darkTheme && themeState.highContrast)
        } else {
            base.applyBlukeStyle(
                baseColor = baseColor,
                isVibrant = isVibrant,
                isMonochrome = isMonochrome,
                highContrast = themeState.highContrast,
                dark = darkTheme,
            )
        }
    }
    HomeSystemBarStyle(darkTheme)
    PlatformBackHandler(enabled = previewMode != null || inKeyboardMode) {
        previewMode = null
        inKeyboardMode = false
    }
    HomeMaterialTheme(colors = colors, dark = darkTheme) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LocalHomeColors.current.background),
        ) {
            if (showSettings) {
                SettingsHost(prefs = prefs, themeState = themeState, controller = controller, onClose = { showSettings = false })
            } else if (previewMode != null) {
                // 未连接时的预览模式
                InputModeScreen(
                    mode = previewMode ?: inputMode,
                    deviceName = "Preview",
                    isConnected = false,
                    lockState = lockState,
                    hidController = controller.hidController,
                    keyClickPlayer = keyClickPlayer,
                    prefs = prefs,
                    onModeChange = {
                        inputMode = it
                        previewMode = it
                    },
                    onDisconnect = {
                        previewMode = null
                    },
                )
            } else if (inKeyboardMode) {
                // 键盘模式（已连接或断开后都停留在键盘页面，不自动退出）
                InputModeScreen(
                    mode = inputMode,
                    deviceName = when {
                        isConnected -> uiState.connectedDeviceName() ?: "Connected"
                        reconnectPhase == ReconnectPhase.AUTO -> "Reconnecting..."
                        else -> "Disconnected"
                    },
                    isConnected = isConnected,
                    lockState = lockState,
                    hidController = controller.hidController,
                    keyClickPlayer = keyClickPlayer,
                    prefs = prefs,
                    onModeChange = { inputMode = it },
                    onDisconnect = {
                        // 点击 close 只是退出键盘页面，不断开蓝牙
                        reconnectPhase = ReconnectPhase.NONE
                        inKeyboardMode = false
                    },
                    onReconnect = if (isConnected) {
                        null
                    } else {
                        // 断开后按钮立即显示：点击立即重新发起一轮自动重连
                        {
                            reconnectPhase = ReconnectPhase.AUTO
                            reconnectSession++
                        }
                    },
                )
            } else {
                // 连接页面（未连接 或 已连接但停留在连接页）
                DeviceListScreen(
                    uiState = uiState,
                    prefs = prefs,
                    onOpenSettings = { showSettings = true },
                    onToggleScan = {
                        if (uiState.scanState is com.app.keyboard.ble.model.BleScanState.Scanning) {
                            controller.stopScan()
                        } else {
                            controller.startScan()
                        }
                    },
                    onConnect = { controller.connect(it) },
                    onDisconnect = { controller.disconnect() },
                    onRemoveBonded = { controller.removeBondedDevice(it) },
                    onLaunch = { mode ->
                        inputMode = mode
                        if (isConnected) {
                            inKeyboardMode = true
                        } else {
                            previewMode = mode
                        }
                    },
                    onLeave = { controller.stopScan() },
                    onEnableBluetooth = onEnableBluetooth,
                )
            }
        }
    }
}

@Composable
private fun DeviceListScreen(
    uiState: com.app.keyboard.ble.model.BleSelectionUiState,
    prefs: com.app.keyboard.prefs.AppPreferences,
    onOpenSettings: () -> Unit,
    onToggleScan: () -> Unit,
    onConnect: (com.app.keyboard.ble.model.BleDevice) -> Unit,
    onDisconnect: () -> Unit,
    onRemoveBonded: (com.app.keyboard.ble.model.BleDevice) -> Unit,
    onLaunch: (InputMode) -> Unit,
    onLeave: () -> Unit,
    onEnableBluetooth: (() -> Unit)? = null,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) onLeave()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            onLeave()
        }
    }
    var pairedExpanded by remember { mutableStateOf(true) }
    var discoveredExpanded by remember { mutableStateOf(true) }
    var launchMode by remember {
        mutableStateOf(InputMode.fromId(prefs.getInt(PrefKeys.LAUNCH_MODE, InputMode.KEYBOARD.id)))
    }

    val showMac = prefs.getBoolean(
        com.app.keyboard.prefs.PrefKeys.SHOW_MAC,
        false,
    )
    val hideUnknown = prefs.getBoolean("hide_unknown", false)
    val hideUnlikely = prefs.getBoolean("hide_unsupported", true)
    val connState = uiState.connectionState

    // 连接中/已连接/断开中作为 ACTIVE CONNECTION；未连接或连接失败设备留在 PAIRED DEVICES
    val activeTarget: com.app.keyboard.ble.model.BleDevice? = when (connState) {
        is BleConnectionState.Connecting -> connState.device
        is BleConnectionState.Connected -> connState.device
        is BleConnectionState.Disconnecting -> connState.device
        is BleConnectionState.Failed -> null
        BleConnectionState.Idle -> null
    }
    // 活动目标 id（连接中/已连接时用于从 PAIRED DEVICES 剔除及行内状态展示）
    val activeId = uiState.connectionTargetId ?: activeTarget?.id
    val bondedIds = uiState.bondedDevices.map { it.id }.toSet()
    val idleBonded = uiState.bondedDevices
        .filter { it.id != activeId }
        .filter { it.passesDeviceListFilter(hideUnknown, hideUnlikely) }
    val idleDiscovered = uiState.devices
        .filter { it.id != activeId && it.id !in bondedIds }
        .filter { it.passesDeviceListFilter(hideUnknown, hideUnlikely) }

    Box(modifier = Modifier.fillMaxSize()) {
        // 中间可滚动内容（为固定顶栏与底部悬浮栏预留空间）
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 88.dp,
                    bottom = 96.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            StatusCard(uiState = uiState, onToggleScan = onToggleScan, onEnableBluetooth = onEnableBluetooth)

            // ACTIVE CONNECTION（有活动目标时置顶，独立全圆角卡片）
            activeTarget?.let { target ->
                Column {
                    SectionTitle("ACTIVE CONNECTION")
                    DeviceRow(
                        device = target,
                        connectionState = connState,
                        showMac = showMac,
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
                        onAction = {
                            if (connState is BleConnectionState.Connected) onDisconnect()
                            else onConnect(target)
                        },
                    )
                }
            }

            // PAIRED DEVICES（已配对设备，活动目标已剔除）
            if (idleBonded.isNotEmpty()) {
                Column {
                    CollapsibleSectionHeader(
                        title = "PAIRED DEVICES",
                        count = "${idleBonded.size} devices",
                        expanded = pairedExpanded,
                        onClick = { pairedExpanded = !pairedExpanded },
                    )
                    if (pairedExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            idleBonded.forEachIndexed { index, device ->
                                SwipeToDeleteRow(
                                    onDelete = { onRemoveBonded(device) },
                                ) {
                                    DeviceRow(
                                        device = device,
                                        connectionState = connState,
                                        showMac = showMac,
                                        shape = listShape(index, idleBonded.lastIndex),
                                        onAction = { onConnect(device) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // DISCOVERED DEVICES（扫描发现的未配对设备，活动目标已剔除）
            if (idleDiscovered.isNotEmpty()) {
                Column {
                    CollapsibleSectionHeader(
                        title = "DISCOVERED DEVICES",
                        count = "${idleDiscovered.size} found",
                        expanded = discoveredExpanded,
                        onClick = { discoveredExpanded = !discoveredExpanded },
                    )
                    if (discoveredExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            idleDiscovered.forEachIndexed { index, device ->
                                DeviceRow(
                                    device = device,
                                    connectionState = connState,
                                    showMac = showMac,
                                    shape = listShape(index, idleDiscovered.lastIndex),
                                    onAction = { onConnect(device) },
                                )
                            }
                        }
                    }
                }
            }

            uiState.statusMessage?.let { msg ->
                Text(
                    text = msg,
                    color = LocalHomeColors.current.textSecondary,
                    fontSize = 13.sp,
                )
            }
        }

        // 固定顶部标题栏：Bluke + 设置齿轮
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(LocalHomeColors.current.background)
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(64.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Bluke",
                color = LocalHomeColors.current.onSurface,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
            )
            Icon(
                imageVector = HomeIcons.Settings,
                contentDescription = "Settings",
                tint = LocalHomeColors.current.onSurfaceVariant,
                modifier = Modifier
                    .size(28.dp)
                    .clickable(onClick = onOpenSettings),
            )
        }

        // 底部悬浮启动栏（渐变遮罩 + 模式圆钮 + 启动胶囊）
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            androidx.compose.ui.graphics.Color.Transparent,
                            LocalHomeColors.current.background,
                            LocalHomeColors.current.background,
                        ),
                    ),
                )
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 圆形模式切换
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(LocalHomeColors.current.secondaryContainer)
                        .clickable {
                            val all = InputMode.entries
                            launchMode = all[(all.indexOf(launchMode) + 1) % all.size]
                            prefs.putInt(PrefKeys.LAUNCH_MODE, launchMode.id)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = launchMode.launchIcon(),
                        contentDescription = "Cycle Input Mode",
                        tint = LocalHomeColors.current.onSecondaryContainer,
                        modifier = Modifier.size(26.dp),
                    )
                }

                // 启动胶囊
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp)
                        .clip(CircleShape)
                        .background(LocalHomeColors.current.primary)
                        .clickable { onLaunch(launchMode) }
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = HomeIcons.ArrowUp,
                        contentDescription = "Launch",
                        tint = LocalHomeColors.current.onPrimary,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = launchMode.launchLabel(),
                        color = LocalHomeColors.current.onPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

private fun InputMode.launchIcon() = when (this) {
    InputMode.KEYBOARD -> HomeIcons.Keyboard
    InputMode.TOUCHPAD -> HomeIcons.Mouse
    InputMode.GAMEPAD -> HomeIcons.Laptop
    InputMode.MEDIA -> HomeIcons.Headphones
}

private fun InputMode.launchLabel() = when (this) {
    InputMode.KEYBOARD -> "Launch Keyboard"
    InputMode.TOUCHPAD -> "Launch Touchpad"
    InputMode.GAMEPAD -> "Launch Gamepad"
    InputMode.MEDIA -> "Launch Multimedia"
}

/** 键盘页内断开后的重连阶段 */
private enum class ReconnectPhase {
    NONE,
    AUTO,
    MANUAL,
}

/** 自动重连总窗口：1 分钟 */
private const val AUTO_RECONNECT_WINDOW_MS = 60_000L

/** 单次连接尝试兜底：略大于平台内部最大预算（iOS 3×10s 看门狗 + 退避） */
private const val ATTEMPT_CAP_MS = 35_000L

/** 指数退避：1s、2s、4s、4s… */
private fun reconnectBackoffMs(attempt: Int): Long = when {
    attempt <= 1 -> 1_000L
    attempt == 2 -> 2_000L
    else -> 4_000L
}
