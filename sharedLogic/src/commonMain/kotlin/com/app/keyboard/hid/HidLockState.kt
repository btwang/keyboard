// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.hid

/**
 * 键盘三个锁键（Caps / Num / Scroll）的状态。
 *
 * 对应 HID 键盘 Output Report（LED），由主机回送；
 * 初始值与上游 保持一致：NumLock 默认开启。
 */
data class HidLockState(
    val capsLock: Boolean = false,
    val numLock: Boolean = true,
    val scrollLock: Boolean = false,
)
