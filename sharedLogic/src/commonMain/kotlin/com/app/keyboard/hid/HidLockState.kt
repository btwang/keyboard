package com.app.keyboard.hid

/**
 * 键盘三个锁键（Caps / Num / Scroll）的状态。
 *
 * 对应 HID 键盘 Output Report（LED），由主机回送；
 * 初始值与原始 Bluke 保持一致：NumLock 默认开启。
 */
data class HidLockState(
    val capsLock: Boolean = false,
    val numLock: Boolean = true,
    val scrollLock: Boolean = false,
)
