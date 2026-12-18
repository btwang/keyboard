// SPDX-License-Identifier: AGPL-3.0-only
package com.app.keyboard.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateParseTest {
    private val fixture = """
    {
      "tag_name": "v1.4",
      "html_url": "https://github.com/btwang/keyboard/releases/tag/v1.4",
      "body": "## 1.4\n- 新增应用内升级\n- 修复滑动手感",
      "assets": [
        {"name": "keyboard-android-1.4.apk", "size": 11534336,
         "browser_download_url": "https://github.com/btwang/keyboard/releases/download/v1.4/keyboard-android-1.4.apk"}
      ]
    }
    """.trimIndent()

    @Test
    fun parsesRelease() {
        assertEquals("v1.4", jsonString(fixture, "tag_name"))
        val asset = pickApkAsset(fixture)
        assertNotNull(asset)
        assertTrue(asset!!.url.endsWith("keyboard-android-1.4.apk"))
        assertEquals(11534336L, asset.size)
        assertTrue(jsonString(fixture, "body")!!.contains("应用内升级"))
    }

    @Test
    fun comparesVersions() {
        assertTrue(compareVersions("v1.4", "1.3") > 0)
        assertEquals(0, compareVersions("v1.3", "1.3"))
        assertTrue(compareVersions("v1.10", "1.9") > 0)
        assertTrue(compareVersions("1.0", "1.1") < 0)
    }
}
