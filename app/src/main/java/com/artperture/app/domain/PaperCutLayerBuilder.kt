package com.artperture.app.domain

import com.artperture.app.model.MaskData
import com.artperture.app.model.PaperCutLayer
import kotlin.math.roundToInt

/**
 * Pure-Kotlin semantic layer builder for 3D Paper Cut:
 * combines MediaPipe foreground subject + sky flood-fill + smoothed structural elevation,
 * applies morphological majority & small-island cleanup to eliminate noisy confetti fragments,
 * and composes user layer visibility/order/depth offsets into an R8 height map.
 */
object PaperCutLayerBuilder {

    fun buildSemanticDepthField(
        argbPixels: IntArray,
        width: Int,
        height: Int,
        backgroundMask: FloatArray?,
        skyMask: FloatArray?,
    ): FloatArray {
        val total = width * height
        if (width <= 0 || height <= 0 || argbPixels.size < total) return FloatArray(0)

        val luma = FloatArray(total) { i ->
            val c = argbPixels[i]
            val r = ((c ushr 16) and 0xFF) / 255f
            val g = ((c ushr 8) and 0xFF) / 255f
            val b = (c and 0xFF) / 255f
            0.2126f * r + 0.7152f * g + 0.0722f * b
        }

        val smoothLuma = boxBlur(luma, width, height, radius = 4)
        val depth = FloatArray(total)

        for (y in 0 until height) {
            val yNorm = y.toFloat() / (height - 1).coerceAtLeast(1)
            for (x in 0 until width) {
                val idx = y * width + x
                val bg = backgroundMask?.getOrNull(idx)?.coerceIn(0f, 1f) ?: 1f
                val sky = skyMask?.getOrNull(idx)?.coerceIn(0f, 1f) ?: 0f
                val subject = 1f - bg
                val sl = smoothLuma[idx]

                // 3 coherent depth zones:
                // Far Sky (0.02..0.24), Midground/Ground (0.28..0.76), Foreground Subject (0.80..0.98)
                val skyDepth = (0.04f + 0.16f * yNorm + 0.06f * (1f - sl)).coerceIn(0.02f, 0.25f)
                val midDepth = (0.28f + 0.48f * (0.58f * yNorm + 0.42f * (1f - sl))).coerceIn(0.28f, 0.76f)
                val subjectDepth = (0.82f + 0.16f * (1f - sl)).coerceIn(0.80f, 0.99f)

                val envDepth = midDepth + (skyDepth - midDepth) * sky
                depth[idx] = envDepth + (subjectDepth - envDepth) * subject
            }
        }
        return boxBlur(depth, width, height, radius = 2)
    }

    fun quantizeAndCleanLayers(
        depthField: FloatArray,
        width: Int,
        height: Int,
        layerCount: Int,
        edgeSimplification: Float,
    ): IntArray {
        val total = width * height
        if (width <= 0 || height <= 0 || depthField.size < total) return IntArray(0)
        val n = layerCount.coerceIn(3, 7)

        var labels = IntArray(total) { i ->
            (depthField[i].coerceIn(0f, 0.9999f) * n).toInt().coerceIn(0, n - 1)
        }

        val simp = edgeSimplification.coerceIn(0f, 1f)
        val majorityPasses = 1 + (simp * 2.5f).roundToInt()
        val radius = if (simp > 0.35f) 2 else 1

        repeat(majorityPasses) {
            labels = majorityFilter(labels, width, height, n, radius)
        }

        val minIslandPx = (total * (0.0015f + 0.0045f * simp)).roundToInt().coerceAtLeast(4)
        return removeSmallIslands(labels, width, height, minIslandPx)
    }

    fun extractAutoLayerMasks(
        cleanedLayers: IntArray,
        width: Int,
        height: Int,
        layerCount: Int,
    ): Map<String, FloatArray> {
        val total = width * height
        if (width <= 0 || height <= 0 || cleanedLayers.size < total) return emptyMap()
        val n = layerCount.coerceIn(2, 7)
        val result = LinkedHashMap<String, FloatArray>(n)
        for (k in 0 until n) {
            val arr = FloatArray(total)
            for (i in 0 until total) {
                if (cleanedLayers[i] == k) arr[i] = 1f
            }
            result["auto_$k"] = arr
        }
        return result
    }

    /**
     * Composites both auto-extracted and user-created named mask layers bottom-to-top by [PaperCutLayer.orderIndex]
     * into an R8 height map for 3D Paper Cut shadows and edge rim highlights.
     */
    fun composeMultiLayerHeightMap(
        layerMasks: Map<String, FloatArray>,
        layers: List<PaperCutLayer>,
        width: Int,
        height: Int,
    ): MaskData {
        val total = width * height
        if (width <= 0 || height <= 0 || layers.isEmpty()) {
            return MaskData(0, 0, ByteArray(0))
        }

        val ordered = layers.sortedBy { it.orderIndex }
        val visibleLayers = ordered.filter { it.visible }
        if (visibleLayers.isEmpty()) {
            return MaskData(width, height, ByteArray(total) { 12 })
        }

        val visCount = visibleLayers.size
        val heights = FloatArray(total) {
            (0.14f + visibleLayers.first().depthOffset).coerceIn(0.05f, 1f)
        }

        visibleLayers.forEachIndexed { visRank, layer ->
            val mask = layerMasks[layer.id] ?: return@forEachIndexed
            if (mask.size < total) return@forEachIndexed
            val base = 0.14f + 0.84f * (visRank.toFloat() / (visCount - 1).coerceAtLeast(1))
            val layerH = (base + layer.depthOffset).coerceIn(0.05f, 1f)
            for (i in 0 until total) {
                val m = mask[i].coerceIn(0f, 1f)
                if (m <= 0.35f) continue
                val blend = ((m - 0.35f) / 0.30f).coerceIn(0f, 1f)
                heights[i] = heights[i] * (1f - blend) + layerH * blend
            }
        }

        val bytes = ByteArray(total) { i ->
            (heights[i] * 255f + 0.5f).toInt().coerceIn(0, 255).toByte()
        }
        return MaskData(width = width, height = height, alpha = bytes)
    }

    fun composeLayerHeightMap(
        cleanedLayers: IntArray,
        width: Int,
        height: Int,
        layers: List<PaperCutLayer>,
        layerCount: Int,
    ): MaskData {
        val total = width * height
        if (width <= 0 || height <= 0 || cleanedLayers.size < total) {
            return MaskData(0, 0, ByteArray(0))
        }

        val n = layerCount.coerceIn(2, 7)
        val byBand = layers.mapNotNull { l ->
            val band = l.autoBandIndex ?: l.id.removePrefix("auto_").toIntOrNull()
            if (band != null) band to l else null
        }.toMap()

        // Map ordered visible layers smoothly to [0.12 .. 1.0]; hidden layers drop back to nearest lower visible height
        val ordered = (0 until n).map { band ->
            byBand[band] ?: PaperCutLayer(
                id = "auto_$band",
                name = "Layer ${band + 1}",
                orderIndex = band,
                autoBandIndex = band,
            )
        }.sortedBy { it.orderIndex }

        val idToHeight = FloatArray(n)
        var lastVisibleHeight = 0.02f
        val visibleCount = ordered.count { it.visible }.coerceAtLeast(1)
        var visRank = 0
        for (layer in ordered) {
            val band = layer.autoBandIndex ?: layer.id.removePrefix("auto_").toIntOrNull() ?: continue
            if (band !in 0 until n) continue
            if (layer.visible) {
                val base = 0.14f + 0.84f * (visRank.toFloat() / (visibleCount - 1).coerceAtLeast(1))
                val h = (base + layer.depthOffset).coerceIn(0.05f, 1f)
                idToHeight[band] = h
                lastVisibleHeight = h
                visRank++
            } else {
                idToHeight[band] = lastVisibleHeight
            }
        }

        val bytes = ByteArray(total) { i ->
            val lid = cleanedLayers[i].coerceIn(0, n - 1)
            (idToHeight[lid] * 255f + 0.5f).toInt().coerceIn(0, 255).toByte()
        }
        return MaskData(width = width, height = height, alpha = bytes)
    }

    private fun majorityFilter(
        labels: IntArray,
        width: Int,
        height: Int,
        layerCount: Int,
        radius: Int,
    ): IntArray {
        val out = IntArray(labels.size)
        val counts = IntArray(layerCount)
        for (y in 0 until height) {
            val y0 = (y - radius).coerceAtLeast(0)
            val y1 = (y + radius).coerceAtMost(height - 1)
            for (x in 0 until width) {
                counts.fill(0)
                val x0 = (x - radius).coerceAtLeast(0)
                val x1 = (x + radius).coerceAtMost(width - 1)
                for (yy in y0..y1) {
                    val row = yy * width
                    for (xx in x0..x1) {
                        counts[labels[row + xx]]++
                    }
                }
                var bestLabel = labels[y * width + x]
                var bestCount = -1
                for (k in 0 until layerCount) {
                    if (counts[k] > bestCount) {
                        bestCount = counts[k]
                        bestLabel = k
                    }
                }
                out[y * width + x] = bestLabel
            }
        }
        return out
    }

    private fun removeSmallIslands(
        labels: IntArray,
        width: Int,
        height: Int,
        minIslandPx: Int,
    ): IntArray {
        val total = labels.size
        val out = labels.copyOf()
        val visited = BooleanArray(total)
        val queue = IntArray(total)
        val component = IntArray(total)

        for (start in 0 until total) {
            if (visited[start]) continue
            val targetLabel = out[start]
            var head = 0
            var tail = 0
            queue[tail++] = start
            visited[start] = true

            var neighborLabel = targetLabel
            var hasNeighbor = false

            while (head < tail) {
                val idx = queue[head]
                component[head] = idx
                head++

                val x = idx % width
                val y = idx / width

                val neighbors = intArrayOf(
                    if (x > 0) idx - 1 else -1,
                    if (x + 1 < width) idx + 1 else -1,
                    if (y > 0) idx - width else -1,
                    if (y + 1 < height) idx + width else -1,
                )
                for (nIdx in neighbors) {
                    if (nIdx < 0) continue
                    val nLabel = out[nIdx]
                    if (nLabel == targetLabel) {
                        if (!visited[nIdx]) {
                            visited[nIdx] = true
                            queue[tail++] = nIdx
                        }
                    } else if (!hasNeighbor) {
                        neighborLabel = nLabel
                        hasNeighbor = true
                    }
                }
            }

            if (tail < minIslandPx && hasNeighbor) {
                for (i in 0 until tail) {
                    out[component[i]] = neighborLabel
                }
            }
        }
        return out
    }

    private fun boxBlur(input: FloatArray, width: Int, height: Int, radius: Int): FloatArray {
        val total = input.size
        val horiz = FloatArray(total)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                val x0 = (x - radius).coerceAtLeast(0)
                val x1 = (x + radius).coerceAtMost(width - 1)
                var sum = 0f
                for (xx in x0..x1) sum += input[row + xx]
                horiz[row + x] = sum / (x1 - x0 + 1)
            }
        }
        val vert = FloatArray(total)
        for (y in 0 until height) {
            val y0 = (y - radius).coerceAtLeast(0)
            val y1 = (y + radius).coerceAtMost(height - 1)
            val count = (y1 - y0 + 1).toFloat()
            for (x in 0 until width) {
                var sum = 0f
                for (yy in y0..y1) sum += horiz[yy * width + x]
                vert[y * width + x] = sum / count
            }
        }
        return vert
    }
}
