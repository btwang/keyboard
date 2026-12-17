// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlin.random.Random

/**
 * Android 按键音：加载内置 mp3 音频资源，支持 12 种轴体切换。
 */
@Composable
actual fun rememberKeyClickPlayer(): KeyClickPlayer {
    val context = LocalContext.current
    val player = remember { AndroidKeyClickPlayer(context) }
    DisposableEffect(Unit) {
        onDispose { player.release() }
    }
    return player
}

private class AndroidKeyClickPlayer(private val context: Context) : KeyClickPlayer {
    private var muted = false
    private var currentProfile: KeyClickProfile = KeyClickProfile.CHERRY_MX_BROWN

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(24)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setFlags(AudioAttributes.FLAG_LOW_LATENCY)
                .build(),
        )
        .build()

    private val pressGenericIds = mutableListOf<Int>()
    private var pressSpaceId: Int = 0
    private var pressEnterId: Int = 0
    private var pressBackspaceId: Int = 0
    private var releaseGenericId: Int = 0
    private var releaseSpaceId: Int = 0
    private var releaseEnterId: Int = 0
    private var releaseBackspaceId: Int = 0

    init {
        loadProfile(currentProfile)
    }

    private fun loadProfile(profile: KeyClickProfile) {
        // 释放旧音效
        pressGenericIds.forEach { soundPool.unload(it) }
        pressGenericIds.clear()
        if (pressSpaceId > 0) soundPool.unload(pressSpaceId)
        if (pressEnterId > 0) soundPool.unload(pressEnterId)
        if (pressBackspaceId > 0) soundPool.unload(pressBackspaceId)
        if (releaseGenericId > 0) soundPool.unload(releaseGenericId)
        if (releaseSpaceId > 0) soundPool.unload(releaseSpaceId)
        if (releaseEnterId > 0) soundPool.unload(releaseEnterId)
        if (releaseBackspaceId > 0) soundPool.unload(releaseBackspaceId)

        val dir = profile.assetDir
        // 加载 press 通用变体
        for (i in 0 until 5) {
            try {
                val fd = context.assets.openFd("audio/$dir/press/GENERIC_R$i.mp3")
                pressGenericIds.add(soundPool.load(fd, 1))
            } catch (_: Exception) {}
        }
        // 加载特殊键
        try { pressSpaceId = soundPool.load(context.assets.openFd("audio/$dir/press/SPACE.mp3"), 1) } catch (_: Exception) {}
        try { pressEnterId = soundPool.load(context.assets.openFd("audio/$dir/press/ENTER.mp3"), 1) } catch (_: Exception) {}
        try { pressBackspaceId = soundPool.load(context.assets.openFd("audio/$dir/press/BACKSPACE.mp3"), 1) } catch (_: Exception) {}
        // 加载 release
        try { releaseGenericId = soundPool.load(context.assets.openFd("audio/$dir/release/GENERIC.mp3"), 1) } catch (_: Exception) {}
        try { releaseSpaceId = soundPool.load(context.assets.openFd("audio/$dir/release/SPACE.mp3"), 1) } catch (_: Exception) {}
        try { releaseEnterId = soundPool.load(context.assets.openFd("audio/$dir/release/ENTER.mp3"), 1) } catch (_: Exception) {}
        try { releaseBackspaceId = soundPool.load(context.assets.openFd("audio/$dir/release/BACKSPACE.mp3"), 1) } catch (_: Exception) {}
    }

    override fun playPress(usage: Int) {
        if (muted) return
        // 优先用空格/回车/退格专用音；该样本在部分机型播放失败时回退通用音，保证不静音
        val special = specialId(usage, press = true)
        if (special > 0 && play(special)) return
        pressGenericIds.randomOrNull()?.let { play(it) }
    }

    override fun playRelease(usage: Int) {
        if (muted) return
        val special = specialId(usage, press = false)
        if (special > 0 && play(special)) return
        play(releaseGenericId)
    }

    override fun setMuted(muted: Boolean) {
        this.muted = muted
    }

    override fun setProfile(profile: KeyClickProfile) {
        if (profile == currentProfile) return
        currentProfile = profile
        loadProfile(profile)
    }

    private fun specialId(usage: Int, press: Boolean): Int = when (usage) {
        0x2C -> if (press) pressSpaceId else releaseSpaceId
        0x28 -> if (press) pressEnterId else releaseEnterId
        0x2A -> if (press) pressBackspaceId else releaseBackspaceId
        else -> 0
    }

    /** 播放指定样本，返回是否成功（SoundPool 对超短 mp3 可能返回 stream=0 表示失败） */
    private fun play(id: Int): Boolean {
        if (id <= 0) return false
        val stream = soundPool.play(id, 0.8f, 0.8f, 1, 0, 1f)
        if (stream == 0) android.util.Log.w("KeySound", "sample id=$id play failed, fallback to generic")
        return stream != 0
    }

    fun release() {
        soundPool.release()
    }
}
