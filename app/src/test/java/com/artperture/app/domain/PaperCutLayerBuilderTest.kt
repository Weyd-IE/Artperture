package com.artperture.app.domain

import com.artperture.app.model.PaperCutLayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaperCutLayerBuilderTest {

    @Test
    fun semanticDepthOrdersSkyBehindMidgroundAndSubjectInFront() {
        val w = 24
        val h = 24
        val pixels = IntArray(w * h) { 0xFF667788.toInt() }
        val bgMask = FloatArray(w * h) { 1f }
        val skyMask = FloatArray(w * h)

        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                if (y < 8) skyMask[idx] = 1f
                if (x in 9..14 && y >= 10) bgMask[idx] = 0f
            }
        }

        val depth = PaperCutLayerBuilder.buildSemanticDepthField(pixels, w, h, bgMask, skyMask)
        assertEquals(w * h, depth.size)

        val skyD = depth[2 * w + 2]
        val midD = depth[14 * w + 2]
        val subjD = depth[16 * w + 12]
        assertTrue("Expected sky ($skyD) < midground ($midD)", skyD < midD)
        assertTrue("Expected midground ($midD) < subject ($subjD)", midD < subjD)
    }

    @Test
    fun morphologicalCleanupRemovesIsolatedConfettiPixel() {
        val w = 16
        val h = 16
        val depth = FloatArray(w * h) { 0.1f }
        // Single isolated high-depth confetti pixel in the middle of layer 0
        depth[8 * w + 8] = 0.95f

        val cleaned = PaperCutLayerBuilder.quantizeAndCleanLayers(
            depthField = depth,
            width = w,
            height = h,
            layerCount = 5,
            edgeSimplification = 0.7f,
        )
        assertEquals(0, cleaned[8 * w + 8])
    }

    @Test
    fun composeLayerHeightMapRespectsVisibilityAndReordering() {
        val w = 8
        val h = 8
        val labels = IntArray(w * h) { idx -> if (idx / w < 4) 0 else 1 }
        val layers = listOf(
            PaperCutLayer(id = 0, label = "Sky", visible = true, orderIndex = 0),
            PaperCutLayer(id = 1, label = "Subject", visible = false, orderIndex = 1),
        )

        val hiddenMap = PaperCutLayerBuilder.composeLayerHeightMap(labels, w, h, layers, layerCount = 2)
        // When layer 1 is hidden, it drops back to layer 0's height
        assertEquals(hiddenMap.alpha[0], hiddenMap.alpha[7 * w])

        // Reordering layer 0 in front of layer 1 flips relative heights
        val reordered = listOf(
            PaperCutLayer(id = 0, label = "Sky", visible = true, orderIndex = 1),
            PaperCutLayer(id = 1, label = "Subject", visible = true, orderIndex = 0),
        )
        val reorderedMap = PaperCutLayerBuilder.composeLayerHeightMap(labels, w, h, reordered, layerCount = 2)
        val h0 = reorderedMap.alpha[0].toInt() and 0xFF
        val h1 = reorderedMap.alpha[7 * w].toInt() and 0xFF
        assertTrue("Expected reordered layer 0 ($h0) > layer 1 ($h1)", h0 > h1)
    }
}
