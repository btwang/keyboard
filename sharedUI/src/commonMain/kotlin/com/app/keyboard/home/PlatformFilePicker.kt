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
