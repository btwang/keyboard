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

/** 元数据源：GitHub API 为主，jsDelivr 上的 latest.json 为备（国内 API 常被污染）。 */
private val MANIFEST_SOURCES = listOf(
    "https://api.github.com/repos/btwang/keyboard/releases/latest",
    "https://cdn.jsdelivr.net/gh/btwang/keyboard@main/docs/latest.json",
    "https://raw.githubusercontent.com/btwang/keyboard/main/docs/latest.json",
)

/** 资源下载的镜像前缀，空串表示直连。国内 objects.githubusercontent.com 经常被重置。 */
private val ASSET_MIRRORS = listOf(
    "",
    "https://ghfast.top/",
    "https://gh-proxy.com/",
    "https://ghproxy.net/",
)

private const val CONNECT_TIMEOUT_MS = 6_000
private const val READ_TIMEOUT_MS = 20_000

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
        var lastError: Exception? = null
        for (source in MANIFEST_SOURCES) {
            try {
                val body = httpGetString(source)
                val info = if (source.contains("api.github.com")) {
                    parseGithubRelease(body, local)
                } else {
                    parseManifest(body, local)
                }
                Diag.count(if (source.contains("api.github.com")) "update.src.github" else "update.src.mirror")
                // 该源可用就以它为准：返回 null 表示确实已是最新
                return@withContext info
            } catch (e: Exception) {
                lastError = e
                Log.i(TAG, "manifest source failed: $source", e)
                Diag.count("update.src.failed")
            }
        }
        throw lastError ?: IllegalStateException("没有可用的更新源")
    }

    actual suspend fun download(
        info: UpdateInfo,
        onProgress: (Int) -> Unit,
    ): String = withContext(Dispatchers.IO) {
        val context = UpdateAndroid.requireContext()
        val target = File(UpdateAndroid.apkDir(context), "keyboard-${info.versionName}.apk")

        var lastError: Exception? = null
        for (url in info.urls) {
            for (prefix in ASSET_MIRRORS) {
                val full = if (prefix.isEmpty()) url else prefix + url
                try {
                    downloadTo(target, full, info.sizeBytes, onProgress)
                    Diag.count(if (prefix.isEmpty()) "update.dl.direct" else "update.dl.mirror")
                    return@withContext finishVerified(context, target).also {
                        Diag.count("update.downloaded")
                    }
                } catch (e: Exception) {
                    lastError = e
                    Log.i(TAG, "download failed: $full", e)
                    Diag.count("update.dl.failed")
                }
            }
        }
        throw lastError ?: IllegalStateException("下载失败：所有源都不可用")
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

/** 支持断点续传的一次下载尝试；失败时保留半成品，换源从头补齐。 */
private fun downloadTo(target: File, url: String, expectedSize: Long, onProgress: (Int) -> Unit) {
    var offset = if (target.exists()) target.length() else 0L
    if (expectedSize > 0 && offset >= expectedSize) {
        onProgress(100)
        return
    }
    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = CONNECT_TIMEOUT_MS
        readTimeout = READ_TIMEOUT_MS
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "keyboard-updater")
        setRequestProperty("Accept", "application/octet-stream")
        if (offset > 0) setRequestProperty("Range", "bytes=$offset-")
    }
    try {
        val code = conn.responseCode
        if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) {
            throw IllegalStateException("HTTP $code")
        }
        if (code == HttpURLConnection.HTTP_OK) offset = 0L
        val total = if (expectedSize > 0) expectedSize else conn.contentLengthLong + offset
        conn.inputStream.use { input ->
            java.io.RandomAccessFile(target, "rw").use { out ->
                out.seek(offset)
                val buf = ByteArray(64 * 1024)
                var written = offset
                var lastPercent = -1
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    out.write(buf, 0, n)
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
        if (expectedSize > 0 && target.length() != expectedSize) {
            throw IllegalStateException("大小不符：${target.length()} != $expectedSize")
        }
    } finally {
        conn.disconnect()
    }
}

/** 包名/版本校验，防止把错的包推给安装器。 */
private fun finishVerified(context: Context, file: File): String {
    val archive = context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
    val ok = archive != null &&
        archive.packageName == context.packageName &&
        compareVersions(archive.versionName ?: "0", UpdatePlatform.currentVersionName()) > 0
    if (!ok) {
        file.delete()
        throw IllegalStateException("安装包校验失败（包名或版本不符）")
    }
    return file.absolutePath
}

private fun httpGetString(url: String): String {
    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = CONNECT_TIMEOUT_MS
        readTimeout = READ_TIMEOUT_MS
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "keyboard-updater")
        setRequestProperty("Accept", "application/vnd.github+json, application/json")
    }
    return try {
        val code = conn.responseCode
        if (code != HttpURLConnection.HTTP_OK) throw IllegalStateException("HTTP $code")
        conn.inputStream.bufferedReader().use { it.readText() }
    } finally {
        conn.disconnect()
    }
}

/** GitHub Release JSON → UpdateInfo；不高于本地版本返回 null。 */
internal fun parseGithubRelease(body: String, local: String): UpdateInfo? {
    val tag = jsonString(body, "tag_name") ?: throw IllegalStateException("Release 缺少 tag_name")
    if (compareVersions(tag, local) <= 0) return null
    val apk = pickApkAssets(body)
    if (apk.isEmpty()) throw IllegalStateException("最新 Release 没有 apk 资产")
    return UpdateInfo(
        versionName = tag.removePrefix("v").removePrefix("V"),
        tagName = tag,
        notes = (jsonString(body, "body") ?: "").replace("\r", "").take(1200),
        urls = apk.map { it.url },
        sizeBytes = apk.first().size,
        pageUrl = jsonString(body, "html_url") ?: "https://github.com/btwang/keyboard/releases",
    )
}

/** docs/latest.json → UpdateInfo；不高于本地版本返回 null。 */
internal fun parseManifest(body: String, local: String): UpdateInfo? {
    val version = jsonString(body, "version") ?: throw IllegalStateException("manifest 缺少 version")
    if (compareVersions(version, local) <= 0) return null
    val urls = jsonStringArray(body, "urls")
    if (urls.isEmpty()) throw IllegalStateException("manifest 缺少 urls")
    return UpdateInfo(
        versionName = version.removePrefix("v"),
        tagName = "v${version.removePrefix("v")}",
        notes = (jsonString(body, "notes") ?: "").replace("\r", "").take(1200),
        urls = urls,
        sizeBytes = jsonNumber(body, "size") ?: 0L,
        pageUrl = jsonString(body, "page") ?: "https://github.com/btwang/keyboard/releases",
    )
}

/** 极简 JSON 取值：只用于读发布元数据的扁平字段。 */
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

/** 数字字段（size 之类不带引号）。 */
internal fun jsonNumber(json: String, key: String): Long? =
    Regex("\"$key\"\\s*:\\s*(\\d+)").find(json)?.groupValues?.get(1)?.toLongOrNull()

/** 字符串数组字段。 */
internal fun jsonStringArray(json: String, key: String): List<String> {
    val block = Regex("\"$key\"\\s*:\\s*\\[([\\s\\S]*?)]").find(json)?.groupValues?.get(1) ?: return emptyList()
    return Regex("\"((?:[^\"\\\\]|\\\\.)*)\"").findAll(block).map { it.groupValues[1] }.toList()
}

internal data class ApkAsset(val url: String, val size: Long)

/** 在 assets 数组里挑所有 apk，优先带 android 的。 */
internal fun pickApkAssets(json: String): List<ApkAsset> {
    val pattern = Regex(
        "\"name\"\\s*:\\s*\"([^\"]*\\.apk)\"[\\s\\S]{0,400}?\"size\"\\s*:\\s*(\\d+)[\\s\\S]{0,600}?\"browser_download_url\"\\s*:\\s*\"([^\"]+)\"",
    )
    val all = pattern.findAll(json).map { m ->
        ApkAsset(url = m.groupValues[3], size = m.groupValues[2].toLongOrNull() ?: 0L)
            .let { it to m.groupValues[1] }
    }.toList()
    val preferred = all.filter { it.second.contains("android", ignoreCase = true) }.ifEmpty { all }
    return preferred.map { it.first }
}
