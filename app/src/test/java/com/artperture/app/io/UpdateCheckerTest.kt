package com.artperture.app.io

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun isNewerVersionComparesSemanticVersionsCorrectly() {
        assertTrue(UpdateChecker.isNewerVersion("v1.0.1", "1.0.0"))
        assertTrue(UpdateChecker.isNewerVersion("v1.2.0", "1.1.9"))
        assertTrue(UpdateChecker.isNewerVersion("2.0.0", "v1.9.9"))
        assertFalse(UpdateChecker.isNewerVersion("v1.0.0", "1.0.0"))
        assertFalse(UpdateChecker.isNewerVersion("v0.9.5", "1.0.0"))
        assertFalse(UpdateChecker.isNewerVersion("", "1.0.0"))
        assertFalse(UpdateChecker.isNewerVersion("v1.beta.5", "1.2.0"))
        assertTrue(UpdateChecker.isNewerVersion("v1.2.1+build42", "1.2.0"))
    }

    @Test
    fun parseReleaseIfNewerRejectsNonGitHubDownloadUrls() {
        val spoofedJson = """
            {
              "tag_name": "v2.0.0",
              "html_url": "https://evil.example.com/fake",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "artperture.apk",
                  "browser_download_url": "https://evil.example.com/artperture.apk"
                }
              ]
            }
        """.trimIndent()
        assertNull(UpdateChecker.parseReleaseIfNewer(spoofedJson, "1.0.0"))
    }

    @Test
    fun parseReleaseIfNewerPrefersApkAssetAndSkipsDraftsOrOlderVersions() {
        val releaseJson = """
            {
              "tag_name": "v1.1.0",
              "html_url": "https://github.com/Weyd-IE/Artperture/releases/tag/v1.1.0",
              "body": "Added Blocky Relief and Multi-Filter stack.",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "artperture-v1.1.0.apk",
                  "browser_download_url": "https://github.com/Weyd-IE/Artperture/releases/download/v1.1.0/artperture-v1.1.0.apk"
                }
              ]
            }
        """.trimIndent()

        val update = UpdateChecker.parseReleaseIfNewer(releaseJson, "1.0.0")
        assertNotNull(update)
        assertEquals("v1.1.0", update!!.versionTag)
        assertTrue(update.downloadUrl.endsWith(".apk"))

        assertNull(UpdateChecker.parseReleaseIfNewer(releaseJson, "1.1.0"))
        assertNull(UpdateChecker.parseReleaseIfNewer(releaseJson, "1.2.0"))
    }
}
