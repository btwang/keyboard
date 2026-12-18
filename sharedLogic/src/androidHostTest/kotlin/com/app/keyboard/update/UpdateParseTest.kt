// SPDX-License-Identifier: AGPL-3.0-only
package com.app.keyboard.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateParseTest {
    private val releaseJson = """
    {
      "tag_name": "v1.5",
      "html_url": "https://github.com/btwang/keyboard/releases/tag/v1.5",
      "body": "## 1.5\n- 新增应用内升级\n- 修复滑动手感",
      "assets": [
        {"name": "keyboard-android-1.5.apk", "size": 11534336,
         "browser_download_url": "https://github.com/btwang/keyboard/releases/download/v1.5/keyboard-android-1.5.apk"}
      ]
    }
    """.trimIndent()

    private val manifestJson = """
    {
      "version": "1.5",
      "size": 11534336,
      "notes": "新增应用内升级",
      "page": "https://github.com/btwang/keyboard/releases",
      "urls": [
        "https://github.com/btwang/keyboard/releases/download/v1.5/keyboard-android-1.5.apk",
        "https://example.com/keyboard-android-1.5.apk"
      ]
    }
    """.trimIndent()

    @Test
    fun parsesGithubRelease() {
        val info = parseGithubRelease(releaseJson, "1.4")
        assertNotNull(info)
        assertEquals("1.5", info!!.versionName)
        assertEquals(1, info.urls.size)
        assertTrue(info.urls[0].endsWith("keyboard-android-1.5.apk"))
        assertEquals(11534336L, info.sizeBytes)
        assertTrue(info.notes.contains("应用内升级"))
    }

    @Test
    fun githubReleaseUpToDate() {
        assertNull(parseGithubRelease(releaseJson, "1.5"))
        assertNull(parseGithubRelease(releaseJson, "1.6"))
    }

    @Test
    fun parsesManifest() {
        val info = parseManifest(manifestJson, "1.4")
        assertNotNull(info)
        assertEquals(2, info!!.urls.size)
        assertEquals(11534336L, info.sizeBytes)
        assertNull(parseManifest(manifestJson, "1.5"))
    }

    @Test
    fun parsesCaddyListing() {
        val listing = """
        [{"name":"keyboard-android-1.5.apk","size":11028663,"url":"./keyboard-android-1.5.apk"},
         {"name":"keyboard-android-1.10.apk","size":12000000,"url":"./keyboard-android-1.10.apk"},
         {"name":"latest.json","size":300,"url":"./latest.json"}]
        """.trimIndent()
        val info = parseListing(listing, "https://whyxp.xyz:8000/dl/", "1.5")
        assertNotNull(info)
        assertEquals("1.10", info!!.versionName)
        assertEquals(12000000L, info.sizeBytes)
        assertEquals("https://whyxp.xyz:8000/dl/keyboard-android-1.10.apk", info.urls[0])
        assertNull(parseListing(listing, "https://whyxp.xyz:8000/dl/", "1.10"))
    }

    @Test
    fun comparesVersions() {
        assertTrue(compareVersions("v1.4", "1.3") > 0)
        assertEquals(0, compareVersions("v1.3", "1.3"))
        assertTrue(compareVersions("v1.10", "1.9") > 0)
        assertTrue(compareVersions("1.0", "1.1") < 0)
    }
}
