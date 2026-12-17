// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.keyboard.ble.BleDeviceSelectionController
import com.app.keyboard.ble.model.BleConnectionState
import com.app.keyboard.ble.model.connectedDeviceName

@Composable
fun BleBenchScreen(
    controller: BleDeviceSelectionController,
    onExit: () -> Unit,
) {
    val state by controller.benchmarkState.collectAsState()
    val uiState by controller.uiState.collectAsState()
    val isConnected = uiState.connectionState is BleConnectionState.Connected

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        // 连接状态卡片
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = LocalHomeColors.current.surface,
            ),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "BLE 连接",
                    style = MaterialTheme.typography.titleMedium,
                    color = LocalHomeColors.current.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                BenchmarkRow("状态", if (isConnected) "已连接" else "未连接")
                if (isConnected) {
                    BenchmarkRow("设备", uiState.connectedDeviceName() ?: "—")
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (isConnected) {
                        Button(onClick = { controller.disconnect() }) {
                            Text("断开连接")
                        }
                    } else {
                        Button(onClick = { controller.startScan() }) {
                            Text("扫描设备")
                        }
                    }
                }

                // 已配对设备
                val bonded = uiState.bondedDevices.filter { !isConnected }
                if (bonded.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "PAIRED DEVICES (${bonded.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalHomeColors.current.onSurface.copy(alpha = 0.6f),
                    )
                    Spacer(Modifier.height(4.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        bonded.forEach { device ->
                            DeviceRow(
                                device = device,
                                connectionState = uiState.connectionState,
                                showMac = true,
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                onAction = { controller.connect(device) },
                            )
                        }
                    }
                }

                // 扫描发现的设备
                val discovered = uiState.devices.filter { !isConnected && !uiState.bondedDevices.any { b -> b.id == it.id } }
                if (discovered.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "DISCOVERED (${discovered.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalHomeColors.current.onSurface.copy(alpha = 0.6f),
                    )
                    Spacer(Modifier.height(4.dp))
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = LocalHomeColors.current.background,
                        ),
                    ) {
                        LazyColumn(modifier = Modifier.padding(4.dp)) {
                            items(discovered) { device ->
                                DeviceRow(
                                    device = device,
                                    connectionState = uiState.connectionState,
                                    showMac = true,
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                    onAction = {
                                        controller.stopScan()
                                        controller.connect(device)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // 状态卡片
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = LocalHomeColors.current.surface,
            ),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "压力测试",
                    style = MaterialTheme.typography.titleLarge,
                    color = LocalHomeColors.current.onSurface,
                )
                Spacer(Modifier.height(12.dp))
                BenchmarkRow("状态", if (state.running) "运行中" else "已停止")
                BenchmarkRow("发送方式", state.writeType.ifEmpty { "—" })
                BenchmarkRow("已发包数", "${state.sentCount}")
                BenchmarkRow("BLE 写入延迟", formatMs(state.avgLatencyMs))
                BenchmarkRow("端到端延迟 E2E", formatMs(state.avgE2eLatencyMs))
                BenchmarkRow("ACK 匹配", "${state.ackCount} / ${state.sentCount}")
                BenchmarkRow("Notify 接收", "${state.notifyCount}")
                if (state.lastNotifyHex.isNotEmpty()) {
                    BenchmarkRow("最近 Notify", state.lastNotifyHex)
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // 开始/停止按钮
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            if (state.running) {
                Button(
                    onClick = { controller.stopBenchmark() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("停止测试")
                }
            } else {
                Button(
                    onClick = { controller.startBenchmark() },
                    enabled = isConnected,
                ) {
                    Text("开始测试")
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // 发送日志
        Text(
            "发送日志（最近 50 条）",
            style = MaterialTheme.typography.titleMedium,
            color = LocalHomeColors.current.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp),
            colors = CardDefaults.cardColors(
                containerColor = LocalHomeColors.current.background,
            ),
        ) {
            LazyColumn(modifier = Modifier.padding(8.dp)) {
                items(state.recentLogs.reversed()) { log ->
                    Text(
                        log,
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalHomeColors.current.onSurface.copy(alpha = 0.8f),
                        modifier = Modifier.padding(vertical = 1.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun BenchmarkRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = LocalHomeColors.current.onSurface.copy(alpha = 0.7f),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = LocalHomeColors.current.onSurface,
        )
    }
}

private fun formatMs(ms: Double): String {
    if (ms <= 0) return "—"
    val rounded = (ms * 10).toInt() / 10.0
    return "$rounded ms"
}
