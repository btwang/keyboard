// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.app.keyboard.sound

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryOptionMixWithOthers
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.setActive
import platform.Foundation.NSBundle
import platform.Foundation.NSURL

/**
 * iOS 按键音：加载内置 mp3 音频资源，支持多种轴体切换。
 *
 * 用 [AVAudioPlayer] 而不是 AudioServicesPlaySystemSound：
 * 后者只支持 caf/aif/wav，用 mp3 建 SystemSoundID 会失败，按键就完全没声。
 * 每个音频预置多个播放器实例，连按时可以叠放，不会互相打断。
 */
@Composable
actual fun rememberKeyClickPlayer(): KeyClickPlayer {
    val player = remember { IosKeyClickPlayer() }
    DisposableEffect(Unit) {
        onDispose { player.release() }
    }
    return player
}

private class IosKeyClickPlayer : KeyClickPlayer {
    private var muted = false
    private var currentProfile: KeyClickProfile = KeyClickProfile.CHERRY_MX_BROWN

    /** 同一个音频的多个播放器，轮流使用，避免连续快速按键时被截断。 */
    private class SoundPool(val players: List<AVAudioPlayer>) {
        private var next = 0
        fun play() {
            if (players.isEmpty()) return
            val p = players[next % players.size]
            next++
            p.currentTime = 0.0
            p.play()
        }
        fun dispose() {
            players.forEach { it.stop() }
        }
    }

    private val pools = mutableMapOf<String, SoundPool>()
    private var pressGenericPaths = emptyList<String>()
    private var pressSpacePath = ""
    private var pressEnterPath = ""
    private var pressBackspacePath = ""
    private var releaseGenericPath = ""
    private var releaseSpacePath = ""
    private var releaseEnterPath = ""
    private var releaseBackspacePath = ""

    init {
        configureAudioSession()
        loadProfile(currentProfile)
    }

    /** playback + 混音：静音键拨下去也能出声，同时不会掐断正在播放的音乐。 */
    private fun configureAudioSession() {
        runCatching {
            val session = AVAudioSession.sharedInstance()
            session.setCategory(
                AVAudioSessionCategoryPlayback,
                withOptions = AVAudioSessionCategoryOptionMixWithOthers,
                error = null,
            )
            session.setActive(true, error = null)
        }
    }

    private fun loadProfile(profile: KeyClickProfile) {
        pools.values.forEach { it.dispose() }
        pools.clear()

        val dir = profile.assetDir
        val bundlePath = NSBundle.mainBundle.bundlePath
        fun path(name: String) = "$bundlePath/${dir}_$name.mp3"

        pressGenericPaths = (0 until 5).map { path("press_GENERIC_R$it") }
            .filter { preload(it) }
        pressSpacePath = path("press_SPACE").takeIf { preload(it) }.orEmpty()
        pressEnterPath = path("press_ENTER").takeIf { preload(it) }.orEmpty()
        pressBackspacePath = path("press_BACKSPACE").takeIf { preload(it) }.orEmpty()
        releaseGenericPath = path("release_GENERIC").takeIf { preload(it) }.orEmpty()
        releaseSpacePath = path("release_SPACE").takeIf { preload(it) }.orEmpty()
        releaseEnterPath = path("release_ENTER").takeIf { preload(it) }.orEmpty()
        releaseBackspacePath = path("release_BACKSPACE").takeIf { preload(it) }.orEmpty()
    }

    /** 预加载一个音频文件（3 个实例）。返回是否加载成功。 */
    private fun preload(path: String): Boolean {
        if (pools.containsKey(path)) return true
        val url = NSURL.fileURLWithPath(path)
        val players = (0 until 3).mapNotNull {
            runCatching {
                AVAudioPlayer(contentsOfURL = url, error = null).also { p -> p.prepareToPlay() }
            }.getOrNull()
        }
        if (players.isEmpty()) return false
        pools[path] = SoundPool(players)
        return true
    }

    private fun playPath(path: String) {
        if (path.isEmpty()) return
        pools[path]?.play()
    }

    override fun playPress(usage: Int) {
        if (muted) return
        when (usage) {
            0x2C -> playPath(pressSpacePath)
            0x28 -> playPath(pressEnterPath)
            0x2A -> playPath(pressBackspacePath)
            else -> playPath(pressGenericPaths.randomOrNull().orEmpty())
        }
    }

    override fun playRelease(usage: Int) {
        if (muted) return
        when (usage) {
            0x2C -> playPath(releaseSpacePath)
            0x28 -> playPath(releaseEnterPath)
            0x2A -> playPath(releaseBackspacePath)
            else -> playPath(releaseGenericPath)
        }
    }

    override fun setMuted(muted: Boolean) {
        this.muted = muted
    }

    override fun setProfile(profile: KeyClickProfile) {
        if (profile == currentProfile) return
        currentProfile = profile
        loadProfile(profile)
    }

    fun release() {
        pools.values.forEach { it.dispose() }
        pools.clear()
    }
}
