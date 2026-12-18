// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-18.
package com.app.keyboard.diagnostics

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSBundle
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.writeToFile
import platform.UIKit.UIDevice

internal actual object DiagLock {
    actual fun <T> run(block: () -> T): T = block()
}

actual object DiagPlatform {
    actual fun deviceInfo(): List<Pair<String, String>> {
        val device = UIDevice.currentDevice
        val info = NSBundle.mainBundle.infoDictionary
        val version = (info?.get("CFBundleShortVersionString") as? String) ?: "-"
        val build = (info?.get("CFBundleVersion") as? String) ?: "-"
        val bundleId = NSBundle.mainBundle.bundleIdentifier ?: "-"
        return listOf(
            "应用" to "$bundleId $version ($build)",
            "设备" to "${device.model} / ${device.name}",
            "系统" to "${device.systemName} ${device.systemVersion}",
        )
    }

    actual fun wallClock(): String {
        val formatter = NSDateFormatter().apply {
            dateFormat = "yyyy-MM-dd HH:mm:ss Z"
        }
        return formatter.stringFromDate(NSDate())
    }

    @OptIn(ExperimentalForeignApi::class)
    actual fun saveReport(fileName: String, content: String): String? {
        val directory = NSSearchPathForDirectoriesInDomains(
            NSDocumentDirectory,
            NSUserDomainMask,
            true,
        ).firstOrNull() as? String ?: return null
        val dir = "$directory/diag"
        NSFileManager.defaultManager.createDirectoryAtPath(
            dir,
            withIntermediateDirectories = true,
            attributes = null,
            error = null,
        )
        val path = "$dir/$fileName"
        val ok = (content as NSString).writeToFile(
            path,
            atomically = true,
            encoding = NSUTF8StringEncoding,
            error = null,
        )
        return if (ok) path else null
    }

    actual fun shareReport(path: String) {
        // iOS 端由用户在「文件」App 中自行取用，暂不弹分享面板。
    }

    @OptIn(ExperimentalForeignApi::class)
    actual fun reportDirectoryLabel(): String {
        val directory = NSSearchPathForDirectoriesInDomains(
            NSDocumentDirectory,
            NSUserDomainMask,
            true,
        ).firstOrNull() as? String ?: return "-"
        return "$directory/diag"
    }
}
