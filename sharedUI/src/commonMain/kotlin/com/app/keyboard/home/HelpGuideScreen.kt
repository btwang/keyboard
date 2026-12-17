// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.app.keyboard.i18n.t

@Composable
fun HelpGuideScreen() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        StepSection(
            icon = HomeIcons.Bluetooth,
            title = t("连接新主机", "Connect a new host"),
            steps = listOf(
                t("先让电脑、电视、平板或手机在各自的蓝牙设置里处于可被发现状态。", "Make the computer, TV, tablet, or phone visible in its Bluetooth settings."),
                t("在应用里扫描，然后点击主机名称。", "Scan in this app and tap the host name."),
                t("在两端确认配对弹窗。", "Accept the matching pairing prompt on both devices."),
                t("等状态点变绿后再发送按键。", "Wait for the status dot to turn green before sending input."),
            ),
        )
        StepSection(
            icon = HomeIcons.BluetoothConnected,
            title = t("修复失效的配对", "Repair a stale pairing"),
            steps = listOf(
                t("在本机蓝牙设置里忽略该主机。", "Forget the host in this phone's Bluetooth settings."),
                t("在主机蓝牙设置里移除本应用或本机。", "Remove this app or this phone from the host's Bluetooth settings."),
                t("两端各关开一次蓝牙，然后从本应用重新配对。", "Toggle Bluetooth on both sides, then pair again from this app."),
                t("仅重装应用不会清除主机缓存的 HID 布局。", "Reinstalling this app alone does not clear the host's cached HID layout."),
            ),
        )
        StepSection(
            icon = HomeIcons.Warning,
            title = t("配对被拒绝", "Pairing was refused"),
            isWarning = true,
            steps = listOf(
                t("被拒绝说明主机或本机拒绝了这次请求，并不能证明不支持 HID。", "A refusal means the host or phone rejected the request; it does not prove HID is unsupported."),
                t("重试一次，并在两端确认每一个弹窗。", "Retry once and accept every prompt on both devices."),
                t("如果仍然失败，按上面的完整修复步骤处理。", "If it repeats, use the full repair steps above."),
            ),
        )
        StepSection(
            icon = HomeIcons.ErrorOutline,
            title = t("手柄与浏览器游戏", "Controller and browser games"),
            isWarning = true,
            steps = listOf(
                t("Windows/Linux 游戏选「原生」，安卓游戏选「安卓」，浏览器游戏忽略方向键时选「网页」。", "Choose Native for Windows/Linux games, Android for Android games, or Web when a browser game ignores directions."),
                t("点手柄模式按钮可在 原生 / 安卓 / 网页 之间轮换，长按可进入手柄兼容性设置。所有模式切换即时生效、无需重连。升级到共享手柄描述符后，请在两端各忽略设备并重新配对一次；之后切换模式不必再配对。", "Tap the controller mode button to cycle Native / Android / Web. Hold it to open Controller compatibility settings. All modes switch live without reconnecting. After updating to the shared controller descriptor, forget both devices and pair again once; subsequent mode switches need no re-pairing."),
                t("在 Steam 中请在 Steam 输入里启用手柄，并用 Steam 的手柄测试或系统的手柄面板确认。", "For Steam, enable the controller in Steam Input and verify it in Steam's controller test or the operating system's game-controller panel."),
                t("这是一块通用 HID 手柄，并非 Xbox XInput 设备。部分较新的 Windows 游戏在没有兼容层时只认 XInput。", "This app presents a generic HID gamepad, not an Xbox XInput device. Some newer Windows games accept only XInput without a compatibility layer."),
            ),
        )
        StepSection(
            icon = HomeIcons.Warning,
            title = t("平台限制", "Platform limitations"),
            steps = listOf(
                t("能否使用取决于手机固件是否开放安卓的蓝牙 HID 设备角色。", "Support depends on the phone firmware exposing Android's Bluetooth HID Device role."),
                t("Apple 设备可能可以配对，但会限制复合键盘、指针或手柄功能，具体表现随 iOS/iPadOS 版本不同。", "Apple hosts may pair but can restrict composite keyboard, pointer, or gamepad functions; behavior varies by iOS/iPadOS release."),
                t("阻止主机接管音频只是针对 Linux 的尽力兼容手段，可能被主机或手机固件改回。", "Host audio routing prevention is a best-effort workaround for Linux and may be undone by the host or phone firmware."),
                t("如果安卓反复拒绝 HID 注册，请点一次「重试」。只有在注册尝试次数用尽后才会显示不兼容设备提示。", "If Android repeatedly rejects HID registration, use Retry once. The incompatible-device screen appears only after the registration attempt ceiling."),
            ),
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun StepSection(
    icon: ImageVector,
    title: String,
    steps: List<String>,
    isWarning: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isWarning)
            LocalHomeColors.current.errorContainer.copy(alpha = 0.5f)
        else
            LocalHomeColors.current.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (isWarning) LocalHomeColors.current.error
                            else LocalHomeColors.current.primary,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isWarning) LocalHomeColors.current.onError
                        else LocalHomeColors.current.onPrimary,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.width(16.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isWarning)
                        LocalHomeColors.current.onErrorContainer
                    else
                        LocalHomeColors.current.onSurface,
                )
            }
            Spacer(Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                steps.forEachIndexed { index, step ->
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isWarning)
                                        LocalHomeColors.current.error.copy(alpha = 0.2f)
                                    else
                                        LocalHomeColors.current.primary.copy(alpha = 0.2f),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isWarning)
                                    LocalHomeColors.current.error
                                else
                                    LocalHomeColors.current.primary,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LocalHomeColors.current.onSurfaceVariant,
                            modifier = Modifier.padding(top = 1.dp),
                        )
                    }
                }
            }
        }
    }
}
