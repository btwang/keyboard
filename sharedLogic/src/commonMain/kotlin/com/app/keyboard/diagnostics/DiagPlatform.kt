// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-18.
package com.app.keyboard.diagnostics

/** 跨线程写日志用的锁；iOS 实现直接执行。 */
internal expect object DiagLock {
    fun <T> run(block: () -> T): T
}

/** 平台相关信息与报告落盘/分享。 */
expect object DiagPlatform {
    /** 设备、系统、屏幕等排查必需的环境信息。 */
    fun deviceInfo(): List<Pair<String, String>>

    /** 人类可读的本地时间。 */
    fun wallClock(): String

    /** 写入报告文件，返回绝对路径；失败返回 null。 */
    fun saveReport(fileName: String, content: String): String?

    /** 调起系统分享面板（Android）；iOS 暂不实现。 */
    fun shareReport(path: String)

    /** 报告文件所在目录的可读描述，用于界面提示。 */
    fun reportDirectoryLabel(): String
}
