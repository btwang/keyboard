// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.ble.permission

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/**
 * Android 蓝牙运行时权限。
 *
 * Android 12 起拆成 SCAN / CONNECT / ADVERTISE。
 * 经典 HID（手机当键鼠连 mini4）必须有 ADVERTISE，否则 registerApp 会被系统拒绝。
 * BLE 透传（Simple Peripheral / ffe0）用 SCAN + CONNECT。
 */
object BlePermission {

    /** 根据系统版本返回需要申请的权限数组 */
    val requiredPermissions: Array<String>
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE,
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
            )
        }

    fun hasAll(context: Context): Boolean {
        return requiredPermissions.all { permission ->
            context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
        }
    }

    /** 校验权限申请结果是否全部通过 */
    fun areAllGranted(result: Map<String, Boolean>): Boolean {
        return requiredPermissions.all { permission ->
            result[permission] == true
        }
    }
}
