package com.artperture.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MaskDrawingEngineTest {

    @Test
    fun brushStrokeAddAndSubtractClampAndRespectHardness() {
        val w = 32
        val h = 32
        val buf = FloatArray(w * h)

        // Add horizontal stroke across middle
        MaskDrawingEngine.paintBrushStroke(
            buffer = buf,
            width = w,
            height = h,
            x0 = 0.2f,
            y0 = 0.5f,
            x1 = 0.8f,
            y1 = 0.5f,
            radiusNorm = 0.25f,
            hardness = 0.9f,
            isAdd = true,
        )

        val centerIdx = 16 * w + 16
        val cornerIdx = 0
        assertEquals(1f, buf[centerIdx], 1e-4f)
        assertEquals(0f, buf[cornerIdx], 1e-4f)

        // Subtract right side of the stroke
        MaskDrawingEngine.paintBrushStroke(
            buffer = buf,
            width = w,
            height = h,
            x0 = 0.65f,
            y0 = 0.5f,
            x1 = 0.85f,
            y1 = 0.5f,
            radiusNorm = 0.30f,
            hardness = 0.95f,
            isAdd = false,
        )

        assertEquals(1f, buf[16 * w + 9], 1e-4f)
        assertEquals(0f, buf[16 * w + 24], 1e-4f)
        assertTrue(buf.all { it in 0f..1f })
    }

    @Test
    fun polygonScanlineFillsConvexAndConcaveShapesAndSupportsSubtract() {
        val w = 40
        val h = 40
        val buf = FloatArray(w * h)

        // Concave U-shape polygon in center
        val uShape = listOf(
            0.20f to 0.20f,
            0.35f to 0.20f,
            0.35f to 0.60f,
            0.65f to 0.60f,
            0.65f to 0.20f,
            0.80f to 0.20f,
            0.80f to 0.80f,
            0.20f to 0.80f,
        )
        MaskDrawingEngine.rasterizePolygon(
            buffer = buf,
            width = w,
            height = h,
            vertices = uShape,
            featherPx = 0f,
            isAdd = true,
        )

        // Inside left vertical pillar (x=0.275, y=0.35) -> filled
        assertEquals(1f, buf[14 * w + 11], 1e-4f)
        // Inside bottom crossbar (x=0.50, y=0.70) -> filled
        assertEquals(1f, buf[28 * w + 20], 1e-4f)
        // Inside concave notch (x=0.50, y=0.35) -> NOT filled
        assertEquals(0f, buf[14 * w + 20], 1e-4f)

        // Subtract central square from bottom crossbar
        val cutout = listOf(
            0.40f to 0.65f,
            0.60f to 0.65f,
            0.60f to 0.78f,
            0.40f to 0.78f,
        )
        MaskDrawingEngine.rasterizePolygon(
            buffer = buf,
            width = w,
            height = h,
            vertices = cutout,
            featherPx = 0f,
            isAdd = false,
        )
        assertEquals(0f, buf[28 * w + 20], 1e-4f)
        assertEquals(1f, buf[28 * w + 10], 1e-4f)
    }
}
