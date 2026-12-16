package com.artperture.app.domain

import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Pure-Kotlin rasterizer for interactive Brush and Point-to-Point Polygon mask editing
 * on normalized [0f..1f] FloatArray mask buffers.
 */
object MaskDrawingEngine {

    /**
     * Paints a capsule brush stroke from (x0, y0) to (x1, y1) in normalized [0..1] image UV space.
     */
    fun paintBrushStroke(
        buffer: FloatArray,
        width: Int,
        height: Int,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        radiusNorm: Float,
        hardness: Float,
        isAdd: Boolean,
    ) {
        if (width <= 0 || height <= 0 || buffer.size < width * height) return

        val maxX = (width - 1).coerceAtLeast(1)
        val maxY = (height - 1).coerceAtLeast(1)
        val ax = x0.coerceIn(0f, 1f) * maxX
        val ay = y0.coerceIn(0f, 1f) * maxY
        val bx = x1.coerceIn(0f, 1f) * maxX
        val by = y1.coerceIn(0f, 1f) * maxY

        val radiusPx = (radiusNorm.coerceIn(0.005f, 0.5f) * minOf(width, height) * 0.5f)
            .coerceAtLeast(1.5f)
        val innerPx = radiusPx * hardness.coerceIn(0f, 0.98f)
        val featherSpan = (radiusPx - innerPx).coerceAtLeast(1e-4f)

        val bbMinX = (minOf(ax, bx) - radiusPx - 1f).toInt().coerceIn(0, width - 1)
        val bbMaxX = (maxOf(ax, bx) + radiusPx + 1f).toInt().coerceIn(0, width - 1)
        val bbMinY = (minOf(ay, by) - radiusPx - 1f).toInt().coerceIn(0, height - 1)
        val bbMaxY = (maxOf(ay, by) + radiusPx + 1f).toInt().coerceIn(0, height - 1)

        val abx = bx - ax
        val aby = by - ay
        val abLen2 = abx * abx + aby * aby

        for (y in bbMinY..bbMaxY) {
            val rowOff = y * width
            val py = y.toFloat()
            for (x in bbMinX..bbMaxX) {
                val px = x.toFloat()
                val t = if (abLen2 > 1e-6f) {
                    (((px - ax) * abx + (py - ay) * aby) / abLen2).coerceIn(0f, 1f)
                } else 0f
                val cx = ax + abx * t
                val cy = ay + aby * t
                val dist = hypot(px - cx, py - cy)
                if (dist >= radiusPx) continue

                val brushAlpha = if (dist <= innerPx) {
                    1f
                } else {
                    val u = ((dist - innerPx) / featherSpan).coerceIn(0f, 1f)
                    1f - u * u * (3f - 2f * u)
                }

                val idx = rowOff + x
                buffer[idx] = if (isAdd) {
                    maxOf(buffer[idx], brushAlpha).coerceIn(0f, 1f)
                } else {
                    (buffer[idx] * (1f - brushAlpha)).coerceIn(0f, 1f)
                }
            }
        }
    }

    /**
     * Rasterizes a closed polygon using an even-odd horizontal scanline algorithm and
     * composites it into [buffer] via Add (max) or Subtract.
     */
    fun rasterizePolygon(
        buffer: FloatArray,
        width: Int,
        height: Int,
        vertices: List<Pair<Float, Float>>,
        featherPx: Float = 1.5f,
        isAdd: Boolean,
    ) {
        val total = width * height
        if (vertices.size < 3 || width <= 0 || height <= 0 || buffer.size < total) return

        val vx = FloatArray(vertices.size) { i -> vertices[i].first.coerceIn(0f, 1f) * width }
        val vy = FloatArray(vertices.size) { i -> vertices[i].second.coerceIn(0f, 1f) * height }

        val polyMask = FloatArray(total)
        val intersections = FloatArray(vertices.size)
        val n = vertices.size

        for (y in 0 until height) {
            val py = y + 0.5f
            var count = 0
            var j = n - 1
            for (i in 0 until n) {
                val yi = vy[i]
                val yj = vy[j]
                if ((yi > py) != (yj > py)) {
                    val xInt = vx[i] + (py - yi) * (vx[j] - vx[i]) / (yj - yi)
                    intersections[count++] = xInt
                }
                j = i
            }
            if (count < 2) continue

            // Insertion sort on tiny intersection list
            for (a in 1 until count) {
                val key = intersections[a]
                var b = a - 1
                while (b >= 0 && intersections[b] > key) {
                    intersections[b + 1] = intersections[b]
                    b--
                }
                intersections[b + 1] = key
            }

            val rowOff = y * width
            var k = 0
            while (k + 1 < count) {
                val xStart = intersections[k].roundToInt().coerceIn(0, width)
                val xEnd = intersections[k + 1].roundToInt().coerceIn(0, width)
                for (x in xStart until xEnd) {
                    polyMask[rowOff + x] = 1f
                }
                k += 2
            }
        }

        val blurR = featherPx.roundToInt().coerceIn(0, 4)
        val finalPoly = if (blurR > 0) boxBlur(polyMask, width, height, blurR) else polyMask

        for (i in 0 until total) {
            val m = finalPoly[i].coerceIn(0f, 1f)
            if (m <= 0f) continue
            buffer[i] = if (isAdd) {
                maxOf(buffer[i], m).coerceIn(0f, 1f)
            } else {
                (buffer[i] * (1f - m)).coerceIn(0f, 1f)
            }
        }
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
