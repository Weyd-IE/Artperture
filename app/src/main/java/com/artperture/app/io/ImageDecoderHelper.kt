package com.artperture.app.io

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import androidx.exifinterface.media.ExifInterface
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
        val (bitmap, origW, origH) = decodeWithFallback(context, uri, maxLongEdge)
        val name = try {
            queryDisplayName(context, uri)
        } catch (t: Throwable) {
            if (!bitmap.isRecycled) bitmap.recycle()
            throw t
        }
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
    ): Bitmap = decodeWithFallback(context, uri, maxLongEdge).first

    private fun decodeWithFallback(
        context: Context,
        uri: Uri,
        maxLongEdge: Int,
    ): Triple<Bitmap, Int, Int> {
        val primary = try {
            var origW = 0
            var origH = 0
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            val bmp = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
                // Tolerate slightly truncated JPEG/PNG EOF markers (e.g. social/Motion Photos)
                decoder.setOnPartialImageListener { true }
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
            Triple(bmp, origW, origH)
        } catch (e: SecurityException) {
            throw e
        } catch (e: OutOfMemoryError) {
            throw e
        } catch (_: Exception) {
            null
        }

        if (primary != null) return primary
        return decodeWithBitmapFactory(context, uri, maxLongEdge)
    }

    private fun decodeWithBitmapFactory(
        context: Context,
        uri: Uri,
        maxLongEdge: Int,
    ): Triple<Bitmap, Int, Int> {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }

        val rawW = bounds.outWidth.coerceAtLeast(1)
        val rawH = bounds.outHeight.coerceAtLeast(1)
        var sampleSize = 1
        while (maxOf(rawW / (sampleSize * 2), rawH / (sampleSize * 2)) >= maxLongEdge) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB)
        }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: error("Unable to decode image stream")

        val orientation = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        val oriented = applyExifOrientation(decoded, orientation)
        val swapped = orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
            orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
            orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
            orientation == ExifInterface.ORIENTATION_TRANSVERSE
        val origW = if (swapped) rawH else rawW
        val origH = if (swapped) rawW else rawH

        val curLong = maxOf(oriented.width, oriented.height)
        val finalBmp = if (curLong > maxLongEdge && curLong > 0) {
            val scale = maxLongEdge.toFloat() / curLong.toFloat()
            val tw = (oriented.width * scale).roundToInt().coerceAtLeast(1)
            val th = (oriented.height * scale).roundToInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(oriented, tw, th, true)
            if (scaled !== oriented && !oriented.isRecycled) oriented.recycle()
            scaled
        } else {
            oriented
        }.ensureArgb8888()

        return Triple(finalBmp, origW, origH)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap && !bitmap.isRecycled) bitmap.recycle()
        return rotated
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
            ?: error("Failed to convert decoded bitmap to ARGB_8888")
        recycle()
        return converted
    }
}
