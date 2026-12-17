// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.keyboard.ble.BleDeviceSelectionController
import com.app.keyboard.ble.model.BleConnectionState
import com.app.keyboard.ble.model.BleScanState
import com.app.keyboard.ble.model.BleSelectionUiState
import com.app.keyboard.ble.ui.components.DeviceItemView
import com.app.keyboard.ble.ui.components.LoadingDialog
import com.app.keyboard.ble.ui.theme.infoCardBackground

/**
 * BLE 设备选择页（Android 独立页面）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceSelectionScreen(
    uiState: BleSelectionUiState,
    controller: BleDeviceSelectionController,
    onConnected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DisposableEffect(Unit) {
        controller.onScreenVisible()
        onDispose { controller.onScreenHidden() }
    }

    LaunchedEffect(uiState.connectionState) {
        if (uiState.connectionState is BleConnectionState.Connected) {
            onConnected()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "选择蓝牙设备",
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "BLE 低功耗扫描",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = controller::startScan,
                        modifier = Modifier.padding(end = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(if (uiState.scanState is BleScanState.Scanning) "扫描中" else "刷新")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { innerPadding ->
        DeviceSelectionContent(
            uiState = uiState,
            onDeviceClick = controller::connect,
            onCancelConnecting = controller::disconnect,
            onRetryScan = controller::startScan,
            contentPadding = innerPadding,
        )
    }
}

@Composable
private fun DeviceSelectionContent(
    uiState: BleSelectionUiState,
    onDeviceClick: (com.app.keyboard.ble.model.BleDevice) -> Unit,
    onCancelConnecting: () -> Unit,
    onRetryScan: () -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            InfoCard(
                isBluetoothEnabled = uiState.isBluetoothEnabled,
                statusMessage = uiState.statusMessage,
                isScanning = uiState.scanState is BleScanState.Scanning,
            )
        }

        item {
            ScanHeader(
                scanState = uiState.scanState,
                deviceCount = uiState.devices.size,
            )
        }

        if (uiState.devices.isEmpty()) {
            item {
                EmptyDeviceView(
                    isScanning = uiState.scanState is BleScanState.Scanning,
                    onRetryScan = onRetryScan,
                )
            }
        } else {
            items(uiState.devices, key = { it.id }) { device ->
                DeviceItemView(
                    device = device,
                    modifier = Modifier.clickable { onDeviceClick(device) },
                )
            }
        }
    }

    val connectingState = uiState.connectionState
    if (connectingState is BleConnectionState.Connecting) {
        LoadingDialog(
            title = "正在连接",
            message = "正在与 ${connectingState.device.name} 建立 BLE 连接…",
            onCancel = onCancelConnecting,
        )
    }
}

@Composable
private fun InfoCard(
    isBluetoothEnabled: Boolean,
    statusMessage: String?,
    isScanning: Boolean,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = infoCardBackground),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "ℹ", color = MaterialTheme.colorScheme.primary, fontSize = 18.sp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "使用说明",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (isBluetoothEnabled) {
                        "请确保外设已进入配对/广播模式，点击设备卡片即可连接。"
                    } else {
                        "请先开启手机蓝牙后再扫描设备。"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isBluetoothEnabled) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )
                if (isScanning) {
                    Text(
                        text = "● 正在扫描附近设备…",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                statusMessage?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScanHeader(
    scanState: BleScanState,
    deviceCount: Int,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "可用设备",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (scanState is BleScanState.Scanning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Text(
                text = "$deviceCount 台",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** 空状态：扫描动画 + 引导文案 */
@Composable
private fun EmptyDeviceView(
    isScanning: Boolean,
    onRetryScan: () -> Unit,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "scan_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 40.dp, horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .alpha(if (isScanning) pulseAlpha else 0.6f)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f),
                            ),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "⎘", fontSize = 32.sp, color = MaterialTheme.colorScheme.primary)
            }

            Text(
                text = if (isScanning) "正在搜索附近设备…" else "暂未发现设备",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = if (isScanning) {
                    "请保持外设处于可发现状态"
                } else {
                    "点击右上角「刷新」重新扫描"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            if (!isScanning) {
                Spacer(modifier = Modifier.height(4.dp))
                FilledTonalButton(onClick = onRetryScan) {
                    Text("开始扫描")
                }
            }
        }
    }
}
