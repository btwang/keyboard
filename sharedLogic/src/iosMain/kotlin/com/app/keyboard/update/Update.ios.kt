// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-18.
package com.app.keyboard.update

import platform.Foundation.NSBundle

/** iOS 只能走 App Store，不提供包内升级。 */
actual object UpdatePlatform {
    actual val supported: Boolean = false

    actual fun currentVersionName(): String =
        (NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String) ?: "1.0"

    actual suspend fun fetchLatest(): UpdateInfo? = null

    actual suspend fun download(info: UpdateInfo, onProgress: (Int) -> Unit): String =
        throw UnsupportedOperationException("iOS 不支持应用内升级")

    actual fun install(localPath: String): Boolean = false

    actual suspend fun fetchHistory(): List<RemoteVersion> = emptyList()

    actual suspend fun saveToDownloads(version: RemoteVersion, onProgress: (Int) -> Unit): String? = null

    actual fun requestUninstall(): Boolean = false
}
