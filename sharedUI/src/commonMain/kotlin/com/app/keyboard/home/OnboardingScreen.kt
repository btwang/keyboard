// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.keyboard.prefs.AppPreferences
import kotlinx.coroutines.delay
import com.app.keyboard.i18n.t

/**
 * 首次启动只保留蓝牙授权页（原来的欢迎页与连接指引页已移除）。
 *
 * 首装必看这一页：未授权时显示「授予权限」按钮；授权成功后自动进入键盘主界面，无需再点。
 *
 * @param prefs 偏好存储，用于写入 has_seen_onboarding
 * @param requestPermissions 平台回调：触发系统权限弹窗
 * @param checkPermissions 平台回调：当前权限是否已授予
 * @param onComplete 授权完成，进入主界面
 */
@Composable
fun OnboardingScreen(
    prefs: AppPreferences,
    requestPermissions: () -> Unit,
    checkPermissions: () -> Boolean,
    onComplete: () -> Unit,
) {
    remember { com.app.keyboard.i18n.LocaleState.load(prefs.getString(com.app.keyboard.prefs.PrefKeys.LANGUAGE)) }
    val colors = LocalHomeColors.current
    var permissionsGranted by remember { mutableStateOf(checkPermissions()) }
    var permissionAttempts by remember { mutableIntStateOf(0) }
    var completed by remember { mutableStateOf(false) }

    fun finish() {
        if (completed) return
        completed = true
        prefs.putBoolean("has_seen_onboarding", true)
        onComplete()
    }

    // 每 500ms 刷新授权状态（用户可能从系统设置返回，或系统弹窗刚同意）
    LaunchedEffect(Unit) {
        while (true) {
            permissionsGranted = checkPermissions()
            delay(500)
        }
    }

    // 授权完成即自动进入键盘主界面，无需再点一次
    LaunchedEffect(permissionsGranted) {
        if (permissionsGranted) {
            delay(300)
            finish()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(24.dp),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(top = 40.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            PermissionsPage(colors, permissionsGranted, permissionAttempts)
        }

        if (!permissionsGranted) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.primary)
                    .clickable {
                        permissionAttempts++
                        requestPermissions()
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    t("授予权限", "Grant Permissions"),
                    color = colors.onPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun PermissionsPage(colors: HomeColors, granted: Boolean, attempts: Int) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            t("需要以下权限", "Permissions Needed"),
            color = colors.onSurface,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            t("要作为键盘连接你的设备，需要授予以下权限。", "To act as a keyboard and connect to your devices, we need the following permissions."),
            color = colors.onSurfaceVariant,
            fontSize = 14.sp,
        )
        Spacer(Modifier.height(24.dp))

        PermissionRow(
            colors = colors,
            icon = HomeIcons.Bluetooth,
            title = t("蓝牙", "Bluetooth"),
            subtitle = t("以键盘身份连接设备。", "Connect to devices as a keyboard."),
            granted = granted,
        )

        Spacer(Modifier.height(20.dp))

        if (granted) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.tertiaryContainer)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(HomeIcons.Check, null, tint = colors.onTertiaryContainer)
                Spacer(Modifier.width(12.dp))
                Text(
                    t("权限已全部授予！", "All permissions granted!"),
                    color = colors.onTertiaryContainer,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        } else if (attempts > 0) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.errorContainer)
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(HomeIcons.Warning, null, tint = colors.onErrorContainer)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        t("权限未授予完整", "Permissions missing"),
                        color = colors.onErrorContainer,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    t("如果之前拒绝了授权，请到系统设置里手动开启。", "If you denied the prompt, enable permissions in Settings."),
                    color = colors.onErrorContainer,
                    fontSize = 13.sp,
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    colors: HomeColors,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceVariant.copy(alpha = 0.5f))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = colors.primary)
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = colors.onSurfaceVariant, fontSize = 13.sp)
        }
        if (granted) {
            Icon(HomeIcons.Check, null, tint = colors.primary)
        }
    }
}
