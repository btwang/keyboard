// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

/**
 * iOS 屏幕方向权威。
 *
 * Swift AppDelegate 的 `application:supportedInterfaceOrientationsForWindow:` 读取
 * [wantsLandscape] 决定当前允许的方向；连接进入输入模式时为横屏，设备列表页为竖屏。
 */
object OrientationGate {
    var wantsLandscape: Boolean = false
}
