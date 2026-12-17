// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import platform.UIKit.UIApplication
import platform.UIKit.UIInterfaceOrientationMaskLandscape
import platform.UIKit.UIInterfaceOrientationMaskPortrait
import platform.UIKit.UISceneActivationStateForegroundActive
import platform.UIKit.UIViewController
import platform.UIKit.UIWindowScene
import platform.UIKit.UIWindowSceneGeometryPreferencesIOS
import platform.UIKit.setNeedsUpdateOfSupportedInterfaceOrientations

@Composable
actual fun LockScreenOrientation(landscape: Boolean) {
    DisposableEffect(landscape) {
        // 先更新方向权威，AppDelegate 再评估时会读到新值
        OrientationGate.wantsLandscape = landscape
        requestGeometry(landscape)
        onDispose { }
    }
}

/**
 * 1) 通知 UIKit 重新评估各 VC 支持的方向（否则它沿用上一次缓存的 portrait）；
 * 2) 请求 scene 切换到目标方向。AppDelegate 的 supportedInterfaceOrientationsFor
 *    读取 OrientationGate 决定最终允许的方向。
 */
private fun requestGeometry(landscape: Boolean) {
    val mask = if (landscape) {
        UIInterfaceOrientationMaskLandscape
    } else {
        UIInterfaceOrientationMaskPortrait
    }
    println("KeyboardOrientation requestGeometry landscape=$landscape")
    val windowScenes = UIApplication.sharedApplication.connectedScenes
        .mapNotNull { it as? UIWindowScene }
    val scene = windowScenes
        .firstOrNull { it.activationState == UISceneActivationStateForegroundActive }
        ?: windowScenes.firstOrNull()
    if (scene == null) {
        println("KeyboardOrientation no scene")
        return
    }

    // 找到最顶层 VC，强制重新评估方向
    var top: UIViewController? = scene.keyWindow()?.rootViewController
    while (top?.presentedViewController != null) {
        top = top?.presentedViewController
    }
    top?.setNeedsUpdateOfSupportedInterfaceOrientations()
    println("KeyboardOrientation topVC=${top?.let { it::class.simpleName }}")

    val preferences = UIWindowSceneGeometryPreferencesIOS(interfaceOrientations = mask)
    scene.requestGeometryUpdateWithPreferences(preferences) { error ->
        println("KeyboardOrientation geometryUpdate error=$error")
    }
}
