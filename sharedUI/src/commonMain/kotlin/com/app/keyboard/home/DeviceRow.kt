// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.keyboard.ble.model.BleConnectionState
import com.app.keyboard.ble.model.BleDevice
import com.app.keyboard.i18n.t

@Composable
fun DeviceRow(
    device: BleDevice,
    connectionState: BleConnectionState,
    showMac: Boolean,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(28.dp),
    onAction: () -> Unit,
) {
    val deviceType = classifyDevice(device)

    // 用密封连接状态精确判断本行处于哪种状态
    val stateDevice = when (connectionState) {
        is BleConnectionState.Connecting -> connectionState.device
        is BleConnectionState.Connected -> connectionState.device
        is BleConnectionState.Failed -> connectionState.device
        is BleConnectionState.Disconnecting -> connectionState.device
        BleConnectionState.Idle -> null
    }
    val isThis = stateDevice?.id == device.id
    val isConnected = connectionState is BleConnectionState.Connected && isThis
    val isWorking = isThis && (
        connectionState is BleConnectionState.Connecting ||
            connectionState is BleConnectionState.Disconnecting
        )
    val isError = connectionState is BleConnectionState.Failed && isThis

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (isConnected) LocalHomeColors.current.primaryContainer
                else LocalHomeColors.current.surfaceVariant.copy(alpha = 0.5f),
            )
            .clickable(
                enabled = !isWorking,
                onClick = onAction,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    if (isConnected) LocalHomeColors.current.surface
                    else deviceType.bgColor,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (isWorking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = if (isConnected) LocalHomeColors.current.onPrimaryContainer
                    else LocalHomeColors.current.primary,
                )
            } else {
                Icon(
                    imageVector = deviceType.icon,
                    contentDescription = device.name,
                    tint = if (isConnected) LocalHomeColors.current.onPrimaryContainer
                    else if (isError) LocalHomeColors.current.error
                    else deviceType.tintColor,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.width(16.dp))

        Box(Modifier.weight(1f)) {
            Column {
                Text(
                    text = device.name,
                    color = if (isConnected) LocalHomeColors.current.onPrimaryContainer
                    else LocalHomeColors.current.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                if (showMac) {
                    Text(
                        text = device.id,
                        color = if (isConnected)
                            LocalHomeColors.current.onPrimaryContainer.copy(alpha = 0.7f)
                        else LocalHomeColors.current.onSurfaceVariant,
                        // 显式等宽样式，letterSpacing 置 0 让冒号两侧间距均匀、不松散
                        style = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = 0.sp,
                        ),
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))

        Button(
            onClick = onAction,
            enabled = !isWorking,
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            colors = when {
                isConnected -> ButtonDefaults.buttonColors(
                    containerColor = LocalHomeColors.current.error,
                    contentColor = LocalHomeColors.current.onError,
                )
                isWorking -> ButtonDefaults.buttonColors(
                    containerColor = LocalHomeColors.current.surfaceVariant,
                    contentColor = LocalHomeColors.current.onSurfaceVariant,
                )
                else -> ButtonDefaults.buttonColors(
                    containerColor = LocalHomeColors.current.primaryContainer,
                    contentColor = LocalHomeColors.current.onPrimaryContainer,
                )
            },
        ) {
            Icon(
                imageVector = if (isConnected) HomeIcons.Close else HomeIcons.Play,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                if (isConnected) t("断开", "Disconnect") else t("连接", "Connect"),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

/**
 * 连续卡片的分段圆角：首行顶部 28dp、末行底部 28dp，中间行 4dp，
 * 配合 2dp 行间距让整组设备视觉上拼成一张卡片。
 */
internal fun listShape(index: Int, lastIndex: Int): RoundedCornerShape {
    val top = if (index == 0) 28.dp else 4.dp
    val bottom = if (index == lastIndex) 28.dp else 4.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}
