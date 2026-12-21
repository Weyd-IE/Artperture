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

    fun computeLuma(argbPixels: IntArray): FloatArray =
        FloatArray(argbPixels.size) { luma(argbPixels[it]) }

    /**
     * Extracts a connected sky region mask in [0f..1f] seeded from the top edge of the frame
     * and carved by [backgroundMask] (when available) so foreground subjects stay excluded.
     * Supports smooth sky gradients (e.g. sunsets) via local neighbor color continuity while
     * suppressing top-border occluders (trees/roofs) using edge-weighted prototype estimation.
     */
    fun buildSkyMask(
        argbPixels: IntArray,
        width: Int,
        height: Int,
        backgroundMask: FloatArray? = null,
        lumaPixels: FloatArray? = null,
    ): FloatArray {
        val total = width * height
        if (width <= 0 || height <= 0 || argbPixels.size < total) return FloatArray(0)

        val lumaArr = if (lumaPixels != null && lumaPixels.size >= total) lumaPixels else computeLuma(argbPixels)

        // 1. Estimate sky color prototype from top-row pixels (preferring brighter, low-edge samples)
        val topRows = (height * 0.12f).roundToInt().coerceIn(1, height)
        var sumR = 0f
        var sumG = 0f
        var sumB = 0f
        var protoWeight = 0f

        for (y in 0 until topRows) {
            val yu = (y - 1).coerceAtLeast(0)
            val yd = (y + 1).coerceAtMost(height - 1)
            val row = y * width
            for (x in 0 until width) {
                val idx = row + x
                val bg = backgroundMask?.getOrNull(idx) ?: 1f
                if (bg < 0.35f) continue
                val xl = (x - 1).coerceAtLeast(0)
                val xr = (x + 1).coerceAtMost(width - 1)
                val edge = abs(lumaArr[row + xr] - lumaArr[row + xl]) +
                    abs(lumaArr[yd * width + x] - lumaArr[yu * width + x])
                val c = argbPixels[idx]
                val r = ((c ushr 16) and 0xFF) / 255f
                val g = ((c ushr 8) and 0xFF) / 255f
                val b = (c and 0xFF) / 255f
                val lum = lumaArr[idx]
                val smoothWeight = 1f / (1f + edge * 8f)
                val w = (0.25f + lum) * bg * smoothWeight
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

                val lum = lumaArr[idx]
                val colorDist = hypot(hypot(r - protoR, g - protoG), b - protoB)
                val sim = exp(-colorDist * colorDist * 7.5f)
                val brightSky = ((lum - 0.18f) / 0.55f).coerceIn(0f, 1f)
                val skyChroma = if (b >= r * 0.85f || r >= g * 0.95f) 1f else 0.7f
                skyLikelihood[idx] = (sim * 0.65f + brightSky * 0.35f) * verticalPrior * skyChroma * bg
            }
        }

        // 3. 4-connected BFS flood fill seeded from top border with local gradient continuation
        val visited = BooleanArray(total)
        val queue = IntArray(total)
        var head = 0
        var tail = 0
        val threshold = 0.26f
        val gradientMinLikelihood = 0.12f
        val maxNeighborColorStep2 = 0.085f * 0.085f
        val invMaxY = 1f / (height - 1).coerceAtLeast(1)

        for (x in 0 until width) {
            if (skyLikelihood[x] >= threshold) {
                visited[x] = true
                queue[tail++] = x
            }
        }

        val result = FloatArray(total)
        fun tryEnqueue(fromIdx: Int, toIdx: Int, toY: Int) {
            if (visited[toIdx]) return
            val likelihood = skyLikelihood[toIdx]
            if (likelihood >= threshold) {
                visited[toIdx] = true
                result[toIdx] = likelihood.coerceIn(0f, 1f)
                queue[tail++] = toIdx
                return
            }
            if (likelihood < gradientMinLikelihood) return
            val bg = backgroundMask?.getOrNull(toIdx) ?: 1f
            if (bg < 0.35f || lumaArr[toIdx] < 0.22f) return
            val vPrior = 1f - (toY * invMaxY) * 0.82f
            if (vPrior < 0.28f) return

            val c0 = argbPixels[fromIdx]
            val c1 = argbPixels[toIdx]
            val dr = (((c1 ushr 16) and 0xFF) - ((c0 ushr 16) and 0xFF)) / 255f
            val dg = (((c1 ushr 8) and 0xFF) - ((c0 ushr 8) and 0xFF)) / 255f
            val db = ((c1 and 0xFF) - (c0 and 0xFF)) / 255f
            if (dr * dr + dg * dg + db * db <= maxNeighborColorStep2) {
                visited[toIdx] = true
                result[toIdx] = maxOf(likelihood, 0.48f) * bg
                queue[tail++] = toIdx
            }
        }

        for (i in 0 until tail) {
            val seedIdx = queue[i]
            result[seedIdx] = skyLikelihood[seedIdx].coerceIn(0f, 1f)
        }

        while (head < tail) {
            val idx = queue[head++]
            val x = idx % width
            val y = idx / width

            if (x > 0) tryEnqueue(idx, idx - 1, y)
            if (x + 1 < width) tryEnqueue(idx, idx + 1, y)
            if (y > 0) tryEnqueue(idx, idx - width, y - 1)
            if (y + 1 < height) tryEnqueue(idx, idx + width, y + 1)
        }

        // Boost connected sky interior smoothly toward 1.0 while keeping soft horizon transition
        for (i in 0 until total) {
            val v = result[i]
            if (v > 0f) {
                val bg = backgroundMask?.getOrNull(i) ?: 1f
                result[i] = ((v - threshold) / (0.65f - threshold)).coerceIn(0.25f, 1f) * bg
            }
        }

        // Morphological open (remove isolated window specks) + close (fill tiny sky gaps)
        val opened = morphDilate(morphErode(result, width, height, 1), width, height, 1)
        val closed = morphErode(morphDilate(opened, width, height, 1), width, height, 1)
        for (i in 0 until total) {
            val bg = backgroundMask?.getOrNull(i) ?: 1f
            closed[i] = (closed[i] * bg).coerceIn(0f, 1f)
        }
        return closed
    }

    /**
     * Border-Contrast + Structural Saliency mask for general subjects (buildings, monuments, trees, objects)
     * when portrait/object ML models have low coverage.
     */
    fun buildBorderContrastSaliencyMask(
        argbPixels: IntArray,
        width: Int,
        height: Int,
        skyMask: FloatArray? = null,
        lumaPixels: FloatArray? = null,
    ): FloatArray {
        val total = width * height
        if (width <= 0 || height <= 0 || argbPixels.size < total) return FloatArray(0)

        // Sample outer top/left/right backdrop border colors
        var bR = 0f
        var bG = 0f
        var bB = 0f
        var bWeight = 0f
        val marginX = (width * 0.08f).roundToInt().coerceIn(1, width)
        val marginY = (height * 0.08f).roundToInt().coerceIn(1, height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val onBorder = y < marginY || x < marginX || x >= width - marginX
                if (!onBorder) continue
                val idx = y * width + x
                val w = 0.35f + 0.65f * (skyMask?.getOrNull(idx) ?: 0.5f)
                val c = argbPixels[idx]
                bR += (((c ushr 16) and 0xFF) / 255f) * w
                bG += (((c ushr 8) and 0xFF) / 255f) * w
                bB += ((c and 0xFF) / 255f) * w
                bWeight += w
            }
        }
        val refR = if (bWeight > 1e-4f) bR / bWeight else 0.5f
        val refG = if (bWeight > 1e-4f) bG / bWeight else 0.5f
        val refB = if (bWeight > 1e-4f) bB / bWeight else 0.5f

        val lumaArr = if (lumaPixels != null && lumaPixels.size >= total) lumaPixels else computeLuma(argbPixels)
        val rawContrast = FloatArray(total)
        val rawEdges = FloatArray(total)

        for (y in 0 until height) {
            for (x in 0 until width) {
                val idx = y * width + x
                val c = argbPixels[idx]
                val r = ((c ushr 16) and 0xFF) / 255f
                val g = ((c ushr 8) and 0xFF) / 255f
                val b = (c and 0xFF) / 255f
                val d = hypot(hypot(r - refR, g - refG), b - refB)
                rawContrast[idx] = d

                val xl = (x - 1).coerceAtLeast(0)
                val xr = (x + 1).coerceAtMost(width - 1)
                val yu = (y - 1).coerceAtLeast(0)
                val yd = (y + 1).coerceAtMost(height - 1)
                val gx = abs(lumaArr[y * width + xr] - lumaArr[y * width + xl])
                val gy = abs(lumaArr[yd * width + x] - lumaArr[yu * width + x])
                rawEdges[idx] = (gx + gy).coerceIn(0f, 1f)
            }
        }

        val edgeEnergy = boxBlurFloat(rawEdges, width, height, radius = (minOf(width, height) / 36).coerceIn(1, 5))
        val out = FloatArray(total)
        for (y in 0 until height) {
            val ny = (y.toFloat() / (height - 1).coerceAtLeast(1) - 0.55f) / 0.42f
            for (x in 0 until width) {
                val idx = y * width + x
                val nx = (x.toFloat() / (width - 1).coerceAtLeast(1) - 0.50f) / 0.40f
                val centerPrior = exp(-(nx * nx + ny * ny) * 0.65f)
                val sky = skyMask?.getOrNull(idx) ?: 0f
                val nonSky = (1f - sky * 0.92f).coerceIn(0f, 1f)
                val score = (rawContrast[idx] * 1.45f + edgeEnergy[idx] * 1.65f + centerPrior * 0.20f) * nonSky
                out[idx] = ((score - 0.30f) / 0.45f).coerceIn(0f, 1f) * nonSky
            }
        }

        val closed = morphErode(morphDilate(out, width, height, 2), width, height, 2)
        for (i in 0 until total) {
            val sky = skyMask?.getOrNull(i) ?: 0f
            if (sky > 0.55f) closed[i] = 0f
        }
        return closed
    }

    /**
     * Builds a dedicated Foreground mask combining ML/saliency Subject silhouettes with
     * near-plane structural non-sky foreground elements (buildings, trees, lower ground objects).
     */
    fun buildForegroundMask(
        argbPixels: IntArray,
        width: Int,
        height: Int,
        subjectMask: FloatArray,
        skyMask: FloatArray,
        lumaPixels: FloatArray? = null,
    ): FloatArray {
        val total = width * height
        if (width <= 0 || height <= 0 || argbPixels.size < total) return FloatArray(0)

        val lumaArr = if (lumaPixels != null && lumaPixels.size >= total) lumaPixels else computeLuma(argbPixels)
        val edges = FloatArray(total)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val xl = (x - 1).coerceAtLeast(0)
                val xr = (x + 1).coerceAtMost(width - 1)
                val yu = (y - 1).coerceAtLeast(0)
                val yd = (y + 1).coerceAtMost(height - 1)
                edges[y * width + x] = (abs(lumaArr[y * width + xr] - lumaArr[y * width + xl]) +
                    abs(lumaArr[yd * width + x] - lumaArr[yu * width + x])).coerceIn(0f, 1f)
            }
        }
        val smoothEdges = boxBlurFloat(edges, width, height, radius = (minOf(width, height) / 40).coerceIn(1, 4))

        val out = FloatArray(total)
        for (y in 0 until height) {
            val yNorm = y.toFloat() / (height - 1).coerceAtLeast(1)
            for (x in 0 until width) {
                val idx = y * width + x
                val subj = subjectMask.getOrNull(idx)?.coerceIn(0f, 1f) ?: 0f
                val sky = skyMask.getOrNull(idx)?.coerceIn(0f, 1f) ?: 0f
                val nonSky = if (sky > 0.45f) 0f else (1f - sky * 1.4f).coerceIn(0f, 1f)
                val nearPlane = ((yNorm * 0.55f + smoothEdges[idx] * 0.85f + (1f - lumaArr[idx]) * 0.25f) * nonSky)
                    .coerceIn(0f, 1f)
                val structFg = ((nearPlane - 0.30f) / 0.42f).coerceIn(0f, 1f) * nonSky
                out[idx] = maxOf(subj, structFg).coerceIn(0f, 1f)
            }
        }
        return morphErode(morphDilate(out, width, height, 1), width, height, 1)
    }

    /**
     * Computes true Background mask that excludes both detected Subjects and non-sky Foreground
     * silhouettes (buildings, trees, objects).
     */
    fun buildBackgroundMask(
        subjectMask: FloatArray,
        foregroundMask: FloatArray,
        skyMask: FloatArray,
    ): FloatArray {
        val total = maxOf(subjectMask.size, maxOf(foregroundMask.size, skyMask.size))
        return FloatArray(total) { i ->
            val subj = subjectMask.getOrNull(i)?.coerceIn(0f, 1f) ?: 0f
            val fg = foregroundMask.getOrNull(i)?.coerceIn(0f, 1f) ?: 0f
            val sky = skyMask.getOrNull(i)?.coerceIn(0f, 1f) ?: 0f
            val combinedFg = maxOf(subj, fg * 0.92f)
            maxOf(sky * (1f - subj), 1f - combinedFg).coerceIn(0f, 1f)
        }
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
            boxBlurFloat(rawMask, width, height, radiusPx)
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

    /**
     * Fast O(N) grayscale guided filter (He et al.) that snaps coarse mask edges onto real
     * luminance boundaries in [guideLuma] without halo bleed.
     */
    fun guidedFilterMask(
        mask: FloatArray,
        guideLuma: FloatArray,
        width: Int,
        height: Int,
        radius: Int = 4,
        eps: Float = 0.01f,
    ): FloatArray {
        val total = width * height
        if (width <= 0 || height <= 0 || mask.size < total || guideLuma.size < total || radius <= 0) {
            return mask.copyOf()
        }

        val meanI = boxBlurFloat(guideLuma, width, height, radius)
        val meanP = boxBlurFloat(mask, width, height, radius)

        val ii = FloatArray(total) { i -> guideLuma[i] * guideLuma[i] }
        val ip = FloatArray(total) { i -> guideLuma[i] * mask[i] }
        val corrI = boxBlurFloat(ii, width, height, radius)
        val corrIP = boxBlurFloat(ip, width, height, radius)

        // Reuse ii/ip buffers for linear coefficients a and b to cut GC pressure on low-RAM phones
        val a = ii
        val b = ip
        for (i in 0 until total) {
            val varI = (corrI[i] - meanI[i] * meanI[i]).coerceAtLeast(0f)
            val covIP = corrIP[i] - meanI[i] * meanP[i]
            val ai = covIP / (varI + eps)
            a[i] = ai
            b[i] = meanP[i] - ai * meanI[i]
        }

        val meanA = boxBlurFloat(a, width, height, radius)
        val meanB = boxBlurFloat(b, width, height, radius)

        return FloatArray(total) { i ->
            (meanA[i] * guideLuma[i] + meanB[i]).coerceIn(0f, 1f)
        }
    }

    /**
     * Zeroes out small disconnected active regions (ML false-positive specks) whose area is below
     * [minAreaFraction] of the image.
     */
    fun removeSmallIslands(
        mask: FloatArray,
        width: Int,
        height: Int,
        activeThreshold: Float = 0.45f,
        minAreaFraction: Float = 0.01f,
    ): FloatArray {
        val total = width * height
        if (width <= 0 || height <= 0 || mask.size < total) return mask.copyOf()

        val minPixels = maxOf(8, (total * minAreaFraction).roundToInt())
        val out = mask.copyOf()
        val visited = BooleanArray(total)
        val queue = IntArray(total)

        for (start in 0 until total) {
            if (visited[start] || out[start] < activeThreshold) continue
            var head = 0
            var tail = 0
            visited[start] = true
            queue[tail++] = start

            while (head < tail) {
                val idx = queue[head++]
                val x = idx % width
                val y = idx / width

                if (x > 0) {
                    val n = idx - 1
                    if (!visited[n] && out[n] >= activeThreshold) {
                        visited[n] = true
                        queue[tail++] = n
                    }
                }
                if (x + 1 < width) {
                    val n = idx + 1
                    if (!visited[n] && out[n] >= activeThreshold) {
                        visited[n] = true
                        queue[tail++] = n
                    }
                }
                if (y > 0) {
                    val n = idx - width
                    if (!visited[n] && out[n] >= activeThreshold) {
                        visited[n] = true
                        queue[tail++] = n
                    }
                }
                if (y + 1 < height) {
                    val n = idx + width
                    if (!visited[n] && out[n] >= activeThreshold) {
                        visited[n] = true
                        queue[tail++] = n
                    }
                }
            }

            if (tail < minPixels) {
                for (i in 0 until tail) {
                    out[queue[i]] = 0f
                }
            }
        }
        return out
    }

    internal fun morphErode(input: FloatArray, width: Int, height: Int, radius: Int): FloatArray {
        val total = width * height
        if (radius <= 0 || total <= 0) return input.copyOf()
        val horiz = FloatArray(total)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                val x0 = (x - radius).coerceAtLeast(0)
                val x1 = (x + radius).coerceAtMost(width - 1)
                var minV = Float.POSITIVE_INFINITY
                for (xx in x0..x1) {
                    val v = input[row + xx]
                    if (v < minV) minV = v
                }
                horiz[row + x] = minV
            }
        }
        val out = FloatArray(total)
        for (y in 0 until height) {
            val y0 = (y - radius).coerceAtLeast(0)
            val y1 = (y + radius).coerceAtMost(height - 1)
            val outRow = y * width
            for (x in 0 until width) {
                var minV = Float.POSITIVE_INFINITY
                for (yy in y0..y1) {
                    val v = horiz[yy * width + x]
                    if (v < minV) minV = v
                }
                out[outRow + x] = minV
            }
        }
        return out
    }

    internal fun morphDilate(input: FloatArray, width: Int, height: Int, radius: Int): FloatArray {
        val total = width * height
        if (radius <= 0 || total <= 0) return input.copyOf()
        val horiz = FloatArray(total)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                val x0 = (x - radius).coerceAtLeast(0)
                val x1 = (x + radius).coerceAtMost(width - 1)
                var maxV = Float.NEGATIVE_INFINITY
                for (xx in x0..x1) {
                    val v = input[row + xx]
                    if (v > maxV) maxV = v
                }
                horiz[row + x] = maxV
            }
        }
        val out = FloatArray(total)
        for (y in 0 until height) {
            val y0 = (y - radius).coerceAtLeast(0)
            val y1 = (y + radius).coerceAtMost(height - 1)
            val outRow = y * width
            for (x in 0 until width) {
                var maxV = Float.NEGATIVE_INFINITY
                for (yy in y0..y1) {
                    val v = horiz[yy * width + x]
                    if (v > maxV) maxV = v
                }
                out[outRow + x] = maxV
            }
        }
        return out
    }

    /**
     * Separable O(W*H) sliding-window box blur using a cache-friendly row-major vertical pass.
     */
    internal fun boxBlurFloat(input: FloatArray, width: Int, height: Int, radius: Int): FloatArray {
        val total = width * height
        if (radius <= 0 || width <= 0 || height <= 0 || input.size < total) return input.copyOf()

        val horiz = FloatArray(total)
        val initRight = radius.coerceAtMost(width - 1)
        for (y in 0 until height) {
            val row = y * width
            var sum = 0.0
            for (xx in 0..initRight) sum += input[row + xx]
            for (x in 0 until width) {
                if (x > 0) {
                    val addX = x + radius
                    if (addX < width) sum += input[row + addX]
                    val remX = x - radius - 1
                    if (remX >= 0) sum -= input[row + remX]
                }
                val x0 = (x - radius).coerceAtLeast(0)
                val x1 = (x + radius).coerceAtMost(width - 1)
                horiz[row + x] = (sum / (x1 - x0 + 1)).toFloat()
            }
        }

        val vert = FloatArray(total)
        val colSum = DoubleArray(width)
        val initBottom = radius.coerceAtMost(height - 1)
        for (yy in 0..initBottom) {
            val row = yy * width
            for (x in 0 until width) {
                colSum[x] += horiz[row + x]
            }
        }
        for (y in 0 until height) {
            if (y > 0) {
                val addY = y + radius
                if (addY < height) {
                    val addRow = addY * width
                    for (x in 0 until width) colSum[x] += horiz[addRow + x]
                }
                val remY = y - radius - 1
                if (remY >= 0) {
                    val remRow = remY * width
                    for (x in 0 until width) colSum[x] -= horiz[remRow + x]
                }
            }
            val y0 = (y - radius).coerceAtLeast(0)
            val y1 = (y + radius).coerceAtMost(height - 1)
            val invCount = 1.0 / (y1 - y0 + 1)
            val outRow = y * width
            for (x in 0 until width) {
                vert[outRow + x] = (colSum[x] * invCount).toFloat()
            }
        }
        return vert
    }
}
