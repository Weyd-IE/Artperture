package com.artperture.app.io

import android.content.Context
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val versionTag: String,
    val downloadUrl: String,
    val releaseNotes: String = "",
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val update: AppUpdateInfo) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class Failed(val reason: String) : UpdateCheckResult
}

/**
 * Offline-first passive update checker against GitHub Releases.
 * Silently returns null whenever the device is offline, throttled, or up to date.
 */
object UpdateChecker {

    private const val RELEASES_LATEST_API = "https://api.github.com/repos/Weyd-IE/Artperture/releases/latest"
    private const val PREFS_NAME = "artperture_update_prefs"
    private const val KEY_LAST_CHECK_MS = "last_check_ms"
    private const val KEY_DISMISSED_TAG = "dismissed_tag"
    private const val KEY_CACHED_TAG = "cached_tag"
    private const val KEY_CACHED_URL = "cached_url"
    private const val CHECK_INTERVAL_MS = 60L * 60L * 1000L // 1 hour
    private const val TIMEOUT_MS = 8000

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class GitHubReleaseDto(
        @SerialName("tag_name") val tagName: String = "",
        @SerialName("html_url") val htmlUrl: String = "",
        @SerialName("body") val body: String = "",
        @SerialName("draft") val draft: Boolean = false,
        @SerialName("prerelease") val prerelease: Boolean = false,
        @SerialName("assets") val assets: List<GitHubAssetDto> = emptyList(),
    )

    @Serializable
    private data class GitHubAssetDto(
        @SerialName("name") val name: String = "",
        @SerialName("browser_download_url") val downloadUrl: String = "",
    )

    fun checkForUpdate(
        context: Context,
        currentVersion: String,
        forceCheck: Boolean = false,
    ): AppUpdateInfo? = when (val result = checkForUpdateDetailed(context, currentVersion, forceCheck)) {
        is UpdateCheckResult.UpdateAvailable -> result.update
        else -> null
    }

    fun checkForUpdateDetailed(
        context: Context,
        currentVersion: String,
        forceCheck: Boolean = false,
    ): UpdateCheckResult {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val elapsed = now - prefs.getLong(KEY_LAST_CHECK_MS, 0L)
        val dismissed = prefs.getString(KEY_DISMISSED_TAG, null)

        if (!forceCheck && elapsed in 0L until CHECK_INTERVAL_MS) {
            val cachedTag = prefs.getString(KEY_CACHED_TAG, null)
            val cachedUrl = prefs.getString(KEY_CACHED_URL, null)
            if (cachedTag != null && cachedUrl != null &&
                isNewerVersion(cachedTag, currentVersion) &&
                dismissed != cachedTag
            ) {
                return UpdateCheckResult.UpdateAvailable(AppUpdateInfo(cachedTag, cachedUrl))
            }
            return UpdateCheckResult.UpToDate
        }

        val (body, error) = fetchLatestReleaseJson()
        if (body == null) {
            return UpdateCheckResult.Failed(error ?: "Offline or unreachable")
        }

        val update = parseReleaseIfNewer(body, currentVersion)
        prefs.edit().apply {
            putLong(KEY_LAST_CHECK_MS, now)
            if (update != null) {
                putString(KEY_CACHED_TAG, update.versionTag)
                putString(KEY_CACHED_URL, update.downloadUrl)
            } else {
                remove(KEY_CACHED_TAG)
                remove(KEY_CACHED_URL)
            }
        }.apply()

        if (update == null) {
            return UpdateCheckResult.UpToDate
        }
        if (!forceCheck && dismissed == update.versionTag) {
            return UpdateCheckResult.UpToDate
        }
        return UpdateCheckResult.UpdateAvailable(update)
    }

    fun dismissUpdate(context: Context, versionTag: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DISMISSED_TAG, versionTag)
            .apply()
    }

    internal fun parseReleaseIfNewer(rawJson: String, currentVersion: String): AppUpdateInfo? {
        val dto = runCatching {
            json.decodeFromString(GitHubReleaseDto.serializer(), rawJson)
        }.getOrNull() ?: return null
        if (dto.draft || dto.prerelease || dto.tagName.isBlank()) return null
        if (!isNewerVersion(dto.tagName, currentVersion)) return null

        val apkUrl = dto.assets
            .firstOrNull { it.name.endsWith(".apk", ignoreCase = true) && isAllowedGitHubUrl(it.downloadUrl) }
            ?.downloadUrl
        val url = apkUrl ?: dto.htmlUrl.takeIf { isAllowedGitHubUrl(it) } ?: return null

        return AppUpdateInfo(
            versionTag = dto.tagName.trim(),
            downloadUrl = url,
            releaseNotes = dto.body.trim().take(280),
        )
    }

    /**
     * Compares semantic versions like "v1.2.0" vs "1.1.9". Returns true strictly when [latest] > [current].
     */
    internal fun isNewerVersion(latest: String, current: String): Boolean {
        val a = parseVersionParts(latest)
        val b = parseVersionParts(current)
        if (a.isEmpty() || b.isEmpty()) return false
        val len = maxOf(a.size, b.size)
        for (i in 0 until len) {
            val va = a.getOrElse(i) { 0 }
            val vb = b.getOrElse(i) { 0 }
            if (va != vb) return va > vb
        }
        return false
    }

    private fun isAllowedGitHubUrl(url: String): Boolean =
        url.startsWith("https://github.com/") ||
            url.startsWith("https://objects.githubusercontent.com/") ||
            url.startsWith("https://release-assets.githubusercontent.com/")

    private fun parseVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('+')
            .substringBefore('-')
        if (cleaned.isEmpty()) return emptyList()
        val segments = cleaned.split('.')
        val parsed = ArrayList<Int>(segments.size)
        for (seg in segments) {
            val n = seg.toIntOrNull()
            if (n == null || n < 0) return emptyList()
            parsed.add(n)
        }
        return parsed
    }

    private fun fetchLatestReleaseJson(): Pair<String?, String?> {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(RELEASES_LATEST_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Artperture-Android")
            }
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                return null to "GitHub returned HTTP $code"
            }
            conn.inputStream.bufferedReader().use { it.readText() } to null
        } catch (t: Throwable) {
            // Expected when offline or timed out
            null to (t.javaClass.simpleName)
        } finally {
            conn?.disconnect()
        }
    }
}
