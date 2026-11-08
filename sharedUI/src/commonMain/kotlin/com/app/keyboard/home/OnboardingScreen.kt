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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.keyboard.prefs.AppPreferences
import kotlinx.coroutines.delay

/**
 * 初次安装引导（三页 pager，对齐 bluke-main OnboardingScreen）。
 *
 * @param prefs 偏好存储，用于写入 has_seen_onboarding
 * @param requestPermissions 平台回调：触发系统权限弹窗
 * @param checkPermissions 平台回调：当前权限是否已授予
 * @param onComplete 引导完成，进入主界面
 */
@Composable
fun OnboardingScreen(
    prefs: AppPreferences,
    requestPermissions: () -> Unit,
    checkPermissions: () -> Boolean,
    onComplete: () -> Unit,
) {
    val colors = LocalHomeColors.current
    var currentPage by remember { mutableIntStateOf(0) }
    var permissionsGranted by remember { mutableStateOf(checkPermissions()) }
    var permissionAttempts by remember { mutableIntStateOf(0) }
    var timer by remember { mutableIntStateOf(5) }

    // 权限页每 500ms 刷新一次授权状态（用户可能从设置返回）
    LaunchedEffect(currentPage) {
        if (currentPage == 1) {
            while (true) {
                permissionsGranted = checkPermissions()
                delay(500)
            }
        }
    }

    // 第三页 5 秒倒计时
    LaunchedEffect(currentPage) {
        if (currentPage == 2) {
            timer = 5
            while (timer > 0) {
                delay(1000)
                timer--
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(24.dp),
    ) {
        // 内容区
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            when (currentPage) {
                0 -> WelcomePage(colors)
                1 -> PermissionsPage(colors, permissionsGranted, permissionAttempts)
                2 -> ConnectionGuidePage(colors)
            }
        }

        // 分页指示器
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(3) { i ->
                val selected = currentPage == i
                Box(
                    modifier = Modifier
                        .padding(6.dp)
                        .size(if (selected) 20.dp else 10.dp)
                        .clip(if (selected) RoundedCornerShape(percent = 50) else CircleShape)
                        .background(
                            if (selected) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.3f),
                        )
                        .clickable { currentPage = i },
                )
            }
        }

        // 主按钮
        val buttonText = when (currentPage) {
            0 -> "Let's Start"
            1 -> if (permissionsGranted) "Continue" else "Grant Permissions"
            else -> if (timer > 0) "Let's go (${timer}s)" else "Let's go"
        }
        val buttonEnabled = currentPage != 2 || timer <= 0

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (buttonEnabled) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.3f),
                )
                .clickable(enabled = buttonEnabled) {
                    when (currentPage) {
                        1 -> {
                            if (!permissionsGranted) {
                                permissionAttempts++
                                requestPermissions()
                            } else {
                                currentPage = 2
                            }
                        }
                        2 -> {
                            prefs.putBoolean("has_seen_onboarding", true)
                            onComplete()
                        }
                        else -> currentPage++
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                buttonText,
                color = if (buttonEnabled) colors.onPrimary else colors.onSurfaceVariant,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun WelcomePage(colors: HomeColors) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(100.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(colors.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                HomeIcons.Bluetooth,
                contentDescription = null,
                tint = colors.onPrimaryContainer,
                modifier = Modifier.size(52.dp),
            )
        }
        Spacer(Modifier.height(28.dp))
        Text(
            "Bluke",
            color = colors.onSurface,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            "Turn your phone into a wireless Bluetooth keyboard for your PC, Mac, or Smart TV.",
            color = colors.onSurfaceVariant,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PermissionsPage(colors: HomeColors, granted: Boolean, attempts: Int) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            "Permissions Needed",
            color = colors.onSurface,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "To act as a keyboard and connect to your devices, we need the following permissions.",
            color = colors.onSurfaceVariant,
            fontSize = 14.sp,
        )
        Spacer(Modifier.height(24.dp))

        PermissionRow(
            colors = colors,
            icon = HomeIcons.Bluetooth,
            title = "Bluetooth",
            subtitle = "Connect to devices as a keyboard.",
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
                    "All permissions granted!",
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
                        "Permissions missing",
                        color = colors.onErrorContainer,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "If you denied the prompt, enable permissions in Settings.",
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

@Composable
private fun ConnectionGuidePage(colors: HomeColors) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
    ) {
        Text(
            "How to Connect",
            color = colors.onSurface,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(20.dp))

        GuideSection(
            colors = colors,
            title = "New Device",
            steps = listOf(
                "Scan for devices from this app.",
                "Tap 'Connect' on your target device.",
                "Accept the pairing prompt on both devices.",
            ),
        )
        Spacer(Modifier.height(20.dp))
        GuideSection(
            colors = colors,
            title = "Existing Device",
            steps = listOf(
                "Locate your device under 'Paired Devices'.",
                "Tap 'Connect'.",
                "If connection fails, unpair on both devices and retry.",
            ),
        )
    }
}

@Composable
private fun GuideSection(colors: HomeColors, title: String, steps: List<String>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceVariant.copy(alpha = 0.5f))
            .padding(16.dp),
    ) {
        Text(title, color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        steps.forEachIndexed { i, step ->
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    "${i + 1}.",
                    color = colors.primary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(8.dp))
                Text(step, color = colors.onSurfaceVariant, fontSize = 14.sp)
            }
            if (i < steps.lastIndex) Spacer(Modifier.height(8.dp))
        }
    }
}
