package com.artperture.app.domain

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Pure-Kotlin sky/foreground mask refinement, separable edge feathering, inversion,
 * and contrast-weighted swirl anchor scoring.
 */
object MaskProcessor {

    /**
     * Extracts a connected sky region mask in [0f..1f] seeded from the top edge of the frame
     * and carved by [backgroundMask] (when available) so foreground subjects stay excluded.
     */
    fun buildSkyMask(
        argbPixels: IntArray,
        width: Int,
        height: Int,
        backgroundMask: FloatArray? = null,
    ): FloatArray {
        val total = width * height
        if (width <= 0 || height <= 0 || argbPixels.size < total) return FloatArray(0)

        // 1. Estimate sky color prototype from top-row pixels (preferring brighter, low-gradient samples)
        val topRows = (height * 0.12f).roundToInt().coerceIn(1, height)
        var sumR = 0f
        var sumG = 0f
        var sumB = 0f
        var protoWeight = 0f

        for (y in 0 until topRows) {
            for (x in 0 until width) {
                val idx = y * width + x
                val bg = backgroundMask?.getOrNull(idx) ?: 1f
                if (bg < 0.35f) continue
                val c = argbPixels[idx]
                val r = ((c ushr 16) and 0xFF) / 255f
                val g = ((c ushr 8) and 0xFF) / 255f
                val b = (c and 0xFF) / 255f
                val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
                val w = (0.25f + lum) * bg
                sumR += r * w
                sumG += g * w
                sumB += b * w
                protoWeight += w
            }
        }

        val protoR = if (protoWeight > 1e-4f) sumR / protoWeight else 0.5f
        val protoG = if (protoWeight > 1e-4f) sumG / protoWeight else 0.6f
        val protoB = if (protoWeight > 1e-4f) sumB / protoWeight else 0.8f

        // 2. Per-pixel sky likelihood combining top-row color similarity + sky affinity + height prior
        val skyLikelihood = FloatArray(total)
        for (y in 0 until height) {
            val yNorm = y.toFloat() / (height - 1).coerceAtLeast(1)
            val verticalPrior = (1f - yNorm * 0.82f).coerceIn(0.12f, 1f)
            for (x in 0 until width) {
                val idx = y * width + x
                val bg = backgroundMask?.getOrNull(idx) ?: 1f
                if (bg < 0.15f) {
                    skyLikelihood[idx] = 0f
                    continue
                }
                val c = argbPixels[idx]
                val r = ((c ushr 16) and 0xFF) / 255f
                val g = ((c ushr 8) and 0xFF) / 255f
                val b = (c and 0xFF) / 255f

                val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
                val colorDist = hypot(hypot(r - protoR, g - protoG), b - protoB)
                val sim = exp(-colorDist * colorDist * 7.5f)
                val brightSky = ((lum - 0.18f) / 0.55f).coerceIn(0f, 1f)
                val skyChroma = if (b >= r * 0.85f || r >= g * 0.95f) 1f else 0.7f
                skyLikelihood[idx] = (sim * 0.65f + brightSky * 0.35f) * verticalPrior * skyChroma * bg
            }
        }

        // 3. 4-connected BFS flood fill seeded from top border so isolated lower foreground colors are ignored
        val visited = BooleanArray(total)
        val queue = IntArray(total)
        var head = 0
        var tail = 0
        val threshold = 0.26f

        for (x in 0 until width) {
            if (skyLikelihood[x] >= threshold) {
                visited[x] = true
                queue[tail++] = x
            }
        }

        val result = FloatArray(total)
        while (head < tail) {
            val idx = queue[head++]
            result[idx] = skyLikelihood[idx].coerceIn(0f, 1f)

            val x = idx % width
            val y = idx / width

            if (x > 0) {
                val n = idx - 1
                if (!visited[n] && skyLikelihood[n] >= threshold) {
                    visited[n] = true
                    queue[tail++] = n
                }
            }
            if (x + 1 < width) {
                val n = idx + 1
                if (!visited[n] && skyLikelihood[n] >= threshold) {
                    visited[n] = true
                    queue[tail++] = n
                }
            }
            if (y > 0) {
                val n = idx - width
                if (!visited[n] && skyLikelihood[n] >= threshold) {
                    visited[n] = true
                    queue[tail++] = n
                }
            }
            if (y + 1 < height) {
                val n = idx + width
                if (!visited[n] && skyLikelihood[n] >= threshold) {
                    visited[n] = true
                    queue[tail++] = n
                }
            }
        }

        // Boost connected sky interior smoothly toward 1.0 while keeping soft horizon transition
        for (i in 0 until total) {
            val v = result[i]
            if (v > 0f) {
                val bg = backgroundMask?.getOrNull(i) ?: 1f
                result[i] = ((v - threshold) / (0.65f - threshold)).coerceIn(0.25f, 1f) * bg
            }
        }
        return result
    }

    /**
     * Applies separable 2-pass box blur feathering and optional inversion, returning [0..255] bytes.
     */
    fun applyFeatherAndInvert(
        rawMask: FloatArray,
        width: Int,
        height: Int,
        featherRadius: Float,
        invert: Boolean,
    ): ByteArray {
        val total = width * height
        if (width <= 0 || height <= 0 || rawMask.size < total) return ByteArray(0)

        val radiusPx = (featherRadius.coerceIn(0f, 1f) * minOf(width, height) * 0.12f)
            .roundToInt()
            .coerceIn(0, 24)

        val smoothed = if (radiusPx > 0) {
            val horiz = FloatArray(total)
            for (y in 0 until height) {
                val rowOff = y * width
                for (x in 0 until width) {
                    val x0 = (x - radiusPx).coerceAtLeast(0)
                    val x1 = (x + radiusPx).coerceAtMost(width - 1)
                    var sum = 0f
                    for (xx in x0..x1) {
                        sum += rawMask[rowOff + xx]
                    }
                    horiz[rowOff + x] = sum / (x1 - x0 + 1)
                }
            }
            val vert = FloatArray(total)
            for (y in 0 until height) {
                val y0 = (y - radiusPx).coerceAtLeast(0)
                val y1 = (y + radiusPx).coerceAtMost(height - 1)
                val count = (y1 - y0 + 1).toFloat()
                for (x in 0 until width) {
                    var sum = 0f
                    for (yy in y0..y1) {
                        sum += horiz[yy * width + x]
                    }
                    vert[y * width + x] = sum / count
                }
            }
            vert
        } else {
            rawMask
        }

        return ByteArray(total) { i ->
            val v = smoothed[i].coerceIn(0f, 1f)
            val finalVal = if (invert) 1f - v else v
            (finalVal * 255f + 0.5f).toInt().coerceIn(0, 255).toByte()
        }
    }

    fun buildContrastAnchorWeightProvider(
        mask: com.artperture.app.model.MaskData?,
        argbPixels: IntArray?,
        width: Int,
        height: Int,
    ): AnchorWeightProvider {
        if (mask == null && (argbPixels == null || width <= 0 || height <= 0)) {
            return UniformWeightProvider
        }
        return AnchorWeightProvider { u, v ->
            val maskWeight = if (mask != null && mask.width > 0 && mask.height > 0) {
                val mx = (u.coerceIn(0f, 1f) * (mask.width - 1)).roundToInt()
                val my = (v.coerceIn(0f, 1f) * (mask.height - 1)).roundToInt()
                val alpha = (mask.alpha[my * mask.width + mx].toInt() and 0xFF) / 255f
                if (alpha < 0.15f) 0f else alpha
            } else {
                1f
            }
            if (maskWeight <= 0f) return@AnchorWeightProvider 0f

            val contrast = if (argbPixels != null && width > 2 && height > 2 && argbPixels.size >= width * height) {
                val px = (u.coerceIn(0f, 1f) * (width - 1)).roundToInt().coerceIn(1, width - 2)
                val py = (v.coerceIn(0f, 1f) * (height - 1)).roundToInt().coerceIn(1, height - 2)
                val lumL = luma(argbPixels[py * width + (px - 1)])
                val lumR = luma(argbPixels[py * width + (px + 1)])
                val lumU = luma(argbPixels[(py - 1) * width + px])
                val lumD = luma(argbPixels[(py + 1) * width + px])
                (abs(lumR - lumL) + abs(lumD - lumU)).coerceIn(0f, 1f)
            } else {
                0.5f
            }
            maskWeight * (0.30f + 0.70f * contrast)
        }
    }

    private fun luma(argb: Int): Float {
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        return 0.2126f * r + 0.7152f * g + 0.0722f * b
    }
}
