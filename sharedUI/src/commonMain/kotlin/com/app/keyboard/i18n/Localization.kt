// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.i18n

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** 界面语言。默认中文。 */
enum class AppLanguage(val code: String, val displayName: String) {
    ZH("zh", "中文"),
    EN("en", "English"),
    ;

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ZH
    }
}

/**
 * 全局语言状态。Compose 读取 [language] 时自动订阅，因此调用方无需额外刷新：
 * 切换语言 -> 读取过 [t] 的组合都会重组。
 */
object LocaleState {
    var language: AppLanguage by mutableStateOf(AppLanguage.ZH)
        private set

    fun set(language: AppLanguage) {
        this.language = language
    }

    /** 启动时用持久化的语言码初始化。 */
    fun load(code: String?) {
        language = AppLanguage.fromCode(code)
    }
}

/** 双语字符串：中文优先，英文为回退语言。 */
fun t(zh: String, en: String): String =
    if (LocaleState.language == AppLanguage.ZH) zh else en
