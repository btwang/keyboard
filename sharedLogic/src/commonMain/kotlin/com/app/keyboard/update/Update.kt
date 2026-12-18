// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-18.
package com.app.keyboard.update

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** 远端最新版本信息（来自 GitHub Release）。 */
data class UpdateInfo(
    val versionName: String,
    val tagName: String,
    val notes: String,
    /** 依次尝试的下载地址（GitHub 直链在前，镜像后缀由平台实现拼接）。 */
    val urls: List<String>,
    val sizeBytes: Long,
    val pageUrl: String,
)

/** 服务端上可安装的一份历史包（用于手动回退）。 */
data class RemoteVersion(
    val versionName: String,
    val sizeBytes: Long,
    val url: String,
    val notes: String = "",
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(val percent: Int) : UpdateState
    data class Ready(val info: UpdateInfo) : UpdateState
    data class Failed(val message: String) : UpdateState
}

/**
 * 各平台实现：Android 走 GitHub Release API 下载 apk 并拉起系统安装器；
 * iOS 没有侧载通道，supported = false，UI 只给「查看发布页」。
 */
expect object UpdatePlatform {
    val supported: Boolean
    fun currentVersionName(): String
    /** null 表示已是最新；异常时抛出让上层显示失败原因。 */
    suspend fun fetchLatest(): UpdateInfo?
    /** 返回已下载的本地路径。 */
    suspend fun download(info: UpdateInfo, onProgress: (Int) -> Unit): String
    fun install(localPath: String): Boolean
    /** 服务端历史版本列表（新的在前）；不支持时返回空表。 */
    suspend fun fetchHistory(): List<RemoteVersion>

    /** 把某个版本存到公共「下载」目录，返回可读路径；用于卸载后手动安装。 */
    suspend fun saveToDownloads(version: RemoteVersion, onProgress: (Int) -> Unit): String?

    /** 拉起系统卸载界面（降级安装前必须先卸载）。 */
    fun requestUninstall(): Boolean
}

/** 版本号比较：`v1.10.2` 逐段按数字比，缺位补 0。返回 >0 表示 remote 更新。 */
fun compareVersions(remote: String, local: String): Int {
    fun parts(v: String) = v.trim()
        .removePrefix("v")
        .removePrefix("V")
        .split('.', '-', '+')
        .map { seg -> seg.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
    val a = parts(remote)
    val b = parts(local)
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x - y
    }
    return 0
}

object UpdateManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    val isBusy: Boolean
        get() = _state.value is UpdateState.Checking || _state.value is UpdateState.Downloading

    /** 检查更新。下载中不打断。 */
    fun check() {
        if (!UpdatePlatform.supported || isBusy) return
        scope.launch {
            _state.value = UpdateState.Checking
            _state.value = try {
                val latest = UpdatePlatform.fetchLatest()
                if (latest == null) {
                    UpdateState.UpToDate
                } else {
                    UpdateState.Available(latest)
                }
            } catch (e: Exception) {
                UpdateState.Failed(e.message ?: "检查更新失败")
            }
        }
    }

    /** 已知有新版时才下载。 */
    fun downloadAndInstall() {
        val info = when (val s = _state.value) {
            is UpdateState.Available -> s.info
            is UpdateState.Ready -> s.info
            else -> return
        }
        downloadAndInstall(info)
    }

    /** 下载并安装指定版本，不比较高下（允许回退到历史版本）。 */
    fun installVersion(version: RemoteVersion) {
        downloadAndInstall(
            UpdateInfo(
                versionName = version.versionName,
                tagName = "v${version.versionName}",
                notes = version.notes,
                urls = listOf(version.url),
                sizeBytes = version.sizeBytes,
                pageUrl = "https://github.com/btwang/keyboard/releases",
            ),
        )
    }

    private fun downloadAndInstall(info: UpdateInfo) {
        if (_state.value is UpdateState.Downloading || _state.value is UpdateState.Checking) return
        scope.launch {
            _state.value = UpdateState.Downloading(0)
            try {
                val path = UpdatePlatform.download(info) { percent ->
                    _state.value = UpdateState.Downloading(percent.coerceIn(0, 100))
                }
                _state.value = UpdateState.Ready(info)
                UpdatePlatform.install(path)
            } catch (e: Exception) {
                _state.value = UpdateState.Failed(e.message ?: "下载失败")
            }
        }
    }

    fun reset() {
        if (!isBusy) _state.value = UpdateState.Idle
    }
}
