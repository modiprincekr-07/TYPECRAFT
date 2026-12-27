package com.typewriter.notes.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun `semantic version comparison detects newer versions with or without leading v`() {
        assertTrue(UpdateChecker.isUpdateAvailable("v1.0.1", "1.0.0"))
        assertTrue(UpdateChecker.isUpdateAvailable("V1.2.0", "1.0.9"))
        assertTrue(UpdateChecker.isUpdateAvailable("1.10.0", "1.2.0"))
        assertTrue(UpdateChecker.isUpdateAvailable("0.2.0", "0.1.0"))
        assertTrue(UpdateChecker.isUpdateAvailable("v1.0.0", "1.0.0-rc.1"))
    }

    @Test
    fun `semantic version comparison treats equal and older versions as up to date`() {
        assertEquals(0, UpdateChecker.compareVersions("v1.0.0", "1.0.0"))
        assertEquals(0, UpdateChecker.compareVersions("1.0.0", "1.0.0"))
        assertEquals(0, UpdateChecker.compareVersions("v1.2", "1.2.0"))

        assertFalse(UpdateChecker.isUpdateAvailable("1.0.0", "1.0.0"))
        assertFalse(UpdateChecker.isUpdateAvailable("v1.0.0", "1.0.0"))
        assertFalse(UpdateChecker.isUpdateAvailable("v0.1.0", "0.2.0"))
        assertFalse(UpdateChecker.isUpdateAvailable("v1.0.0-beta.1", "1.0.0"))
        assertNull(UpdateChecker.compareVersions("invalid", "1.0.0"))
        assertFalse(UpdateChecker.isUpdateAvailable("invalid", "1.0.0"))
    }

    @Test
    fun `parseLatestRelease extracts tag body apk asset url and falls back to html url`() {
        val withApkJson = """
            {
              "tag_name": "v1.2.3",
              "html_url": "https://github.com/modiprincekr-07/TYPECRAFT/releases/tag/v1.2.3",
              "body": "### Highlights\n- Added About page\n- Added update checker",
              "assets": [
                {
                  "name": "checksums.txt",
                  "browser_download_url": "https://example.com/checksums.txt"
                },
                {
                  "name": "typewriter-notes-v1.2.3.apk",
                  "browser_download_url": "https://github.com/modiprincekr-07/TYPECRAFT/releases/download/v1.2.3/typewriter-notes-v1.2.3.apk"
                }
              ]
            }
        """.trimIndent()

        val parsed = UpdateChecker.parseLatestRelease(withApkJson)
        assertNotNull(parsed)
        assertEquals("v1.2.3", parsed!!.tagName)
        assertEquals("1.2.3", parsed.normalizedVersion)
        assertTrue(parsed.releaseNotes.contains("Added About page"))
        assertEquals(
            "https://github.com/modiprincekr-07/TYPECRAFT/releases/download/v1.2.3/typewriter-notes-v1.2.3.apk",
            parsed.downloadUrl
        )

        val noApkJson = """
            {
              "tag_name": "v1.2.4",
              "html_url": "https://github.com/modiprincekr-07/TYPECRAFT/releases/tag/v1.2.4",
              "body": null,
              "assets": []
            }
        """.trimIndent()

        val fallback = UpdateChecker.parseLatestRelease(noApkJson)
        assertNotNull(fallback)
        assertEquals("https://github.com/modiprincekr-07/TYPECRAFT/releases/tag/v1.2.4", fallback!!.downloadUrl)
        assertEquals("", fallback.releaseNotes)
    }
}
