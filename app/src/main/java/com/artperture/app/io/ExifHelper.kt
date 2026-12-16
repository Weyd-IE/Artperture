package com.artperture.app.io

import android.content.Context
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File

object ExifHelper {
    private val PRESERVED_TAGS = listOf(
        ExifInterface.TAG_DATETIME,
        ExifInterface.TAG_DATETIME_ORIGINAL,
        ExifInterface.TAG_DATETIME_DIGITIZED,
        ExifInterface.TAG_OFFSET_TIME,
        ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
        ExifInterface.TAG_OFFSET_TIME_DIGITIZED,
        ExifInterface.TAG_MAKE,
        ExifInterface.TAG_MODEL,
        ExifInterface.TAG_F_NUMBER,
        ExifInterface.TAG_EXPOSURE_TIME,
        ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
        ExifInterface.TAG_FOCAL_LENGTH,
        ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM,
        ExifInterface.TAG_WHITE_BALANCE,
    )

    private val STRIPPED_GPS_TAGS = listOf(
        ExifInterface.TAG_GPS_LATITUDE,
        ExifInterface.TAG_GPS_LATITUDE_REF,
        ExifInterface.TAG_GPS_LONGITUDE,
        ExifInterface.TAG_GPS_LONGITUDE_REF,
        ExifInterface.TAG_GPS_ALTITUDE,
        ExifInterface.TAG_GPS_ALTITUDE_REF,
        ExifInterface.TAG_GPS_TIMESTAMP,
        ExifInterface.TAG_GPS_DATESTAMP,
    )

    /**
     * Copies capture date & camera/exposure metadata from [sourceUri] to [destJpegFile],
     * sets orientation to normal (pixels already baked upright on decode), and strips GPS.
     */
    fun copyMetadata(context: Context, sourceUri: Uri, destJpegFile: File) {
        val srcExif = runCatching {
            context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                ExifInterface(stream)
            }
        }.getOrNull()

        val destExif = ExifInterface(destJpegFile)
        if (srcExif != null) {
            for (tag in PRESERVED_TAGS) {
                val value = srcExif.getAttribute(tag)
                if (!value.isNullOrEmpty()) {
                    destExif.setAttribute(tag, value)
                }
            }
        }
        for (gpsTag in STRIPPED_GPS_TAGS) {
            destExif.setAttribute(gpsTag, null)
        }
        destExif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
        destExif.setAttribute(ExifInterface.TAG_SOFTWARE, "Artperture")
        destExif.saveAttributes()
    }
}
