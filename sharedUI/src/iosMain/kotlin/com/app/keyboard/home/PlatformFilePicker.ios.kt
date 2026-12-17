// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerMode
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UISceneActivationStateForegroundActive
import platform.UIKit.UIWindowScene
import platform.UIKit.UIViewController
import platform.darwin.NSObject

@Composable
actual fun rememberFilePicker(): FilePickerLauncher = remember {
    IosFilePickerLauncher()
}

private class IosFilePickerLauncher : FilePickerLauncher {
    private var strongDelegate: PickerDelegate? = null

    override fun launch(
        mimeTypes: List<String>,
        onFileSelected: (String?) -> Unit,
    ) {
        val topController = findTopViewController()
        if (topController == null) {
            onFileSelected(null)
            return
        }

        val picker = UIDocumentPickerViewController(
            documentTypes = listOf("public.zip-archive"),
            inMode = UIDocumentPickerMode.UIDocumentPickerModeImport,
        )
        val delegate = PickerDelegate(
            onResult = { path ->
                strongDelegate = null
                onFileSelected(path)
            },
        )
        strongDelegate = delegate
        picker.setDelegate(delegate)
        topController.presentViewController(picker, animated = true, completion = null)
    }
}

private class PickerDelegate(
    private val onResult: (String?) -> Unit,
) : NSObject(), UIDocumentPickerDelegateProtocol {

    override fun documentPicker(
        controller: UIDocumentPickerViewController,
        didPickDocumentsAtURLs: List<*>,
    ) {
        val url = didPickDocumentsAtURLs.firstOrNull() as? NSURL
        // import 模式下 URL 已指向 app 临时目录中的副本，可直接访问
        onResult(url?.path)
    }

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
        onResult(null)
    }
}

private fun findTopViewController(): UIViewController? {
    val windowScenes = UIApplication.sharedApplication.connectedScenes
        .mapNotNull { it as? UIWindowScene }
    val scene = windowScenes
        .firstOrNull { it.activationState == UISceneActivationStateForegroundActive }
        ?: windowScenes.firstOrNull()
        ?: return null

    var top: UIViewController? = scene.keyWindow()?.rootViewController
    while (top?.presentedViewController != null) {
        top = top.presentedViewController
    }
    return top
}
