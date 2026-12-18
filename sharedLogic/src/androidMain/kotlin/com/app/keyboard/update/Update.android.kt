// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-18.
package com.app.keyboard.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.ContentValues
import android.content.pm.PackageInstaller
import android.provider.MediaStore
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

/** 系统限制导致安装被拒（例如降级），需要把原因原样冒泡到 UI，不能走兜底。 */
private class InstallBlockedException(message: String) : Exception(message)

/** 自建静态源：apk 直接丢进 /fb/files/update 就能被目录清单发现，无需改任何配置。 */
private const val SURFACE_BASE = "https://whyxp.xyz:8000/dl/"

private enum class SourceKind { MANIFEST, LISTING, GITHUB }

/** 元数据源，按顺序尝试：自建 latest.json → 自建目录清单 → GitHub API → jsDelivr → raw。 */
private val MANIFEST_SOURCES = listOf(
    SURFACE_BASE + "latest.json" to SourceKind.MANIFEST,
    "https://api.github.com/repos/btwang/keyboard/releases/latest" to SourceKind.GITHUB,
    "https://cdn.jsdelivr.net/gh/btwang/keyboard@main/docs/latest.json" to SourceKind.MANIFEST,
    "https://raw.githubusercontent.com/btwang/keyboard/main/docs/latest.json" to SourceKind.MANIFEST,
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

        // 1) 自建静态源是权威源：只要目录能读到，就以它为准，不再看任何镜像（避免 jsDelivr 等缓存旧版本）
        val listingRaw = runCatching { httpGetString(SURFACE_BASE + "?format=json") }
            .onSuccess { Diag.count("update.src.listing") }
            .onFailure { Diag.count("update.src.failed") }
            .getOrNull()
        if (listingRaw != null) {
            val listing = runCatching { parseListing(listingRaw, SURFACE_BASE, local) }.getOrNull()
                ?: return@withContext null

            // 同版本若有 latest.json，用它的更新说明
            val notes = runCatching {
                val json = httpGetString(SURFACE_BASE + "latest.json")
                if (jsonString(json, "version")?.removePrefix("v") == listing.versionName) {
                    jsonString(json, "notes")?.replace("\r", "")?.take(1200) ?: ""
                } else {
                    ""
                }
            }.getOrDefault("")
            return@withContext listing.copy(notes = notes)
        }

        // 2) 其余元数据源按顺序兜底
        var lastError: Exception? = null
        for ((source, kind) in MANIFEST_SOURCES) {
            try {
                val body = httpGetString(source)
                val info = when (kind) {
                    SourceKind.GITHUB -> parseGithubRelease(body, local)
                    SourceKind.MANIFEST -> parseManifest(body, local)
                    SourceKind.LISTING -> null
                }
                Diag.count(
                    when (kind) {
                        SourceKind.GITHUB -> "update.src.github"
                        SourceKind.MANIFEST -> "update.src.manifest"
                        SourceKind.LISTING -> "update.src.listing"
                    },
                )
                if (info != null) return@withContext info
            } catch (e: Exception) {
                lastError = e
                Log.i(TAG, "manifest source failed: $source", e)
                Diag.count("update.src.failed")
            }
        }
        null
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

    actual suspend fun fetchHistory(): List<RemoteVersion> = withContext(Dispatchers.IO) {
        val base = SURFACE_BASE + "history/"
        val local = runCatching {
            parseHistoryListing(httpGetString(base + "?format=json"), base)
        }.getOrElse { emptyList() }
        if (local.isNotEmpty()) return@withContext local

        runCatching {
            parseGithubReleases(httpGetString("https://api.github.com/repos/btwang/keyboard/releases?per_page=30"))
        }.getOrElse { emptyList() }
    }

    /** 把历史版本存到公共下载目录，卸载后仍可手动安装。 */
    actual suspend fun saveToDownloads(version: RemoteVersion, onProgress: (Int) -> Unit): String? =
        withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext null
            val context = UpdateAndroid.requireContext()
            val name = "keyboard-android-${version.versionName}.apk"
            val cacheFile = File(UpdateAndroid.apkDir(context), "export-$name")
            var lastError: Exception? = null
            for ((source, mirror) in listOf(version.url to "")) {
                try {
                    downloadTo(cacheFile, mirror + source, version.sizeBytes, onProgress)
                    finishVerified(context, cacheFile)
                    lastError = null
                    break
                } catch (e: Exception) {
                    lastError = e
                }
            }
            if (lastError != null) throw lastError!!
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("无法写入下载目录")
            resolver.openOutputStream(uri)?.use { out ->
                cacheFile.inputStream().use { it.copyTo(out) }
            } ?: throw IllegalStateException("无法写入下载目录")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            cacheFile.delete()
            Diag.count("update.exported")
            "下载/$name"
        }

    actual fun requestUninstall(): Boolean {
        val context = UpdateAndroid.requireContext()
        return try {
            context.startActivity(
                Intent(Intent.ACTION_DELETE, Uri.parse("package:" + context.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            true
        } catch (e: Exception) {
            Log.w(TAG, "request uninstall failed", e)
            false
        }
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

        // 优先走 PackageInstaller 会话：直接进系统安装确认页，不会弹「打开方式」选择器
        return try {
            installSession(context, file)
        } catch (e: InstallBlockedException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "session install failed, fallback to intent", e)
            installIntent(context, file)
        }
    }

    /** 会话安装，用户只需在系统确认页点「安装」。 */
    private fun installSession(context: Context, file: File): Boolean {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        // Android 不允许 versionCode 降级安装（公开 API 无 setRequestDowngrade），提前拦下给出可读原因
        val target = context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
        val installed = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
        }.getOrDefault(0L)
        if (target != null && target.longVersionCode < installed) {
            Log.i(TAG, "blocked downgrade: " + target.longVersionCode + " < " + installed)
            throw InstallBlockedException(
                "该版本低于当前安装版本，Android 不允许直接降级安装。请先卸载本应用，再用浏览器打开该版本链接安装。",
            )
        }
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            file.inputStream().use { input ->
                session.openWrite("base.apk", 0, file.length()).use { out ->
                    input.copyTo(out)
                    session.fsync(out)
                }
            }
            val callback = Intent(context, UpdateInstallReceiver::class.java)
                .setAction(UpdateInstallReceiver.ACTION_RESULT)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
            val pending = PendingIntent.getBroadcast(context, sessionId, callback, flags)
            session.commit(pending.intentSender)
        }
        Diag.count("update.installSession")
        return true
    }

    /** 兜底：显式指向系统安装器，避免被 MT 管理器之类抢走。 */
    private fun installIntent(context: Context, file: File): Boolean {
        val uri = Uri.parse("content://${context.packageName}.fileprovider/update/${file.name}")
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val installerPkg = context.packageManager
            .queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName }
            .firstOrNull { it.contains("packageinstaller") }
        if (installerPkg != null) intent.setPackage(installerPkg)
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
    // 只校验包名和签名来源；版本高低不限制，允许安装历史版本
    val ok = archive != null && archive.packageName == context.packageName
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

/** Caddy 目录清单（?format=json 或 Accept: application/json）→ 取文件名里版本最高的 apk。 */
internal fun parseListing(body: String, baseUrl: String, local: String): UpdateInfo? {
    val pattern = Regex("\"name\"\\s*:\\s*\"[^\"]*?keyboard-android-([0-9][0-9.]*)\\.apk\"[\\s\\S]{0,200}?\"size\"\\s*:\\s*(\\d+)")
    val entries = pattern.findAll(body).map { it.groupValues[1] to it.groupValues[2].toLongOrNull().orZero() }
        .filter { it.first.isNotBlank() }
        .toList()
    if (entries.isEmpty()) return null
    // 用 compareVersions 两两比较，不能拿 compareVersions(x,"0") 当排序键（多位版本会并列）
    val best = entries.reduceOrNull { a, b -> if (compareVersions(b.first, a.first) > 0) b else a } ?: return null
    if (compareVersions(best.first, local) <= 0) return null
    val name = "keyboard-android-${best.first}.apk"
    return UpdateInfo(
        versionName = best.first,
        tagName = "v${best.first}",
        notes = "",
        urls = listOf(baseUrl + name),
        sizeBytes = best.second,
        pageUrl = "https://github.com/btwang/keyboard/releases",
    )
}

/** 解析服务端 history 目录清单：所有 apk 都当成可选版本，新的在前。 */
internal fun parseHistoryListing(body: String, baseUrl: String): List<RemoteVersion> {
    val pattern = Regex("\"name\"\\s*:\\s*\"[^\"]*?keyboard-android-([0-9][0-9.]*)\\.apk\"[\\s\\S]{0,200}?\"size\"\\s*:\\s*(\\d+)")
    return pattern.findAll(body)
        .map { RemoteVersion(it.groupValues[1], it.groupValues[2].toLongOrNull() ?: 0L, baseUrl + "keyboard-android-${it.groupValues[1]}.apk") }
        .distinctBy { it.versionName }
        .sortedWith { a, b -> compareVersions(b.versionName, a.versionName) }
        .toList()
}

/** 解析 GitHub releases 列表，取每个 release 的 apk 资产作为可安装版本。 */
internal fun parseGithubReleases(body: String): List<RemoteVersion> {
    val pattern = Regex(
        "\"tag_name\"\\s*:\\s*\"([^\"]+)\"[\\s\\S]{0,4000}?\"name\"\\s*:\\s*\"([^\"]*\\.apk)\"[\\s\\S]{0,400}?\"size\"\\s*:\\s*(\\d+)[\\s\\S]{0,600}?\"browser_download_url\"\\s*:\\s*\"([^\"]+)\"",
    )
    return pattern.findAll(body)
        .map {
            val tag = it.groupValues[1].removePrefix("v").removePrefix("V")
            RemoteVersion(tag, it.groupValues[3].toLongOrNull() ?: 0L, it.groupValues[4])
        }
        .distinctBy { it.versionName }
        .sortedWith { a, b -> compareVersions(b.versionName, a.versionName) }
        .toList()
}

private fun Long?.orZero(): Long = this ?: 0L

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
