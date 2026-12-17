// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.prefs

/**
 * 跨平台创建 [AppPreferences]。
 *
 * @param platformContext Android 传 Application/Activity Context；iOS 传 null。
 */
expect fun createAppPreferences(platformContext: Any? = null): AppPreferences
