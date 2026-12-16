package com.artperture.app.io

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.OpenableColumns
import kotlin.math.roundToInt

data class DecodedPreview(
    val bitmap: Bitmap,
    val displayName: String,
    val originalWidth: Int,
    val originalHeight: Int,
)

object ImageDecoderHelper {
    const val PREVIEW_MAX_LONG_EDGE = 1600
    const val EXPORT_MAX_LONG_EDGE = 4096

    fun decodeForPreview(
        context: Context,
        uri: Uri,
        maxLongEdge: Int = PREVIEW_MAX_LONG_EDGE,
    ): DecodedPreview {
        var origW = 0
        var origH = 0
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
            origW = info.size.width
            origH = info.size.height
            val longEdge = maxOf(origW, origH)
            if (longEdge > maxLongEdge && longEdge > 0) {
                val scale = maxLongEdge.toFloat() / longEdge.toFloat()
                decoder.setTargetSize(
                    (origW * scale).roundToInt().coerceAtLeast(1),
                    (origH * scale).roundToInt().coerceAtLeast(1),
                )
            }
        }.ensureArgb8888()

        val name = queryDisplayName(context, uri)
        return DecodedPreview(
            bitmap = bitmap,
            displayName = name,
            originalWidth = origW,
            originalHeight = origH,
        )
    }

    fun decodeForExport(
        context: Context,
        uri: Uri,
        maxLongEdge: Int = EXPORT_MAX_LONG_EDGE,
    ): Bitmap {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
            val w = info.size.width
            val h = info.size.height
            val longEdge = maxOf(w, h)
            if (longEdge > maxLongEdge && longEdge > 0) {
                val scale = maxLongEdge.toFloat() / longEdge.toFloat()
                decoder.setTargetSize(
                    (w * scale).roundToInt().coerceAtLeast(1),
                    (h * scale).roundToInt().coerceAtLeast(1),
                )
            }
        }.ensureArgb8888()
    }

    fun queryDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val value = cursor.getString(idx)
                    if (!value.isNullOrBlank()) return value
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "photo"
    }

    private fun Bitmap.ensureArgb8888(): Bitmap {
        if (config == Bitmap.Config.ARGB_8888) return this
        val converted = copy(Bitmap.Config.ARGB_8888, false)
        recycle()
        return converted
    }
}
