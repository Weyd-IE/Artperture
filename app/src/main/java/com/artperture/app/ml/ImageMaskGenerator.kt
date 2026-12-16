package com.artperture.app.ml

import android.content.Context
import android.graphics.Bitmap
import com.artperture.app.domain.AnchorWeightProvider
import com.artperture.app.domain.MaskProcessor
import com.artperture.app.domain.PaperCutLayerBuilder
import com.artperture.app.model.MaskConfig
import com.artperture.app.model.MaskData
import com.artperture.app.model.MaskMode
import com.artperture.app.model.PaperCut3DConfig
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.ByteBufferExtractor
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.imagesegmenter.ImageSegmenter
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * On-device segmentation runner backed by MediaPipe Tasks Vision (`selfie_segmenter.tflite`).
 * Caches downscaled ARGB pixels and raw masks per preview Bitmap so feather/invert tweaks
 * run in milliseconds without re-running ML inference.
 */
class ImageMaskGenerator(private val context: Context) {

    private data class CachedMasks(
        val sourceBitmap: Bitmap,
        val width: Int,
        val height: Int,
        val argbPixels: IntArray,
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

    private var segmenter: ImageSegmenter? = null
    private var initAttempted = false
    private var cache: CachedMasks? = null
    private var paperCutCache: CachedPaperCut? = null

    @Synchronized
    fun generateMask(sourceBitmap: Bitmap, config: MaskConfig): MaskData? {
        if (config.mode == MaskMode.FULL_IMAGE) return null
        val cached = ensureCached(sourceBitmap)
        val raw = when (config.mode) {
            MaskMode.SKY_ONLY -> cached.skyMask
            MaskMode.BACKGROUND_ONLY -> cached.backgroundMask
            MaskMode.FULL_IMAGE -> return null
        }
        val bytes = MaskProcessor.applyFeatherAndInvert(
            rawMask = raw,
            width = cached.width,
            height = cached.height,
            featherRadius = config.featherRadius,
            invert = config.invert,
        )
        return MaskData(width = cached.width, height = cached.height, alpha = bytes)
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
    fun generatePaperCutLayerMap(sourceBitmap: Bitmap, config: PaperCut3DConfig): MaskData {
        val cached = ensureCached(sourceBitmap)
        val n = config.layerCount.coerceIn(3, 7)
        val simp = config.edgeSimplification.coerceIn(0f, 1f)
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

        val cleaned = if (
            existingPc != null &&
            existingPc.sourceBitmap === sourceBitmap &&
            existingPc.layerCount == n &&
            kotlin.math.abs(existingPc.edgeSimplification - simp) < 0.01f
        ) {
            existingPc.cleanedLabels
        } else {
            PaperCutLayerBuilder.quantizeAndCleanLayers(
                depthField = depthField,
                width = cached.width,
                height = cached.height,
                layerCount = n,
                edgeSimplification = simp,
            ).also { labels ->
                paperCutCache = CachedPaperCut(sourceBitmap, depthField, n, simp, labels)
            }
        }

        return PaperCutLayerBuilder.composeLayerHeightMap(
            cleanedLayers = cleaned,
            width = cached.width,
            height = cached.height,
            layers = config.layers,
            layerCount = n,
        )
    }

    @Synchronized
    fun release() {
        cache = null
        paperCutCache = null
        runCatching { segmenter?.close() }
        segmenter = null
        initAttempted = false
    }

    private fun ensureCached(sourceBitmap: Bitmap): CachedMasks {
        val existing = cache
        if (existing != null && existing.sourceBitmap === sourceBitmap) {
            return existing
        }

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

        val bgMask = runBackgroundInference(scaled, w, h) ?: fallbackCenterBackgroundMask(w, h)
        val skyMask = MaskProcessor.buildSkyMask(argb, w, h, bgMask)

        if (scaled !== sourceBitmap && !scaled.isRecycled) {
            scaled.recycle()
        }

        return CachedMasks(
            sourceBitmap = sourceBitmap,
            width = w,
            height = h,
            argbPixels = argb,
            backgroundMask = bgMask,
            skyMask = skyMask,
        ).also { cache = it }
    }

    private fun runBackgroundInference(bitmap: Bitmap, w: Int, h: Int): FloatArray? {
        val seg = getOrCreateSegmenter() ?: return null
        return runCatching {
            val mpImage = BitmapImageBuilder(bitmap).build()
            val result = seg.segment(mpImage)
            val masks = result.confidenceMasks().orElse(emptyList())
            when {
                masks.size >= 2 -> extractMaskFloats(masks[0], w, h, invert = false)
                masks.size == 1 -> extractMaskFloats(masks[0], w, h, invert = true)
                else -> null
            }
        }.getOrNull()
    }

    private fun extractMaskFloats(mpMask: MPImage, expectedW: Int, expectedH: Int, invert: Boolean): FloatArray? {
        if (mpMask.width <= 0 || mpMask.height <= 0) return null
        val buffer = ByteBufferExtractor.extract(mpMask).asFloatBuffer()
        val rawSize = mpMask.width * mpMask.height
        if (buffer.remaining() < rawSize) return null
        val raw = FloatArray(rawSize)
        buffer.get(raw)

        if (mpMask.width == expectedW && mpMask.height == expectedH) {
            if (invert) {
                for (i in raw.indices) raw[i] = (1f - raw[i]).coerceIn(0f, 1f)
            }
            return raw
        }

        // Nearest/bilinear-free resample if model output dimensions differ from input bitmap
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

    private fun getOrCreateSegmenter(): ImageSegmenter? {
        if (initAttempted) return segmenter
        initAttempted = true
        segmenter = runCatching {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath(MODEL_ASSET_PATH)
                .build()
            val options = ImageSegmenter.ImageSegmenterOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.IMAGE)
                .setOutputConfidenceMasks(true)
                .setOutputCategoryMask(false)
                .build()
            ImageSegmenter.createFromOptions(context, options)
        }.getOrNull()
        return segmenter
    }

    private fun fallbackCenterBackgroundMask(w: Int, h: Int): FloatArray {
        val mask = FloatArray(w * h)
        for (y in 0 until h) {
            val ny = (y.toFloat() / h - 0.55f) / 0.35f
            for (x in 0 until w) {
                val nx = (x.toFloat() / w - 0.5f) / 0.28f
                val d = hypot(nx, ny)
                mask[y * w + x] = ((d - 0.7f) / 0.6f).coerceIn(0f, 1f)
            }
        }
        return mask
    }

    companion object {
        private const val MODEL_ASSET_PATH = "models/selfie_segmenter.tflite"
        private const val MASK_MAX_LONG_EDGE = 256
    }
}
