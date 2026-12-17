package com.artperture.app.io

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.artperture.app.gl.TiledEglExporter
import com.artperture.app.model.AppliedFilterStage
import com.artperture.app.model.EffectConfig
import com.artperture.app.model.ExportProgress
import com.artperture.app.model.JpegQuality
import com.artperture.app.model.MaskData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class ExportRepository(
    private val context: Context,
    private val safStorageManager: SafStorageManager,
) {
    private val exporter = TiledEglExporter(context)
    private val exportMutex = Mutex()

    fun cleanupStaleCacheFiles() {
        context.cacheDir.listFiles { file ->
            file.isFile && file.name.startsWith(TEMP_PREFIX) && file.name.endsWith(".jpg")
        }?.forEach { it.delete() }
    }

    suspend fun exportToSaf(
        sourceUri: Uri,
        sourceDisplayName: String,
        effects: List<EffectConfig>,
        maskData: MaskData? = null,
        layerMapData: MaskData? = null,
        secondaryBackdropUri: Uri? = null,
        appliedStages: List<AppliedFilterStage> = emptyList(),
        quality: JpegQuality,
        onProgress: (ExportProgress) -> Unit,
    ): String = exportMutex.withLock {
        withContext(Dispatchers.IO) {
            if (!safStorageManager.hasWritableDestination()) {
                throw SafDestinationUnavailableException("Select a writable destination folder before exporting.")
            }

            onProgress(ExportProgress.Preparing)
            val fullResSource = ImageDecoderHelper.decodeForExport(context, sourceUri)
            val secondaryBackdrop: Bitmap? = secondaryBackdropUri?.let { uri ->
                runCatching {
                    ImageDecoderHelper.decodeForPreview(
                        context = context,
                        uri = uri,
                        maxLongEdge = maxOf(fullResSource.width, fullResSource.height).coerceAtMost(2048),
                    ).bitmap
                }.getOrNull()
            }
            var renderedBitmap: Bitmap? = null
            val tempFile = File(context.cacheDir, "${TEMP_PREFIX}${System.nanoTime()}.jpg")

            try {
                renderedBitmap = withContext(Dispatchers.Default) {
                    exporter.renderFullResolution(
                        sourceBitmap = fullResSource,
                        effects = effects,
                        maskData = maskData,
                        layerMapData = layerMapData,
                        secondaryBitmap = secondaryBackdrop,
                        appliedStages = appliedStages,
                    ) { tile, total ->
                        onProgress(ExportProgress.Rendering(tile, total))
                    }
                }

                FileOutputStream(tempFile).use { fos ->
                    check(renderedBitmap!!.compress(Bitmap.CompressFormat.JPEG, quality.value, fos)) {
                        "Bitmap JPEG compression failed"
                    }
                }
                renderedBitmap!!.recycle()
                renderedBitmap = null

                onProgress(ExportProgress.WritingExif)
                runCatching { ExifHelper.copyMetadata(context, sourceUri, tempFile) }

                onProgress(ExportProgress.SavingToSaf)
                val requestedName = SafStorageManager.buildOutputFileName(sourceDisplayName)
                val (docFile, outStream) = safStorageManager.openJpegOutputStream(requestedName)
                try {
                    outStream.use { dest ->
                        FileInputStream(tempFile).use { src ->
                            src.copyTo(dest, bufferSize = 64 * 1024)
                        }
                    }
                } catch (t: Throwable) {
                    runCatching { docFile.delete() }
                    throw t
                }
                docFile.name ?: requestedName
            } finally {
                if (!fullResSource.isRecycled) fullResSource.recycle()
                if (secondaryBackdrop != null && !secondaryBackdrop.isRecycled) secondaryBackdrop.recycle()
                if (renderedBitmap != null && !renderedBitmap!!.isRecycled) renderedBitmap!!.recycle()
                if (tempFile.exists()) tempFile.delete()
            }
        }
    }

    companion object {
        private const val TEMP_PREFIX = "artperture_export_"
    }
}
