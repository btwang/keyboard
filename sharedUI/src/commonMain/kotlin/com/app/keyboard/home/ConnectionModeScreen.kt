// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.keyboard.ble.model.ScanFilter
import com.app.keyboard.i18n.t
import com.app.keyboard.prefs.AppPreferences
import com.app.keyboard.prefs.PrefKeys

/**
 * 连接方式：BLE（只连 XP_ 外设，默认） / 经典蓝牙 HID（不过滤名称，可连电脑）。
 *
 * 切换后立即写入偏好并同步 [ScanFilter]，扫描/已配对列表即时重算，无需重启。
 */
@Composable
fun ConnectionModeScreen(prefs: AppPreferences) {
    var classic by remember {
        mutableStateOf(prefs.getString(PrefKeys.CONNECT_MODE) == PrefKeys.CONNECT_MODE_CLASSIC)
    }

    fun apply(useClassic: Boolean) {
        classic = useClassic
        prefs.putString(
            PrefKeys.CONNECT_MODE,
            if (useClassic) PrefKeys.CONNECT_MODE_CLASSIC else PrefKeys.CONNECT_MODE_BLE,
        )
        ScanFilter.setRestrict(!useClassic)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.height(8.dp))

        SettingsCardGroup(
            title = t("蓝牙连接方式", "Bluetooth connection"),
            items = listOf(
                SettingsItemData(
                    title = "BLE",
                    subtitle = t(
                        "只扫描并显示 XP_ 开头的蓝牙外设（默认）",
                        "Scan and show only devices whose name starts with XP_ (default)",
                    ),
                    icon = { Icon(HomeIcons.Bluetooth, null, tint = LocalHomeColors.current.primary) },
                    action = {
                        Switch(checked = !classic, onCheckedChange = { if (it) apply(false) })
                    },
                    onClick = { if (classic) apply(false) },
                ),
                SettingsItemData(
                    title = t("经典蓝牙 HID", "Classic Bluetooth HID"),
                    subtitle = t(
                        "取消名称过滤，可扫描并连接电脑、电视等经典/双模设备",
                        "Remove the name filter so computers, TVs and other classic/dual-mode hosts can be found and paired",
                    ),
                    icon = { Icon(HomeIcons.BluetoothConnected, null, tint = LocalHomeColors.current.primary) },
                    action = {
                        Switch(checked = classic, onCheckedChange = { if (it) apply(true) })
                    },
                    onClick = { if (!classic) apply(true) },
                ),
            ),
        )

        SettingsCardGroup(
            title = t("说明", "Notes"),
            items = listOf(
                SettingsItemData(
                    title = if (isIosPlatform()) {
                        t("iOS 仅支持 BLE 通道", "iOS only supports the BLE channel")
                    } else {
                        t("经典 HID 需要 Android 9 及以上", "Classic HID requires Android 9 or later")
                    },
                    subtitle = if (isIosPlatform()) {
                        t(
                            "iOS 没有系统级经典 HID，选择经典 HID 只会取消名称过滤。",
                            "iOS has no system-level classic HID, so choosing Classic HID only removes the name filter.",
                        )
                    } else {
                        t(
                            "配对电脑时请先在电脑端打开蓝牙并允许被发现；连接成功后可像实体键盘一样输入。",
                            "Make the computer discoverable before pairing. Once connected it types like a physical keyboard.",
                        )
                    },
                ),
            ),
        )

        Spacer(Modifier.height(32.dp))
    }
}
