// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-18.
package com.app.keyboard.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log

/**
 * 接收 PackageInstaller 会话结果。
 * STATUS_PENDING_USER_ACTION 时系统会给出确认 Intent，必须由我们启动它，
 * 用户点「安装」后才真正覆盖安装。
 */
class UpdateInstallReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_RESULT = "com.xp.keyboard.action.INSTALL_RESULT"
        private const val TAG = "UpdateInstall"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirm != null) {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(confirm) }
                        .onFailure { Log.w(TAG, "start confirm activity failed", it) }
                } else {
                    Log.w(TAG, "pending user action without confirm intent")
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Log.i(TAG, "install success")
            else -> Log.w(
                TAG,
                "install failed status=$status msg=" +
                    intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE),
            )
        }
    }
}

