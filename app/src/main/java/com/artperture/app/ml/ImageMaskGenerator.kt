package com.artperture.app.ml

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import com.artperture.app.BuildConfig
import com.artperture.app.domain.AnchorWeightProvider
import com.artperture.app.domain.MaskProcessor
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
import kotlin.math.floor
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

    private var selfieSegmenter: ImageSegmenter? = null
    private var deeplabSegmenter: ImageSegmenter? = null
    private var selfieInitAttempted = false
    private var deeplabInitAttempted = false
    @Volatile
    private var released = false
    private var cache: CachedMasks? = null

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

    fun markReleased() {
        released = true
    }

    @Synchronized
    fun release() {
        released = true
        cache = null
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

        val tStart = SystemClock.elapsedRealtime()
        val (w, h) = getMaskDimensions(sourceBitmap)

        val scaled = if (w == sourceBitmap.width && h == sourceBitmap.height) {
            sourceBitmap
        } else {
            Bitmap.createScaledBitmap(sourceBitmap, w, h, true)
        }

        val total = w * h
        val argb = IntArray(total)
        scaled.getPixels(argb, 0, w, 0, 0, w, h)
        val luma = MaskProcessor.computeLuma(argb)
        val tPrep = SystemClock.elapsedRealtime()

        // Keep TFLite inference at <=256px while refining masks on the 384px luminance guide.
        val mlImage = buildMlInputImage(scaled, w, h)
        var tSelfieMs = 0L
        var tDeeplabMs = 0L
        var deeplabSkipped = false
        val selfieSubj: FloatArray?
        val deeplabSubj: FloatArray?
        try {
            val ts0 = SystemClock.elapsedRealtime()
            selfieSubj = runSubjectInference(getOrCreateSelfieSegmenter(), mlImage, w, h)
            tSelfieMs = SystemClock.elapsedRealtime() - ts0

            val skipDeeplab = isConfidentPortrait(selfieSubj, total)
            deeplabSkipped = skipDeeplab
            deeplabSubj = if (skipDeeplab) {
                null
            } else {
                val td0 = SystemClock.elapsedRealtime()
                val rawDeeplab = runSubjectInference(getOrCreateDeeplabSegmenter(), mlImage, w, h)
                tDeeplabMs = SystemClock.elapsedRealtime() - td0
                rawDeeplab?.let { MaskProcessor.removeSmallIslands(it, w, h) }
            }
        } finally {
            if (mlImage != null) runCatching { mlImage.close() }
        }

        val mlSubject = when {
            selfieSubj != null && deeplabSubj != null ->
                FloatArray(total) { i -> maxOf(selfieSubj[i], deeplabSubj[i]) }
            selfieSubj != null -> selfieSubj
            deeplabSubj != null -> deeplabSubj
            else -> FloatArray(total)
        }
        val mlActiveCount = mlSubject.count { it > 0.45f }

        val tSky0 = SystemClock.elapsedRealtime()
        val roughBg = FloatArray(total) { i -> (1f - mlSubject[i]).coerceIn(0f, 1f) }
        val rawSkyMask = MaskProcessor.buildSkyMask(argb, w, h, roughBg, luma)
        val tSkyMs = SystemClock.elapsedRealtime() - tSky0

        val rawSubjectMask = if (mlActiveCount >= (total * 0.03f).roundToInt()) {
            mlSubject
        } else {
            MaskProcessor.buildBorderContrastSaliencyMask(argb, w, h, rawSkyMask, luma)
        }

        val tGuide0 = SystemClock.elapsedRealtime()
        val subjectMask = MaskProcessor.guidedFilterMask(rawSubjectMask, luma, w, h, radius = 4, eps = 0.008f)
        val skyMask = MaskProcessor.guidedFilterMask(rawSkyMask, luma, w, h, radius = 4, eps = 0.01f)
        for (i in 0 until total) {
            // Prevent guided sky smoothing from bleeding back onto confident subject edges
            if (subjectMask[i] > 0.5f) {
                skyMask[i] *= (1f - subjectMask[i]).coerceIn(0f, 1f)
            }
        }
        val tGuideMs = SystemClock.elapsedRealtime() - tGuide0

        val foregroundMask = MaskProcessor.buildForegroundMask(argb, w, h, subjectMask, skyMask, luma)
        val backgroundMask = MaskProcessor.buildBackgroundMask(subjectMask, foregroundMask, skyMask)

        if (scaled !== sourceBitmap && !scaled.isRecycled) {
            scaled.recycle()
        }

        if (BuildConfig.DEBUG) {
            val tTotal = SystemClock.elapsedRealtime() - tStart
            Log.d(
                PERF_TAG,
                "mask=${w}x${h} total=${tTotal}ms prep=${tPrep - tStart}ms " +
                    "selfie=${tSelfieMs}ms deeplab=${if (deeplabSkipped) "skipped" else "${tDeeplabMs}ms"} " +
                    "sky=${tSkyMs}ms guide=${tGuideMs}ms",
            )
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

    private fun isConfidentPortrait(selfieMask: FloatArray?, total: Int): Boolean {
        if (selfieMask == null || total <= 0) return false
        var activeCount = 0
        var activeSum = 0f
        for (i in 0 until total) {
            val v = selfieMask[i]
            if (v > 0.55f) {
                activeCount++
                activeSum += v
            }
        }
        val coverage = activeCount.toFloat() / total.toFloat()
        if (coverage < SELFIE_SKIP_DEEPLAB_COVERAGE) return false
        val meanConf = activeSum / activeCount
        return meanConf >= SELFIE_SKIP_DEEPLAB_CONFIDENCE
    }

    private fun buildMlInputImage(guideBitmap: Bitmap, guideW: Int, guideH: Int): MPImage? {
        if (released || guideW <= 0 || guideH <= 0) return null
        return runCatching {
            val longEdge = maxOf(guideW, guideH)
            val scale = (ML_INPUT_MAX_LONG_EDGE.toFloat() / longEdge.toFloat()).coerceAtMost(1f)
            val mlW = (guideW * scale).roundToInt().coerceAtLeast(16)
            val mlH = (guideH * scale).roundToInt().coerceAtLeast(16)
            val mlBmp = if (mlW == guideW && mlH == guideH) {
                guideBitmap
            } else {
                Bitmap.createScaledBitmap(guideBitmap, mlW, mlH, true)
            }
            try {
                val pxCount = mlW * mlH
                val pixels = IntArray(pxCount)
                mlBmp.getPixels(pixels, 0, mlW, 0, 0, mlW, mlH)
                val rgbaBuffer = ByteBuffer.allocateDirect(pxCount * 4)
                for (i in 0 until pxCount) {
                    val px = pixels[i]
                    rgbaBuffer.put(((px ushr 16) and 0xFF).toByte())
                    rgbaBuffer.put(((px ushr 8) and 0xFF).toByte())
                    rgbaBuffer.put((px and 0xFF).toByte())
                    rgbaBuffer.put(((px ushr 24) and 0xFF).toByte())
                }
                rgbaBuffer.rewind()
                ByteBufferImageBuilder(rgbaBuffer, mlW, mlH, MPImage.IMAGE_FORMAT_RGBA).build()
            } finally {
                if (mlBmp !== guideBitmap && !mlBmp.isRecycled) {
                    mlBmp.recycle()
                }
            }
        }.getOrNull()
    }

    private fun runSubjectInference(
        segmenter: ImageSegmenter?,
        mpImage: MPImage?,
        outW: Int,
        outH: Int,
    ): FloatArray? {
        if (segmenter == null || mpImage == null || released || outW <= 0 || outH <= 0) return null
        return runCatching {
            val result = segmenter.segment(mpImage)
            val confMasks = result.confidenceMasks().orElse(emptyList())
            when {
                confMasks.size >= 2 -> extractMaskFloats(confMasks[0], outW, outH, invert = true)
                confMasks.size == 1 -> extractMaskFloats(confMasks[0], outW, outH, invert = false)
                else -> {
                    val catOpt = result.categoryMask()
                    if (catOpt.isPresent) extractCategorySubject(catOpt.get(), outW, outH) else null
                }
            }
        }.getOrNull()
    }

    private fun extractCategorySubject(mpMask: MPImage, expectedW: Int, expectedH: Int): FloatArray? {
        val srcW = mpMask.width
        val srcH = mpMask.height
        if (srcW <= 0 || srcH <= 0) return null
        val buffer = ByteBufferExtractor.extract(mpMask)
        val rawSize = srcW * srcH
        if (buffer.remaining() < rawSize) return null
        val raw = ByteArray(rawSize)
        buffer.get(raw)

        val floats = FloatArray(rawSize) { i -> if ((raw[i].toInt() and 0xFF) > 0) 1f else 0f }
        if (srcW == expectedW && srcH == expectedH) return floats
        return bilinearResize(floats, srcW, srcH, expectedW, expectedH)
    }

    private fun extractMaskFloats(mpMask: MPImage, expectedW: Int, expectedH: Int, invert: Boolean): FloatArray? {
        val srcW = mpMask.width
        val srcH = mpMask.height
        if (srcW <= 0 || srcH <= 0) return null
        val buffer = ByteBufferExtractor.extract(mpMask).asFloatBuffer()
        val rawSize = srcW * srcH
        if (buffer.remaining() < rawSize) return null
        val raw = FloatArray(rawSize)
        buffer.get(raw)

        for (i in raw.indices) {
            val v = raw[i].coerceIn(0f, 1f)
            raw[i] = if (invert) 1f - v else v
        }
        if (srcW == expectedW && srcH == expectedH) return raw
        return bilinearResize(raw, srcW, srcH, expectedW, expectedH)
    }

    private fun bilinearResize(
        src: FloatArray,
        srcW: Int,
        srcH: Int,
        dstW: Int,
        dstH: Int,
    ): FloatArray {
        val out = FloatArray(dstW * dstH)
        val scaleX = srcW.toFloat() / dstW.toFloat()
        val scaleY = srcH.toFloat() / dstH.toFloat()
        val maxSrcX = srcW - 1
        val maxSrcY = srcH - 1

        for (y in 0 until dstH) {
            val fy = ((y + 0.5f) * scaleY - 0.5f).coerceIn(0f, maxSrcY.toFloat())
            val y0 = floor(fy).toInt()
            val y1 = (y0 + 1).coerceAtMost(maxSrcY)
            val wy = fy - y0
            val wy0 = 1f - wy
            val row0 = y0 * srcW
            val row1 = y1 * srcW
            val outRow = y * dstW

            for (x in 0 until dstW) {
                val fx = ((x + 0.5f) * scaleX - 0.5f).coerceIn(0f, maxSrcX.toFloat())
                val x0 = floor(fx).toInt()
                val x1 = (x0 + 1).coerceAtMost(maxSrcX)
                val wx = fx - x0

                val v00 = src[row0 + x0]
                val v10 = src[row0 + x1]
                val v01 = src[row1 + x0]
                val v11 = src[row1 + x1]

                val top = v00 + (v10 - v00) * wx
                val bot = v01 + (v11 - v01) * wx
                out[outRow + x] = (top * wy0 + bot * wy).coerceIn(0f, 1f)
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
        private const val PERF_TAG = "MaskPerf"
        private const val SELFIE_MODEL_PATH = "models/selfie_segmenter.tflite"
        private const val DEEPLAB_MODEL_PATH = "models/deeplab_v3.tflite"
        private const val MASK_MAX_LONG_EDGE = 384
        private const val ML_INPUT_MAX_LONG_EDGE = 256
        private const val SELFIE_SKIP_DEEPLAB_COVERAGE = 0.08f
        private const val SELFIE_SKIP_DEEPLAB_CONFIDENCE = 0.75f
    }
}
