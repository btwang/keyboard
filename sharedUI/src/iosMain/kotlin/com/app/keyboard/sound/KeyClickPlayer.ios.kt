@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.app.keyboard.sound

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import platform.Foundation.NSBundle
import platform.AudioToolbox.AudioServicesCreateSystemSoundID
import platform.AudioToolbox.AudioServicesDisposeSystemSoundID
import platform.AudioToolbox.AudioServicesPlaySystemSound
import platform.AudioToolbox.SystemSoundID
import platform.CoreFoundation.CFURLCreateFromFileSystemRepresentation
import kotlinx.cinterop.UByteVarOf
import kotlinx.cinterop.UIntVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlin.random.Random

/**
 * iOS 按键音：加载 bluke 原始 mp3 音频资源，支持 12 种轴体切换。
 * 用 AudioServicesCreateSystemSoundID 低延迟播放。
 * 文件名扁平化：{轴体}_{press/release}_{文件名}.mp3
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

    private var pressGenericIds = mutableListOf<SystemSoundID>()
    private var pressSpaceId: SystemSoundID = 0u
    private var pressEnterId: SystemSoundID = 0u
    private var pressBackspaceId: SystemSoundID = 0u
    private var releaseGenericId: SystemSoundID = 0u
    private var releaseSpaceId: SystemSoundID = 0u
    private var releaseEnterId: SystemSoundID = 0u
    private var releaseBackspaceId: SystemSoundID = 0u

    init {
        loadProfile(currentProfile)
    }

    private fun loadProfile(profile: KeyClickProfile) {
        // 释放旧音效
        pressGenericIds.forEach { AudioServicesDisposeSystemSoundID(it) }
        pressGenericIds.clear()
        if (pressSpaceId != 0u) AudioServicesDisposeSystemSoundID(pressSpaceId)
        if (pressEnterId != 0u) AudioServicesDisposeSystemSoundID(pressEnterId)
        if (pressBackspaceId != 0u) AudioServicesDisposeSystemSoundID(pressBackspaceId)
        if (releaseGenericId != 0u) AudioServicesDisposeSystemSoundID(releaseGenericId)
        if (releaseSpaceId != 0u) AudioServicesDisposeSystemSoundID(releaseSpaceId)
        if (releaseEnterId != 0u) AudioServicesDisposeSystemSoundID(releaseEnterId)
        if (releaseBackspaceId != 0u) AudioServicesDisposeSystemSoundID(releaseBackspaceId)

        val dir = profile.assetDir
        val bundlePath = NSBundle.mainBundle.bundlePath

        // 加载 press 通用变体
        for (i in 0 until 5) {
            val id = loadSound("$bundlePath/${dir}_press_GENERIC_R$i.mp3")
            if (id != 0u) pressGenericIds.add(id)
        }
        // 加载特殊键
        pressSpaceId = loadSound("$bundlePath/${dir}_press_SPACE.mp3")
        pressEnterId = loadSound("$bundlePath/${dir}_press_ENTER.mp3")
        pressBackspaceId = loadSound("$bundlePath/${dir}_press_BACKSPACE.mp3")
        // 加载 release
        releaseGenericId = loadSound("$bundlePath/${dir}_release_GENERIC.mp3")
        releaseSpaceId = loadSound("$bundlePath/${dir}_release_SPACE.mp3")
        releaseEnterId = loadSound("$bundlePath/${dir}_release_ENTER.mp3")
        releaseBackspaceId = loadSound("$bundlePath/${dir}_release_BACKSPACE.mp3")
    }

    override fun playPress(usage: Int) {
        if (muted) return
        val id = when (usage) {
            0x2C -> pressSpaceId
            0x28 -> pressEnterId
            0x2A -> pressBackspaceId
            else -> {
                if (pressGenericIds.isEmpty()) return
                pressGenericIds.random()
            }
        }
        if (id != 0u) AudioServicesPlaySystemSound(id)
    }

    override fun playRelease(usage: Int) {
        if (muted) return
        val id = when (usage) {
            0x2C -> releaseSpaceId
            0x28 -> releaseEnterId
            0x2A -> releaseBackspaceId
            else -> releaseGenericId
        }
        if (id != 0u) AudioServicesPlaySystemSound(id)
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
        pressGenericIds.forEach { AudioServicesDisposeSystemSoundID(it) }
        pressGenericIds.clear()
        if (pressSpaceId != 0u) AudioServicesDisposeSystemSoundID(pressSpaceId)
        if (pressEnterId != 0u) AudioServicesDisposeSystemSoundID(pressEnterId)
        if (pressBackspaceId != 0u) AudioServicesDisposeSystemSoundID(pressBackspaceId)
        if (releaseGenericId != 0u) AudioServicesDisposeSystemSoundID(releaseGenericId)
        if (releaseSpaceId != 0u) AudioServicesDisposeSystemSoundID(releaseSpaceId)
        if (releaseEnterId != 0u) AudioServicesDisposeSystemSoundID(releaseEnterId)
        if (releaseBackspaceId != 0u) AudioServicesDisposeSystemSoundID(releaseBackspaceId)
    }

    private fun loadSound(path: String): SystemSoundID {
        val pathBytes = path.encodeToByteArray()
        val cfUrl = pathBytes.usePinned { pinned ->
            CFURLCreateFromFileSystemRepresentation(
                allocator = null,
                buffer = pinned.addressOf(0).reinterpret<UByteVarOf<kotlin.UByte>>(),
                bufLen = pathBytes.size.toLong(),
                isDirectory = false,
            )
        } ?: return 0u
        return memScoped {
            val idVar = alloc<UIntVar>()
            val status = AudioServicesCreateSystemSoundID(cfUrl, idVar.ptr)
            if (status == 0) idVar.value else 0u
        }
    }
}
