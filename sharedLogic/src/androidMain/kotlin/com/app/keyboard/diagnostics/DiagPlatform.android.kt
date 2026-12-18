// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-18.
package com.app.keyboard.diagnostics

import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.view.Display
import android.view.WindowManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Android 侧上下文注入（MainActivity 调用一次即可）。 */
object DiagAndroid {
    @Volatile
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    internal fun context(): Context? = appContext
}

internal actual object DiagLock {
    actual fun <T> run(block: () -> T): T = synchronized(this) { block() }
}

actual object DiagPlatform {
    actual fun deviceInfo(): List<Pair<String, String>> {
        val context = DiagAndroid.context()
        val out = mutableListOf<Pair<String, String>>()
        if (context != null) {
            val versionName = runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            }.getOrNull() ?: "-"
            out += "应用" to "${context.packageName} $versionName"
        }
        out += "设备" to "${Build.MANUFACTURER} ${Build.MODEL}"
        out += "硬件" to "${Build.BOARD} / ${Build.HARDWARE}"
        out += "系统" to "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        if (context != null) {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            val display = wm?.defaultDisplay
            if (display != null) {
                val mode = display.mode
                out += "屏幕" to "${mode.physicalWidth}x${mode.physicalHeight} @ ${"%.1f".format(mode.refreshRate)}Hz"
                val rotation = when (display.rotation) {
                    android.view.Surface.ROTATION_90, android.view.Surface.ROTATION_270 -> "横屏"
                    else -> "竖屏"
                }
                out += "方向" to rotation
            }
            val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            out += "省电模式" to if (power?.isPowerSaveMode == true) "开" else "关"
        }
        val adapter = BluetoothAdapter.getDefaultAdapter()
        out += "蓝牙" to if (adapter == null) "不可用" else if (adapter.isEnabled) "已开启" else "已关闭"
        return out
    }

    actual fun wallClock(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.getDefault()).format(Date())

    actual fun saveReport(fileName: String, content: String): String? {
        val context = DiagAndroid.context() ?: return null
        return runCatching {
            val dir = File(
                context.getExternalFilesDir(null) ?: context.filesDir,
                "diag",
            )
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, fileName)
            file.writeText(content)
            file.absolutePath
        }.getOrNull()
    }

    actual fun shareReport(path: String) {
        val context = DiagAndroid.context() ?: return
        runCatching {
            val file = File(path)
            val uri = android.net.Uri.parse(
                "content://${context.packageName}.fileprovider/${file.name}",
            )
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Keyboard 诊断日志")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(send, "分享诊断日志").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    actual fun reportDirectoryLabel(): String {
        val context = DiagAndroid.context() ?: return "-"
        val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "diag")
        return dir.absolutePath
    }
}
