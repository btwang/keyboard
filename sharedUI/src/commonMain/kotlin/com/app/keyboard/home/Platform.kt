// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

/** 当前是否为 iOS 平台。用于仅在 iOS 启用的交互（如 paired device 左滑删除）。 */
expect fun isIosPlatform(): Boolean
