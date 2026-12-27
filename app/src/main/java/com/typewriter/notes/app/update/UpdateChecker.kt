package com.typewriter.notes.app.update

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.typewriter.notes.app.BuildConfig
import com.typewriter.notes.app.data.repository.BackupSerializer
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class GitHubReleaseInfo(
    val tagName: String,
    val normalizedVersion: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val htmlUrl: String
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: GitHubReleaseInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult
}

sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data class UpToDate(val version: String) : UpdateStatus
    data class Available(val release: GitHubReleaseInfo) : UpdateStatus
    data class Error(val message: String) : UpdateStatus
}

/**
 * Lightweight GitHub Releases update checker using standard [HttpURLConnection]
 * and pure-Kotlin JSON parsing with semantic version comparison.
 */
object UpdateChecker {

    const val GITHUB_REPO_URL = "https://github.com/modiprincekr-07/TYPECRAFT"
    const val GITHUB_RELEASES_URL = "https://github.com/modiprincekr-07/TYPECRAFT/releases"
    const val LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/modiprincekr-07/TYPECRAFT/releases/latest"

    const val DEVELOPER_NAME = "Prince Kumar Modi"
    const val DEVELOPER_HANDLE = "@modiprincekr"
    const val DEVELOPER_BIO =
        "Crafting minimalist, privacy-first, open-source Android apps with tactile focus."

    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 8_000

    internal data class SemVer(
        val core: List<Int>,
        val preRelease: List<String>
    ) : Comparable<SemVer> {
        override fun compareTo(other: SemVer): Int {
            val maxCore = maxOf(core.size, other.core.size)
            for (i in 0 until maxCore) {
                val lhs = core.getOrElse(i) { 0 }
                val rhs = other.core.getOrElse(i) { 0 }
                if (lhs != rhs) return lhs.compareTo(rhs)
            }
            if (preRelease.isEmpty() && other.preRelease.isEmpty()) return 0
            if (preRelease.isEmpty()) return 1
            if (other.preRelease.isEmpty()) return -1
            val maxPre = maxOf(preRelease.size, other.preRelease.size)
            for (i in 0 until maxPre) {
                val lhs = preRelease.getOrNull(i) ?: return -1
                val rhs = other.preRelease.getOrNull(i) ?: return 1
                val lhsNum = lhs.toIntOrNull()
                val rhsNum = rhs.toIntOrNull()
                val cmp = when {
                    lhsNum != null && rhsNum != null -> lhsNum.compareTo(rhsNum)
                    lhsNum != null -> -1
                    rhsNum != null -> 1
                    else -> lhs.compareTo(rhs)
                }
                if (cmp != 0) return cmp
            }
            return 0
        }
    }

    fun normalizeVersion(version: String): String =
        version.trim().removePrefix("v").removePrefix("V").trim()

    internal fun parseSemVer(version: String): SemVer? {
        val withoutBuild = normalizeVersion(version).substringBefore('+').trim()
        if (withoutBuild.isEmpty()) return null

        val dashIndex = withoutBuild.indexOf('-')
        val coreStr = if (dashIndex >= 0) withoutBuild.substring(0, dashIndex) else withoutBuild
        val preStr = if (dashIndex >= 0) withoutBuild.substring(dashIndex + 1) else ""

        val coreParts = coreStr.split('.').map { segment ->
            val value = segment.toIntOrNull() ?: return null
            if (value < 0) return null
            value
        }
        if (coreParts.isEmpty()) return null

        val preParts = if (preStr.isBlank()) {
            emptyList()
        } else {
            preStr.split('.').filter { it.isNotBlank() }
        }
        return SemVer(core = coreParts, preRelease = preParts)
    }

    /**
     * Compares [candidateVersion] against [currentVersion].
     * Returns > 0 if candidate is newer, 0 if equal, < 0 if older, or null if invalid.
     */
    fun compareVersions(candidateVersion: String, currentVersion: String): Int? {
        val candidate = parseSemVer(candidateVersion) ?: return null
        val current = parseSemVer(currentVersion) ?: return null
        return candidate.compareTo(current)
    }

    fun isUpdateAvailable(latestTag: String, currentVersion: String): Boolean =
        (compareVersions(latestTag, currentVersion) ?: 0) > 0

    fun parseLatestRelease(rawJson: String): GitHubReleaseInfo? {
        val root = runCatching { BackupSerializer.parseJsonObject(rawJson) }.getOrNull()
            ?: return null

        val tagName = (root["tag_name"] as? String)?.trim().orEmpty()
        if (tagName.isEmpty()) return null

        val htmlUrl = (root["html_url"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            ?: GITHUB_RELEASES_URL
        val body = (root["body"] as? String)?.trim().orEmpty()

        val apkDownloadUrl = (root["assets"] as? List<*>)
            .orEmpty()
            .asSequence()
            .mapNotNull { it as? Map<*, *> }
            .mapNotNull { asset ->
                val name = (asset["name"] as? String)?.trim().orEmpty()
                val url = (asset["browser_download_url"] as? String)?.trim().orEmpty()
                if (url.isNotEmpty() &&
                    (name.endsWith(".apk", ignoreCase = true) ||
                        url.endsWith(".apk", ignoreCase = true))
                ) {
                    url
                } else {
                    null
                }
            }
            .firstOrNull()

        return GitHubReleaseInfo(
            tagName = tagName,
            normalizedVersion = normalizeVersion(tagName),
            releaseNotes = body,
            downloadUrl = apkDownloadUrl ?: htmlUrl,
            htmlUrl = htmlUrl
        )
    }

    suspend fun checkForUpdates(
        currentVersion: String = BuildConfig.VERSION_NAME,
        endpointUrl: String = LATEST_RELEASE_API_URL
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(endpointUrl)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "TypewriterNotes/${normalizeVersion(currentVersion)}")
            }

            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                return@withContext UpdateCheckResult.Failed("GitHub returned HTTP $responseCode")
            }

            val payload = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use {
                it.readText()
            }
            val release = parseLatestRelease(payload)
                ?: return@withContext UpdateCheckResult.Failed("Invalid release metadata")

            if (isUpdateAvailable(release.tagName, currentVersion)) {
                UpdateCheckResult.UpdateAvailable(release)
            } else {
                UpdateCheckResult.UpToDate(normalizeVersion(currentVersion))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            UpdateCheckResult.Failed(t.message ?: "Unable to reach GitHub")
        } finally {
            connection?.disconnect()
        }
    }

    fun formatReleaseNotesSnippet(rawBody: String, maxChars: Int = 280): String {
        val cleaned = rawBody
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
            .trim()
        if (cleaned.isEmpty()) return "Bug fixes, refinements, and performance improvements."
        if (cleaned.length <= maxChars) return cleaned
        return cleaned.take(maxChars).trimEnd() + "..."
    }

    fun openExternalUrl(context: Context, url: String): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
