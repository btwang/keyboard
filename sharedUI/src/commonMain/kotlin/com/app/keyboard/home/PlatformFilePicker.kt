// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.runtime.Composable

/**
 * 返回一个文件选择器启动函数。
 * 调用后会打开平台文件选择器，用户选择后通过 onFileSelected 回调返回文件路径。
 */
@Composable
expect fun rememberFilePicker(): FilePickerLauncher

interface FilePickerLauncher {
    fun launch(
        mimeTypes: List<String>,
        onFileSelected: (filePath: String?) -> Unit,
    )
}
