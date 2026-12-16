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

/**
 * Offline-first passive update checker against GitHub Releases.
 * Silently returns null whenever the device is offline, throttled, or up to date.
 */
object UpdateChecker {

    private const val RELEASES_LATEST_API = "https://api.github.com/repos/Weyd-IE/Artperture/releases/latest"
    private const val PREFS_NAME = "artperture_update_prefs"
    private const val KEY_LAST_CHECK_MS = "last_check_ms"
    private const val KEY_DISMISSED_TAG = "dismissed_tag"
    private const val CHECK_INTERVAL_MS = 12L * 60L * 60L * 1000L // 12 hours
    private const val TIMEOUT_MS = 3500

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
    ): AppUpdateInfo? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val elapsed = now - prefs.getLong(KEY_LAST_CHECK_MS, 0L)
        if (!forceCheck && elapsed in 0L until CHECK_INTERVAL_MS) {
            return null
        }

        val body = fetchLatestReleaseJson() ?: return null
        prefs.edit().putLong(KEY_LAST_CHECK_MS, now).apply()

        val update = parseReleaseIfNewer(body, currentVersion) ?: return null
        val dismissed = prefs.getString(KEY_DISMISSED_TAG, null)
        if (!forceCheck && dismissed == update.versionTag) {
            return null
        }
        return update
    }

    fun dismissUpdate(context: Context, versionTag: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DISMISSED_TAG, versionTag)
            .apply()
    }

    internal fun parseReleaseIfNewer(rawJson: String, currentVersion: String): AppUpdateInfo? {
        val dto = runCatching { json.decodeFromString<GitHubReleaseDto>(rawJson) }.getOrNull() ?: return null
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

    private fun fetchLatestReleaseJson(): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(RELEASES_LATEST_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Artperture-Android")
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            conn.inputStream.bufferedReader().use { it.readText() }
        } catch (_: Throwable) {
            // Expected when offline or before first GitHub Release is published
            null
        } finally {
            conn?.disconnect()
        }
    }
}
