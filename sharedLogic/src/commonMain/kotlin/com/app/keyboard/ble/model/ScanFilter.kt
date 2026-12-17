// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble.model

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 扫描结果名称过滤开关。
 *
 * - BLE 模式（默认）：只显示本项目 XP_ 前缀的外设，避免列表里混入耳机、鼠标等无关设备。
 * - 经典蓝牙 HID 模式：关闭过滤，才能看到电脑、电视等经典/双模主设备并与其配对。
 */
object ScanFilter {

    /** true = 只保留 XP_ 前缀设备 */
    val restrictToTargetPrefix: MutableStateFlow<Boolean> = MutableStateFlow(true)

    fun setRestrict(value: Boolean) {
        restrictToTargetPrefix.value = value
    }
}

/** 当前过滤规则下该名称是否应出现在扫描/已配对列表中 */
fun String.passesScanFilter(): Boolean =
    !ScanFilter.restrictToTargetPrefix.value || isTargetDeviceName()
