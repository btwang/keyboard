// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-18.
package com.app.keyboard.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.app.keyboard.diagnostics.Diag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private const val TAG = "Update"

/** Release 源：本仓库的 GitHub Releases（公开仓库，无需 token）。 */
private const val RELEASE_API = "https://api.github.com/repos/btwang/keyboard/releases/latest"
private const val RELEASE_PAGE = "https://github.com/btwang/keyboard/releases/latest"

object UpdateAndroid {
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    internal fun requireContext(): Context =
        appContext ?: throw IllegalStateException("UpdateAndroid.attach 未调用")

    internal fun apkDir(context: Context): File = File(context.cacheDir, "update").apply { mkdirs() }
}

actual object UpdatePlatform {
    actual val supported: Boolean get() = true

    actual fun currentVersionName(): String {
        val context = UpdateAndroid.requireContext()
        return try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"
        } catch (_: Exception) {
            "0"
        }
    }

    actual suspend fun fetchLatest(): UpdateInfo? = withContext(Dispatchers.IO) {
        val local = currentVersionName()
        val body = httpGetString(RELEASE_API)
        val tag = jsonString(body, "tag_name") ?: throw IllegalStateException("Release 响应缺少 tag_name")
        Diag.count("update.checked")
        if (compareVersions(tag, local) <= 0) return@withContext null

        val apk = pickApkAsset(body) ?: throw IllegalStateException("最新 Release 没有 apk 资产")
        UpdateInfo(
            versionName = tag.removePrefix("v").removePrefix("V"),
            tagName = tag,
            notes = (jsonString(body, "body") ?: "").replace("\r", "").take(1200),
            downloadUrl = apk.url,
            sizeBytes = apk.size,
            pageUrl = jsonString(body, "html_url") ?: RELEASE_PAGE,
        )
    }

    actual suspend fun download(
        info: UpdateInfo,
        onProgress: (Int) -> Unit,
    ): String = withContext(Dispatchers.IO) {
        val context = UpdateAndroid.requireContext()
        val target = File(UpdateAndroid.apkDir(context), "keyboard-${info.versionName}.apk")
        if (target.exists()) target.delete()

        val conn = (URL(info.downloadUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "keyboard-updater")
            setRequestProperty("Accept", "application/octet-stream")
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("下载失败 HTTP ${conn.responseCode}")
            }
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.sizeBytes
            var lastPercent = -1
            conn.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    var written = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        written += n
                        if (total > 0) {
                            val percent = (written * 100 / total).toInt()
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent)
                            }
                        }
                    }
                }
            }
        } finally {
            conn.disconnect()
        }

        // 包名/版本对不上就直接丢弃，避免把错的包推给安装器
        val archive = context.packageManager.getPackageArchiveInfo(target.absolutePath, 0)
        val ok = archive != null &&
            archive.packageName == context.packageName &&
            compareVersions(archive.versionName ?: "0", currentVersionName()) > 0
        if (!ok) {
            target.delete()
            throw IllegalStateException("下载的安装包校验失败（包名或版本不符）")
        }
        Diag.count("update.downloaded")
        target.absolutePath
    }

    actual fun install(localPath: String): Boolean {
        val context = try {
            UpdateAndroid.requireContext()
        } catch (e: Exception) {
            Log.w(TAG, "install without context", e)
            return false
        }
        val file = File(localPath)
        if (!file.exists()) return false

        // 未知来源安装权限没开的话，先把用户送到设置页
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}"),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            return false
        }

        val uri = Uri.parse("content://${context.packageName}.fileprovider/update/${file.name}")
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            Diag.count("update.installLaunched")
            true
        } catch (e: Exception) {
            Log.w(TAG, "start installer failed", e)
            false
        }
    }
}

private fun httpGetString(url: String): String {
    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 15_000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "keyboard-updater")
        setRequestProperty("Accept", "application/vnd.github+json")
    }
    return try {
        val code = conn.responseCode
        if (code != HttpURLConnection.HTTP_OK) throw IllegalStateException("HTTP $code")
        conn.inputStream.bufferedReader().use { it.readText() }
    } finally {
        conn.disconnect()
    }
}

/** 极简 JSON 取值：只用于读 GitHub release 的扁平字段。 */
internal fun jsonString(json: String, key: String): String? {
    val pattern = Regex("\"$key\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
    val raw = pattern.find(json)?.groupValues?.get(1) ?: return null
    return raw.replace("\\n", "\n")
        .replace("\\\"", "\"")
        .replace("\\\\", "\\")
        .replace("\\u003c", "<")
        .replace("\\u003e", ">")
        .replace("\\/", "/")
}

internal data class ApkAsset(val url: String, val size: Long)

/** 在 assets 数组里挑 apk：优先带 android 的资产，否则第一个 apk。 */
internal fun pickApkAsset(json: String): ApkAsset? {
    val pattern = Regex(
        "\"name\"\\s*:\\s*\"([^\"]*\\.apk)\"[\\s\\S]{0,400}?\"size\"\\s*:\\s*(\\d+)[\\s\\S]{0,600}?\"browser_download_url\"\\s*:\\s*\"([^\"]+)\"",
    )
    val all = pattern.findAll(json).map { m ->
        Triple(m.groupValues[1], m.groupValues[2].toLongOrNull() ?: 0L, m.groupValues[3])
    }.toList()
    if (all.isEmpty()) return null
    val best = all.firstOrNull { it.first.contains("android", ignoreCase = true) } ?: all.first()
    return ApkAsset(url = best.third, size = best.second)
}
