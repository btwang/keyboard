// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.keyboard
import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970
actual fun nowMillis(): Long = (NSDate().timeIntervalSince1970 * 1000).toLong()
