// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.runtime.Composable

/** 返回一个可在点击时调用的打开外部链接函数。 */
@Composable
expect fun rememberOpenUrl(): (String) -> Unit
