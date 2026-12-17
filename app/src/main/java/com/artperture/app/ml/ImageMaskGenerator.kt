package com.artperture.app.ml

import android.content.Context
import android.graphics.Bitmap
import com.artperture.app.domain.AnchorWeightProvider
import com.artperture.app.domain.MaskProcessor
import com.artperture.app.domain.PaperCutLayerBuilder
import com.artperture.app.model.MaskData
import com.artperture.app.model.MaskMode
import com.google.mediapipe.framework.image.ByteBufferExtractor
import com.google.mediapipe.framework.image.ByteBufferImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.imagesegmenter.ImageSegmenter
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * On-device segmentation runner backed by MediaPipe Tasks Vision (`selfie_segmenter.tflite` +
 * `deeplab_v3.tflite`) with Border-Contrast Center Saliency fallback for general scenes.
 * Caches downscaled ARGB pixels and raw preset masks per preview Bitmap so feather/invert and
 * interactive brush/polygon edits run in milliseconds without re-running ML inference.
 */
class ImageMaskGenerator(private val context: Context) {

    private data class CachedMasks(
        val sourceBitmap: Bitmap,
        val width: Int,
        val height: Int,
        val argbPixels: IntArray,
        val subjectMask: FloatArray,
        val foregroundMask: FloatArray,
        val backgroundMask: FloatArray,
        val skyMask: FloatArray,
    )

    private data class CachedPaperCut(
        val sourceBitmap: Bitmap,
        val semanticDepth: FloatArray,
        val layerCount: Int,
        val edgeSimplification: Float,
        val cleanedLabels: IntArray,
    )

    private var selfieSegmenter: ImageSegmenter? = null
    private var deeplabSegmenter: ImageSegmenter? = null
    private var selfieInitAttempted = false
    private var deeplabInitAttempted = false
    @Volatile
    private var released = false
    private var cache: CachedMasks? = null
    private var paperCutCache: CachedPaperCut? = null

    fun getMaskDimensions(sourceBitmap: Bitmap): Pair<Int, Int> {
        val longEdge = maxOf(sourceBitmap.width, sourceBitmap.height).coerceAtLeast(1)
        val scale = (MASK_MAX_LONG_EDGE.toFloat() / longEdge.toFloat()).coerceAtMost(1f)
        val w = (sourceBitmap.width * scale).roundToInt().coerceAtLeast(16)
        val h = (sourceBitmap.height * scale).roundToInt().coerceAtLeast(16)
        return w to h
    }

    @Synchronized
    fun getRawPresetMask(sourceBitmap: Bitmap, mode: MaskMode): FloatArray {
        if (mode == MaskMode.FULL_IMAGE) {
            val (w, h) = getMaskDimensions(sourceBitmap)
            return FloatArray(w * h) { 1f }
        }
        if (mode == MaskMode.CUSTOM) {
            val (w, h) = getMaskDimensions(sourceBitmap)
            return FloatArray(w * h)
        }
        val cached = ensureCached(sourceBitmap)
        val total = cached.width * cached.height
        return when (mode) {
            MaskMode.FULL_IMAGE -> FloatArray(total) { 1f }
            MaskMode.SKY_ONLY -> cached.skyMask.copyOf()
            MaskMode.BACKGROUND_ONLY -> cached.backgroundMask.copyOf()
            MaskMode.FOREGROUND_ONLY -> cached.foregroundMask.copyOf()
            MaskMode.SUBJECT_ONLY -> cached.subjectMask.copyOf()
            MaskMode.CUSTOM -> FloatArray(total)
        }
    }

    fun generateMaskFromFloatBuffer(
        rawBuffer: FloatArray,
        width: Int,
        height: Int,
        featherRadius: Float,
        invert: Boolean,
    ): MaskData {
        val bytes = MaskProcessor.applyFeatherAndInvert(
            rawMask = rawBuffer,
            width = width,
            height = height,
            featherRadius = featherRadius,
            invert = invert,
        )
        return MaskData(width = width, height = height, alpha = bytes)
    }

    @Synchronized
    fun anchorWeightProvider(sourceBitmap: Bitmap, mask: MaskData?): AnchorWeightProvider {
        val cached = ensureCached(sourceBitmap)
        return MaskProcessor.buildContrastAnchorWeightProvider(
            mask = mask,
            argbPixels = cached.argbPixels,
            width = cached.width,
            height = cached.height,
        )
    }

    @Synchronized
    fun generatePaperCutAutoMasks(
        sourceBitmap: Bitmap,
        layerCount: Int,
        edgeSimplification: Float,
    ): Triple<Int, Int, Map<String, FloatArray>> {
        val cached = ensureCached(sourceBitmap)
        val n = layerCount.coerceIn(3, 7)
        val simp = edgeSimplification.coerceIn(0f, 1f)
        val cleaned = ensureCleanedPaperCutLabels(sourceBitmap, cached, n, simp)
        val masks = PaperCutLayerBuilder.extractAutoLayerMasks(cleaned, cached.width, cached.height, n)
        return Triple(cached.width, cached.height, masks)
    }

    private fun ensureCleanedPaperCutLabels(
        sourceBitmap: Bitmap,
        cached: CachedMasks,
        layerCount: Int,
        edgeSimplification: Float,
    ): IntArray {
        val existingPc = paperCutCache
        val depthField = if (existingPc != null && existingPc.sourceBitmap === sourceBitmap) {
            existingPc.semanticDepth
        } else {
            PaperCutLayerBuilder.buildSemanticDepthField(
                argbPixels = cached.argbPixels,
                width = cached.width,
                height = cached.height,
                backgroundMask = cached.backgroundMask,
                skyMask = cached.skyMask,
            )
        }

        return if (
            existingPc != null &&
            existingPc.sourceBitmap === sourceBitmap &&
            existingPc.layerCount == layerCount &&
            abs(existingPc.edgeSimplification - edgeSimplification) < 0.01f
        ) {
            existingPc.cleanedLabels
        } else {
            PaperCutLayerBuilder.quantizeAndCleanLayers(
                depthField = depthField,
                width = cached.width,
                height = cached.height,
                layerCount = layerCount,
                edgeSimplification = edgeSimplification,
            ).also { labels ->
                paperCutCache = CachedPaperCut(sourceBitmap, depthField, layerCount, edgeSimplification, labels)
            }
        }
    }

    fun markReleased() {
        released = true
    }

    @Synchronized
    fun release() {
        released = true
        cache = null
        paperCutCache = null
        runCatching { selfieSegmenter?.close() }
        runCatching { deeplabSegmenter?.close() }
        selfieSegmenter = null
        deeplabSegmenter = null
        selfieInitAttempted = true
        deeplabInitAttempted = true
    }

    private fun ensureCached(sourceBitmap: Bitmap): CachedMasks {
        val existing = cache
        if (existing != null && existing.sourceBitmap === sourceBitmap) {
            return existing
        }
        paperCutCache = null

        val longEdge = maxOf(sourceBitmap.width, sourceBitmap.height).coerceAtLeast(1)
        val scale = (MASK_MAX_LONG_EDGE.toFloat() / longEdge.toFloat()).coerceAtMost(1f)
        val w = (sourceBitmap.width * scale).roundToInt().coerceAtLeast(16)
        val h = (sourceBitmap.height * scale).roundToInt().coerceAtLeast(16)

        val scaled = if (w == sourceBitmap.width && h == sourceBitmap.height) {
            sourceBitmap
        } else {
            Bitmap.createScaledBitmap(sourceBitmap, w, h, true)
        }

        val argb = IntArray(w * h)
        scaled.getPixels(argb, 0, w, 0, 0, w, h)

        val selfieSubj = runSubjectInference(getOrCreateSelfieSegmenter(), argb, w, h)
        val deeplabSubj = runSubjectInference(getOrCreateDeeplabSegmenter(), argb, w, h)

        val total = w * h
        val mlSubject = FloatArray(total) { i ->
            maxOf(selfieSubj?.getOrNull(i) ?: 0f, deeplabSubj?.getOrNull(i) ?: 0f)
        }
        val mlActiveCount = mlSubject.count { it > 0.45f }

        val roughBg = FloatArray(total) { i -> (1f - mlSubject[i]).coerceIn(0f, 1f) }
        val skyMask = MaskProcessor.buildSkyMask(argb, w, h, roughBg)
        val saliency = MaskProcessor.buildBorderContrastSaliencyMask(argb, w, h, skyMask)

        val subjectMask = if (mlActiveCount >= (total * 0.03f).roundToInt()) {
            mlSubject
        } else {
            saliency
        }
        val foregroundMask = MaskProcessor.buildForegroundMask(argb, w, h, subjectMask, skyMask)
        val backgroundMask = MaskProcessor.buildBackgroundMask(subjectMask, foregroundMask, skyMask)

        if (scaled !== sourceBitmap && !scaled.isRecycled) {
            scaled.recycle()
        }

        return CachedMasks(
            sourceBitmap = sourceBitmap,
            width = w,
            height = h,
            argbPixels = argb,
            subjectMask = subjectMask,
            foregroundMask = foregroundMask,
            backgroundMask = backgroundMask,
            skyMask = skyMask,
        ).also { cache = it }
    }

    private fun runSubjectInference(
        segmenter: ImageSegmenter?,
        argbPixels: IntArray,
        w: Int,
        h: Int,
    ): FloatArray? {
        if (segmenter == null || released || w <= 0 || h <= 0 || argbPixels.size < w * h) return null
        return runCatching {
            val rgbaBuffer = ByteBuffer.allocateDirect(w * h * 4)
            for (i in 0 until w * h) {
                val px = argbPixels[i]
                rgbaBuffer.put(((px ushr 16) and 0xFF).toByte())
                rgbaBuffer.put(((px ushr 8) and 0xFF).toByte())
                rgbaBuffer.put((px and 0xFF).toByte())
                rgbaBuffer.put(((px ushr 24) and 0xFF).toByte())
            }
            rgbaBuffer.rewind()
            val mpImage = ByteBufferImageBuilder(rgbaBuffer, w, h, MPImage.IMAGE_FORMAT_RGBA).build()
            try {
                val result = segmenter.segment(mpImage)
                val confMasks = result.confidenceMasks().orElse(emptyList())
                when {
                    confMasks.size >= 2 -> extractMaskFloats(confMasks[0], w, h, invert = true)
                    confMasks.size == 1 -> extractMaskFloats(confMasks[0], w, h, invert = false)
                    else -> {
                        val catOpt = result.categoryMask()
                        if (catOpt.isPresent) extractCategorySubject(catOpt.get(), w, h) else null
                    }
                }
            } finally {
                runCatching { mpImage.close() }
            }
        }.getOrNull()
    }

    private fun extractCategorySubject(mpMask: MPImage, expectedW: Int, expectedH: Int): FloatArray? {
        if (mpMask.width <= 0 || mpMask.height <= 0) return null
        val buffer = ByteBufferExtractor.extract(mpMask)
        val rawSize = mpMask.width * mpMask.height
        if (buffer.remaining() < rawSize) return null
        val raw = ByteArray(rawSize)
        buffer.get(raw)

        val out = FloatArray(expectedW * expectedH)
        for (y in 0 until expectedH) {
            val sy = (y * mpMask.height / expectedH).coerceIn(0, mpMask.height - 1)
            for (x in 0 until expectedW) {
                val sx = (x * mpMask.width / expectedW).coerceIn(0, mpMask.width - 1)
                val cat = raw[sy * mpMask.width + sx].toInt() and 0xFF
                out[y * expectedW + x] = if (cat > 0) 1f else 0f
            }
        }
        return out
    }

    private fun extractMaskFloats(mpMask: MPImage, expectedW: Int, expectedH: Int, invert: Boolean): FloatArray? {
        if (mpMask.width <= 0 || mpMask.height <= 0) return null
        val buffer = ByteBufferExtractor.extract(mpMask).asFloatBuffer()
        val rawSize = mpMask.width * mpMask.height
        if (buffer.remaining() < rawSize) return null
        val raw = FloatArray(rawSize)
        buffer.get(raw)

        if (mpMask.width == expectedW && mpMask.height == expectedH) {
            for (i in raw.indices) {
                val v = raw[i].coerceIn(0f, 1f)
                raw[i] = if (invert) 1f - v else v
            }
            return raw
        }

        val out = FloatArray(expectedW * expectedH)
        for (y in 0 until expectedH) {
            val sy = (y * mpMask.height / expectedH).coerceIn(0, mpMask.height - 1)
            for (x in 0 until expectedW) {
                val sx = (x * mpMask.width / expectedW).coerceIn(0, mpMask.width - 1)
                val v = raw[sy * mpMask.width + sx].coerceIn(0f, 1f)
                out[y * expectedW + x] = if (invert) 1f - v else v
            }
        }
        return out
    }

    private fun getOrCreateSelfieSegmenter(): ImageSegmenter? {
        if (released) return null
        if (selfieInitAttempted) return selfieSegmenter
        selfieInitAttempted = true
        selfieSegmenter = createSegmenter(SELFIE_MODEL_PATH, confidence = true, category = false)
        return selfieSegmenter
    }

    private fun getOrCreateDeeplabSegmenter(): ImageSegmenter? {
        if (released) return null
        if (deeplabInitAttempted) return deeplabSegmenter
        deeplabInitAttempted = true
        deeplabSegmenter = createSegmenter(DEEPLAB_MODEL_PATH, confidence = true, category = true)
            ?: createSegmenter(DEEPLAB_MODEL_PATH, confidence = false, category = true)
        return deeplabSegmenter
    }

    private fun createSegmenter(assetPath: String, confidence: Boolean, category: Boolean): ImageSegmenter? {
        return runCatching {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath(assetPath)
                .setDelegate(Delegate.CPU)
                .build()
            val options = ImageSegmenter.ImageSegmenterOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.IMAGE)
                .setOutputConfidenceMasks(confidence)
                .setOutputCategoryMask(category)
                .build()
            ImageSegmenter.createFromOptions(context, options)
        }.getOrNull()
    }

    companion object {
        private const val SELFIE_MODEL_PATH = "models/selfie_segmenter.tflite"
        private const val DEEPLAB_MODEL_PATH = "models/deeplab_v3.tflite"
        private const val MASK_MAX_LONG_EDGE = 256
    }
}
