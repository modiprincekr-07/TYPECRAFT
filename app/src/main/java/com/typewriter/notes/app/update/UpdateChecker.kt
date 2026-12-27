package com.typewriter.notes.app.update

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.core.content.FileProvider
import com.typewriter.notes.app.BuildConfig
import com.typewriter.notes.app.data.repository.BackupSerializer
import java.io.BufferedReader
import java.io.File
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
    val apkDownloadUrl: String?,
    val htmlUrl: String
) {
    /**
     * Strictly prefers the direct `.apk` asset `browser_download_url`; falls back to the
     * specific release page (`html_url`) only if no `.apk` asset was attached.
     */
    val downloadUrl: String
        get() = apkDownloadUrl ?: htmlUrl
}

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

sealed interface UpdateDownloadOutcome {
    data class Enqueued(val downloadId: Long, val fileName: String) : UpdateDownloadOutcome
    data class OpenedExternally(val url: String) : UpdateDownloadOutcome
    data object Failed : UpdateDownloadOutcome
}

/**
 * Lightweight GitHub Releases update checker & in-app APK downloader using
 * [HttpURLConnection], pure-Kotlin JSON parsing, and Android [DownloadManager].
 */
object UpdateChecker {

    const val GITHUB_REPO_URL = "https://github.com/modiprincekr-07/Typewriter-Notes"
    const val GITHUB_RELEASES_URL = "https://github.com/modiprincekr-07/Typewriter-Notes/releases"
    const val LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/modiprincekr-07/Typewriter-Notes/releases/latest"

    const val DEVELOPER_NAME = "Prince Kumar Modi"
    const val DEVELOPER_HANDLE = "@modiprincekr"
    const val DEVELOPER_BIO =
        "Building minimalist, privacy-first, open-source Android apps with tactile focus."
    const val TELEGRAM_URL = "https://t.me/modiprincekr"
    const val OTHER_APP_THE_DIALER_URL = "https://github.com/modiprincekr-07/The-Dialer"

    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 8_000
    internal const val PREFS_UPDATE_DOWNLOADS = "typecraft_update_downloads"
    internal const val KEY_ACTIVE_DOWNLOAD_ID = "active_apk_download_id"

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
        version.trim().trimStart { it == 'v' || it == 'V' }.trim()

    internal fun parseSemVer(version: String): SemVer? {
        val withoutBuild = normalizeVersion(version).substringBefore('+').trim()
        if (withoutBuild.isEmpty()) return null

        val dashIndex = withoutBuild.indexOf('-')
        val coreStr = if (dashIndex >= 0) withoutBuild.substring(0, dashIndex) else withoutBuild
        val preStr = if (dashIndex >= 0) withoutBuild.substring(dashIndex + 1) else ""

        val coreParts = coreStr.split('.').map { segment ->
            val value = segment.trim().toIntOrNull() ?: return null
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
     * Compares [candidateVersion] against [currentVersion] after normalizing both.
     * Returns > 0 if candidate is strictly newer, 0 if equal, < 0 if older, or null if invalid.
     */
    fun compareVersions(candidateVersion: String, currentVersion: String): Int? {
        val candidate = parseSemVer(normalizeVersion(candidateVersion)) ?: return null
        val current = parseSemVer(normalizeVersion(currentVersion)) ?: return null
        return candidate.compareTo(current)
    }

    fun isUpdateAvailable(latestTag: String, currentVersion: String): Boolean {
        val normalizedRemote = normalizeVersion(latestTag)
        val normalizedLocal = normalizeVersion(currentVersion)
        if (normalizedRemote.equals(normalizedLocal, ignoreCase = true)) return false
        return (compareVersions(normalizedRemote, normalizedLocal) ?: 0) > 0
    }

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
                        url.substringBefore('?').endsWith(".apk", ignoreCase = true))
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
            apkDownloadUrl = apkDownloadUrl,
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

    /**
     * Enqueues a direct APK download via [DownloadManager] into `Downloads/TypewriterNotes-<version>.apk`.
     * Falls back to opening the direct `.apk` URL (or release page if no `.apk` asset exists)
     * only if [DownloadManager] cannot enqueue the request.
     */
    fun downloadAndInstallUpdate(
        context: Context,
        release: GitHubReleaseInfo
    ): UpdateDownloadOutcome {
        val apkUrl = release.apkDownloadUrl
        if (apkUrl.isNullOrBlank()) {
            return if (openExternalUrl(context, release.htmlUrl)) {
                UpdateDownloadOutcome.OpenedExternally(release.htmlUrl)
            } else {
                UpdateDownloadOutcome.Failed
            }
        }

        val safeVersion = release.normalizedVersion.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val fileName = "TypewriterNotes-$safeVersion.apk"

        val enqueuedId = runCatching {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                ?: error("DownloadManager unavailable")

            val request = DownloadManager.Request(Uri.parse(apkUrl)).apply {
                setTitle("Typewriter Notes v${release.normalizedVersion}")
                setDescription("Downloading update APK...")
                setMimeType("application/vnd.android.package-archive")
                setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                )
                setAllowedOverMetered(true)
                setAllowedOverRoaming(true)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                } else {
                    setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
                }
            }
            dm.enqueue(request)
        }.getOrNull()

        if (enqueuedId != null && enqueuedId > 0L) {
            context.applicationContext
                .getSharedPreferences(PREFS_UPDATE_DOWNLOADS, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_ACTIVE_DOWNLOAD_ID, enqueuedId)
                .apply()
            return UpdateDownloadOutcome.Enqueued(downloadId = enqueuedId, fileName = fileName)
        }

        return if (openExternalUrl(context, apkUrl)) {
            UpdateDownloadOutcome.OpenedExternally(apkUrl)
        } else {
            UpdateDownloadOutcome.Failed
        }
    }

    internal fun launchApkInstaller(context: Context, localUriString: String?, downloadId: Long) {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        val contentUri: Uri? = resolveInstallUri(context, dm, localUriString, downloadId)
        if (contentUri == null) return

        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(installIntent) }
    }

    private fun resolveInstallUri(
        context: Context,
        dm: DownloadManager?,
        localUriString: String?,
        downloadId: Long
    ): Uri? {
        if (!localUriString.isNullOrBlank()) {
            val parsed = Uri.parse(localUriString)
            if (parsed.scheme == "file" && !parsed.path.isNullOrBlank()) {
                val file = File(parsed.path!!)
                if (file.exists()) {
                    val providerUri = runCatching {
                        FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            file
                        )
                    }.getOrNull()
                    if (providerUri != null) return providerUri
                }
            } else if (parsed.scheme == "content") {
                return parsed
            }
        }
        return runCatching { dm?.getUriForDownloadedFile(downloadId) }.getOrNull()
    }

    fun formatReleaseNotesSnippet(rawBody: String, maxChars: Int = 280): String {
        val cleaned = rawBody
            .lineSequence()
            .map { line ->
                line.trim()
                    .replace(Regex("^#+\\s*"), "")
                    .replace("**", "")
                    .replace("__", "")
                    .replace("`", "")
                    .replace(Regex("^[-*]\\s+"), "• ")
                    .trim()
            }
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
