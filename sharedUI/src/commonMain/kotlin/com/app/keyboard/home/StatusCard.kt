package com.app.keyboard.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.keyboard.ble.model.BleSelectionUiState

/**
 * bluke-main 深色配色。
 *
 * 默认值对齐 Theme.kt 静态 DarkColorScheme；Android 12+ 可通过
 * [platformHomeColors] 用 Material You 动态配色覆盖（与 bluke-main 行为一致）。
 */
class HomeColors(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val green: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val outline: Color,
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
) {
    val card: Color get() = surfaceVariant
    val cardLight: Color get() = surfaceVariant
    val textPrimary: Color get() = onSurface
    val textSecondary: Color get() = onSurfaceVariant

    companion object {
        val Default: HomeColors = HomeColors(
            background = Color(0xFF141218),
            surface = Color(0xFF141218),
            surfaceVariant = Color(0xFF2B2930),
            primary = Color(0xFF0A3D91),
            onPrimary = Color.White,
            primaryContainer = Color(0xFF08265a),
            onPrimaryContainer = Color(0xFFd4e3ff),
            secondaryContainer = Color(0xFF4A4458),
            onSecondaryContainer = Color(0xFFE8DEF8),
            tertiaryContainer = Color(0xFF5B4427),
            onTertiaryContainer = Color(0xFFF3E0C0),
            green = Color(0xFF4CAF50),
            onSurface = Color(0xFFE6E0E9),
            onSurfaceVariant = Color(0xFFCBC4D0),
            outline = Color(0xFF938F99),
            error = Color(0xFFB3261E),
            onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFF8C1D18),
            onErrorContainer = Color(0xFFF9DEDC),
        )

        val Light: HomeColors = HomeColors(
            background = Color(0xFFFFFBFE),
            surface = Color(0xFFFFFBFE),
            surfaceVariant = Color(0xFFE7E0EC),
            primary = Color(0xFF0A3D91),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFD4E3FF),
            onPrimaryContainer = Color(0xFF001C3B),
            secondaryContainer = Color(0xFFE8DEF8),
            onSecondaryContainer = Color(0xFF1D192B),
            tertiaryContainer = Color(0xFFFFD8E4),
            onTertiaryContainer = Color(0xFF31111D),
            green = Color(0xFF2E7D32),
            onSurface = Color(0xFF1C1B1F),
            onSurfaceVariant = Color(0xFF49454F),
            outline = Color(0xFF79747E),
            error = Color(0xFFB3261E),
            onError = Color.White,
            errorContainer = Color(0xFFF9DEDC),
            onErrorContainer = Color(0xFF410E0B),
        )
    }

    fun recolorPrimary(primary: Color): HomeColors = HomeColors(
        background = background,
        surface = surface,
        surfaceVariant = surfaceVariant,
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primary.copy(alpha = 0.35f),
        onPrimaryContainer = onPrimaryContainer,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        green = green,
        onSurface = onSurface,
        onSurfaceVariant = onSurfaceVariant,
        outline = outline,
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
    )
}

/** 当前生效的配色（Android 动态色或静态默认）。 */
val LocalHomeColors = androidx.compose.runtime.staticCompositionLocalOf { HomeColors.Default }

/**
 * 顶部状态卡片（对齐 bluke-main StatusHeaderCard）。
 */
@Composable
fun StatusCard(
    uiState: BleSelectionUiState,
    onToggleScan: () -> Unit,
) {
    val isScanning = uiState.scanState is com.app.keyboard.ble.model.BleScanState.Scanning
    val isConnected = uiState.connectionState is com.app.keyboard.ble.model.BleConnectionState.Connected

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(LocalHomeColors.current.surfaceVariant.copy(alpha = 0.5f))
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(LocalHomeColors.current.surface),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = HomeIcons.Bluetooth,
                    contentDescription = "Bluetooth",
                    tint = LocalHomeColors.current.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(
                    text = if (isScanning) "Scanning..." else "Ready to Scan",
                    color = LocalHomeColors.current.onSurface,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Scan nearby devices",
                    color = LocalHomeColors.current.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(LocalHomeColors.current.surface.copy(alpha = 0.5f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isConnected) LocalHomeColors.current.green else LocalHomeColors.current.primary),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        isConnected -> "Connected"
                        isScanning -> "Scanning"
                        uiState.isBluetoothEnabled -> "Ready"
                        else -> "Offline"
                    },
                    color = LocalHomeColors.current.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            ScanButton(isScanning = isScanning, onClick = onToggleScan)
        }
    }
}

@Composable
private fun ScanButton(isScanning: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(
                if (isScanning) LocalHomeColors.current.errorContainer
                else LocalHomeColors.current.primaryContainer,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Icon(
            imageVector = if (isScanning) HomeIcons.Close else HomeIcons.Play,
            contentDescription = if (isScanning) "Stop" else "Scan",
            tint = if (isScanning) LocalHomeColors.current.onErrorContainer
            else LocalHomeColors.current.onPrimaryContainer,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = if (isScanning) "Stop" else "Scan",
            color = if (isScanning) LocalHomeColors.current.onErrorContainer
            else LocalHomeColors.current.onPrimaryContainer,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
