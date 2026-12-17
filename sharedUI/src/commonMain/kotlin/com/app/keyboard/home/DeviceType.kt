// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.app.keyboard.ble.model.BleDevice

/**
 * 设备分类（对齐旧版：DeviceType），决定设备行图标与配色。
 */
enum class DeviceType(
    val icon: ImageVector,
    val bgColor: Color,
    val tintColor: Color,
    val acceptsInput: Boolean,
) {
    COMPUTER(HomeIcons.Laptop, Color(0xFFE8DDFF), Color(0xFF65558F), true),
    PHONE(HomeIcons.Phone, Color(0xFFD6F0FF), Color(0xFF006494), true),
    TV(HomeIcons.Tv, Color(0xFFE0F7FA), Color(0xFF006064), true),
    AUDIO(HomeIcons.Headphones, Color(0xFFFBE7E9), Color(0xFFC00021), false),
    MOUSE(HomeIcons.Mouse, Color(0xFFFFD8E4), Color(0xFFB11E4C), false),
    GAMEPAD(HomeIcons.Headphones, Color(0xFFFFE9A6), Color(0xFF7D5200), false),
    WATCH(HomeIcons.Watch, Color(0xFFF3EDF7), Color(0xFF65558F), false),
    DEFAULT(HomeIcons.Bluetooth, Color(0xFFE2F1FF), Color(0xFF0F5A9E), true),
}

/**
 * 按设备名称关键字 + 蓝牙主设备类分类（对齐旧版：classifyDevice）。
 * 共享层用整数常量判断 majorClass，避免直接依赖 android.bluetooth.BluetoothClass。
 */
fun classifyDevice(device: BleDevice): DeviceType {
    val n = device.name.lowercase()
    val majorClass = device.majorClass

    // 蓝牙主设备类常量（BluetoothClass.Device.Major）
    val majorComputer = 256
    val majorPhone = 512
    val majorAudioVideo = 1024
    val majorPeripheral = 1280
    val majorWearable = 1792
    val majorToy = 2048

    val isGamepadName = n.contains("controller") || n.contains("gamepad") ||
        n.contains("xbox") || n.contains("playstation") || n.contains("ps4") ||
        n.contains("ps5") || n.contains("switch") || n.contains("joycon") ||
        n.contains("nintendo")

    // 1. 外设类（鼠标/键盘/指针）
    val isPeripheralName = n.contains("mouse") || n.contains("atk") || n.contains("g305") ||
        n.contains("trackpad") || n.contains("pointer") || n.contains("mx master") ||
        n.contains("keyboard") || n.contains("keycap") || n.contains("stylus")
    if (isPeripheralName || majorClass == majorPeripheral) {
        return if (isGamepadName) DeviceType.GAMEPAD else DeviceType.MOUSE
    }

    // 2. 游戏手柄
    if (isGamepadName || n.contains("game") || majorClass == majorToy) {
        return DeviceType.GAMEPAD
    }

    // 3. 电视（电视属于 AUDIO_VIDEO 大类，需在音频之前用名称/小类判断）
    val isTvName = n.contains("tv") || n.contains("television") || n.contains("shield") ||
        n.contains("chromecast") || n.contains("firestick") || n.contains("roku") ||
        n.contains("tizen") || n.contains("webos") || n.contains("bravia") ||
        n.contains("mibox") || n.contains("mi box")
    if (isTvName) {
        return DeviceType.TV
    }

    // 4. 音频设备
    val isAudioName = n.contains("buds") || n.contains("ear") || n.contains("headphone") ||
        n.contains("headset") || n.contains("audio") || n.contains("speaker") ||
        n.contains("sound") || n.contains("music") || n.contains("cmf") ||
        n.contains("soundcore") || n.contains("airpods") || n.contains("edifier") ||
        n.contains("jabra") || n.contains("bose") || n.contains("beats") ||
        n.contains("sennheiser") || n.contains("soundpeats") || n.contains("freebuds")
    if (isAudioName || majorClass == majorAudioVideo) {
        return DeviceType.AUDIO
    }

    // 5. 可穿戴
    val isWearableName = n.contains("watch") || n.contains("wear") || n.contains("fitbit") ||
        n.contains("band") || n.contains("garmin") || n.contains("wearable")
    if (isWearableName || majorClass == majorWearable) {
        return DeviceType.WATCH
    }

    // 6. 电脑
    val isComputerName = n.contains("laptop") || n.contains("pc") || n.contains("computer") ||
        n.contains("desktop") || n.contains("mac") || n.contains("linux") ||
        n.contains("windows") || n.contains("host")
    if (isComputerName || majorClass == majorComputer) {
        return DeviceType.COMPUTER
    }

    // 7. 手机
    val isPhoneName = n.contains("phone") || n.contains("galaxy") || n.contains("iphone") ||
        n.contains("pixel") || n.contains("oneplus") || n.contains("xiaomi") ||
        n.contains("redmi") || n.contains("mobile") || n.contains("tablet")
    if (isPhoneName || majorClass == majorPhone) {
        return DeviceType.PHONE
    }

    return DeviceType.DEFAULT
}

/** 没有广播名的设备。平台层会把空名称写成 Unknown Device。 */
fun BleDevice.isUnnamed(): Boolean {
    val trimmed = name.trim()
    return trimmed.isEmpty() ||
        trimmed.equals("Unknown Device", ignoreCase = true) ||
        trimmed.equals("Unknown", ignoreCase = true) ||
        trimmed.equals("Unnamed Device", ignoreCase = true)
}

/** 设置里的设备列表过滤。活动连接不走这里，避免正在连的设备消失。 */
fun BleDevice.passesDeviceListFilter(hideUnknown: Boolean, hideUnlikely: Boolean): Boolean {
    if (hideUnknown && isUnnamed()) return false
    if (hideUnlikely && !classifyDevice(this).acceptsInput) return false
    return true
}
