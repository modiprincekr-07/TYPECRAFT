package com.typewriter.notes.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun `repository constants point to Typewriter-Notes and expected developer links`() {
        assertEquals(
            "https://github.com/modiprincekr-07/Typewriter-Notes",
            UpdateChecker.GITHUB_REPO_URL
        )
        assertEquals(
            "https://github.com/modiprincekr-07/Typewriter-Notes/releases",
            UpdateChecker.GITHUB_RELEASES_URL
        )
        assertEquals(
            "https://api.github.com/repos/modiprincekr-07/Typewriter-Notes/releases/latest",
            UpdateChecker.LATEST_RELEASE_API_URL
        )
        assertEquals("https://t.me/modiprincekr", UpdateChecker.TELEGRAM_URL)
        assertEquals(
            "https://github.com/modiprincekr-07/The-Dialer",
            UpdateChecker.OTHER_APP_THE_DIALER_URL
        )
    }

    @Test
    fun `semantic version comparison detects newer versions and rejects v1_0_0 equal to 1_0_0`() {
        assertTrue(UpdateChecker.isUpdateAvailable("v1.0.1", "1.0.0"))
        assertTrue(UpdateChecker.isUpdateAvailable("V1.2.0", "1.0.9"))
        assertTrue(UpdateChecker.isUpdateAvailable("1.10.0", "1.2.0"))
        assertTrue(UpdateChecker.isUpdateAvailable("v1.0.0", "1.0.0-rc.1"))

        assertEquals(0, UpdateChecker.compareVersions("v1.0.0", "1.0.0"))
        assertEquals(0, UpdateChecker.compareVersions(" v1.0.0 ", "1.0.0"))
        assertEquals(0, UpdateChecker.compareVersions("1.0.0", "v1.0.0"))
        assertEquals(0, UpdateChecker.compareVersions("v1.2", "1.2.0"))

        assertFalse(UpdateChecker.isUpdateAvailable("v1.0.0", "1.0.0"))
        assertFalse(UpdateChecker.isUpdateAvailable("V1.0.0", "1.0.0"))
        assertFalse(UpdateChecker.isUpdateAvailable("1.0.0", "1.0.0"))
        assertFalse(UpdateChecker.isUpdateAvailable("v0.1.0", "1.0.0"))
        assertFalse(UpdateChecker.isUpdateAvailable("v1.0.0-beta.1", "1.0.0"))
        assertNull(UpdateChecker.compareVersions("invalid", "1.0.0"))
        assertFalse(UpdateChecker.isUpdateAvailable("invalid", "1.0.0"))
    }

    @Test
    fun `parseLatestRelease strictly prefers apk asset url and cleans release notes`() {
        val withApkJson = """
            {
              "tag_name": "v1.2.3",
              "html_url": "https://github.com/modiprincekr-07/Typewriter-Notes/releases/tag/v1.2.3",
              "body": "### Highlights\n- **Added** About page\n- Direct `DownloadManager` updates",
              "assets": [
                {
                  "name": "checksums.txt",
                  "browser_download_url": "https://example.com/checksums.txt"
                },
                {
                  "name": "typewriter-notes-v1.2.3.apk",
                  "browser_download_url": "https://github.com/modiprincekr-07/Typewriter-Notes/releases/download/v1.2.3/typewriter-notes-v1.2.3.apk"
                }
              ]
            }
        """.trimIndent()

        val parsed = UpdateChecker.parseLatestRelease(withApkJson)
        assertNotNull(parsed)
        assertEquals("v1.2.3", parsed!!.tagName)
        assertEquals("1.2.3", parsed.normalizedVersion)
        assertEquals(
            "https://github.com/modiprincekr-07/Typewriter-Notes/releases/download/v1.2.3/typewriter-notes-v1.2.3.apk",
            parsed.apkDownloadUrl
        )
        assertEquals(parsed.apkDownloadUrl, parsed.downloadUrl)

        val cleanedNotes = UpdateChecker.formatReleaseNotesSnippet(parsed.releaseNotes)
        assertFalse(cleanedNotes.contains("###"))
        assertFalse(cleanedNotes.contains("**"))
        assertFalse(cleanedNotes.contains("`"))
        assertTrue(cleanedNotes.contains("Highlights"))
        assertTrue(cleanedNotes.contains("• Added About page"))

        val noApkJson = """
            {
              "tag_name": "v1.2.4",
              "html_url": "https://github.com/modiprincekr-07/Typewriter-Notes/releases/tag/v1.2.4",
              "body": null,
              "assets": []
            }
        """.trimIndent()

        val fallback = UpdateChecker.parseLatestRelease(noApkJson)
        assertNotNull(fallback)
        assertNull(fallback!!.apkDownloadUrl)
        assertEquals(
            "https://github.com/modiprincekr-07/Typewriter-Notes/releases/tag/v1.2.4",
            fallback.downloadUrl
        )
        assertEquals("", fallback.releaseNotes)
    }
}
