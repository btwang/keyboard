// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-18.
package com.app.keyboard.diagnostics

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File

/**
 * 只读地把诊断报告目录暴露给系统分享面板。
 * 单独实现一个 provider，避免为了 FileProvider 引入新版 androidx.core（会抬高 compileSdk）。
 */
class DiagFileProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val context = context ?: return null
        val segments = uri.pathSegments
        // update/<name>：升级包；<name>：诊断报告（兼容早期只有一段的 URI）
        val (dir, name) = if (segments.size >= 2 && segments[0] == "update") {
            File(context.cacheDir, "update") to segments[1]
        } else {
            File(context.getExternalFilesDir(null) ?: context.filesDir, "diag") to (segments.lastOrNull() ?: return null)
        }
        val file = File(dir, File(name).name)
        if (!file.exists()) return null
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String =
        if (uri.pathSegments.firstOrNull() == "update") "application/vnd.android.package-archive" else "text/plain"

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}
