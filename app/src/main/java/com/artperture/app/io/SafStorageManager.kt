package com.artperture.app.io

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class SafStorageManager(private val context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun persistTreeUri(uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val previous = prefs.getString(KEY_TREE_URI, null)
        context.contentResolver.takePersistableUriPermission(uri, flags)
        prefs.edit().putString(KEY_TREE_URI, uri.toString()).apply()
        if (previous != null && previous != uri.toString()) {
            runCatching {
                context.contentResolver.releasePersistableUriPermission(Uri.parse(previous), flags)
            }
        }
    }

    fun getPersistedTreeUri(): Uri? {
        val saved = prefs.getString(KEY_TREE_URI, null) ?: return null
        val persisted = context.contentResolver.persistedUriPermissions
            .filter { it.isWritePermission && it.isReadPermission }
            .map { it.uri.toString() }
            .toSet()
        return if (isTreeUriValid(saved, persisted)) Uri.parse(saved) else null
    }

    fun getFolderDisplayName(): String? {
        val uri = getPersistedTreeUri() ?: return null
        val doc = DocumentFile.fromTreeUri(context, uri)
        if (doc == null || !doc.exists() || !doc.canWrite()) return null
        return doc.name ?: uri.lastPathSegment?.substringAfterLast(':') ?: "Selected Folder"
    }

    fun hasWritableDestination(): Boolean {
        val uri = getPersistedTreeUri() ?: return false
        val doc = DocumentFile.fromTreeUri(context, uri) ?: return false
        return doc.exists() && doc.isDirectory && doc.canWrite()
    }

    fun openJpegOutputStream(fileName: String): Pair<DocumentFile, OutputStream> {
        val treeUri = getPersistedTreeUri()
            ?: throw SafDestinationUnavailableException("Export folder is not set or permission was revoked.")
        val dir = DocumentFile.fromTreeUri(context, treeUri)
            ?.takeIf { it.exists() && it.isDirectory && it.canWrite() }
            ?: throw SafDestinationUnavailableException("Selected export folder is unavailable or read-only.")

        val created = dir.createFile("image/jpeg", fileName)
            ?: throw IllegalStateException("Could not create $fileName in selected folder.")
        val stream = try {
            context.contentResolver.openOutputStream(created.uri, "w")
                ?: throw IllegalStateException("Could not open output stream for $fileName.")
        } catch (t: Throwable) {
            runCatching { created.delete() }
            throw t
        }
        return created to stream
    }

    companion object {
        private const val PREFS_NAME = "artperture_storage"
        private const val KEY_TREE_URI = "saf_tree_uri"
        private val TIMESTAMP_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")
        private val ILLEGAL_FAT_CHARS = Regex("[\\\\/:*?\"<>|\\x00-\\x1F]")

        fun isTreeUriValid(savedUri: String?, persistedWritableUris: Set<String>): Boolean {
            if (savedUri.isNullOrBlank()) return false
            return savedUri in persistedWritableUris
        }

        fun sanitizeBaseName(originalDisplayName: String): String {
            val withoutExt = originalDisplayName.substringBeforeLast('.', originalDisplayName)
            val cleaned = withoutExt
                .replace(ILLEGAL_FAT_CHARS, "_")
                .trim()
                .trim('.', ' ')
                .take(48)
            return if (cleaned.isEmpty() || cleaned.all { it == '_' }) "photo" else cleaned
        }

        fun buildOutputFileName(
            originalDisplayName: String,
            epochMillis: Long = System.currentTimeMillis(),
        ): String {
            val base = sanitizeBaseName(originalDisplayName)
            val stamp = TIMESTAMP_FORMATTER.withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(epochMillis))
            return "${base}_artperture_${stamp}.jpg"
        }
    }
}

class SafDestinationUnavailableException(message: String) : IllegalStateException(message)
