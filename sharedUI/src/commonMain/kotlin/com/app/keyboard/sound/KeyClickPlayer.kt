// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.sound

import androidx.compose.runtime.Composable

/**
 * 按键音播放器（跨平台）。
 *
 * 不依赖外部音频资源：各平台在内部合成一段短促的机械轴点击声。
 */
enum class KeyClickProfile(val label: String, val assetDir: String) {
    CHERRY_MX_BROWN("Cherry MX Browns", "mxbrown"),
    HOLY_PANDA("Holy Pandas", "holypanda"),
    ALPACAS("Alpacas", "alpaca"),
    TURQUOISE_TEALIOS("Turquoise Tealios", "turquoise"),
    GATERON_BLACK_INK("Gateron Black Inks", "blackink"),
    CHERRY_MX_BLACK("Cherry MX Blacks", "mxblack"),
    CHERRY_MX_BLUE("Cherry MX Blues", "mxblue"),
    KAILH_BOX_NAVY("Kailh Box Navies", "boxnavy"),
    BUCKLING_SPRING("Buckling Spring", "buckling"),
    SKCM_BLUE_ALPS("SKCM Blue Alps", "bluealps"),
    TOPRE("Topre 45g", "topre"),
    NOVELKEYS_CREAM("NovelKeys Creams", "cream"),
}

interface KeyClickPlayer {
    /** 按键按下。usage 用来挑空格、回车、退格的专用样本。 */
    fun playPress(usage: Int = 0)

    /** 按键抬起 */
    fun playRelease(usage: Int = 0)

    /** 静音开关 */
    fun setMuted(muted: Boolean)

    /** 轴体。蓝轴更短、更高；棕轴保持原来的声音。 */
    fun setProfile(profile: KeyClickProfile)
}

/** 在组合中记住一个与平台绑定的 [KeyClickPlayer]。 */
@Composable
expect fun rememberKeyClickPlayer(): KeyClickPlayer
