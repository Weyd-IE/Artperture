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
    fun composeMultiLayerHeightMapRespectsVisibilityReorderingAndLegacyIds() {
        val w = 8
        val h = 8
        val labels = IntArray(w * h) { idx -> if (idx / w < 4) 0 else 1 }
        val autoMasks = PaperCutLayerBuilder.extractAutoLayerMasks(labels, w, h, layerCount = 2)
        val layers = listOf(
            PaperCutLayer(id = "0", name = "Sky", visible = true, orderIndex = 0, autoBandIndex = null),
            PaperCutLayer(id = "1", name = "Subject", visible = false, orderIndex = 1, autoBandIndex = null),
        )

        val hiddenMap = PaperCutLayerBuilder.composeMultiLayerHeightMap(autoMasks, layers, w, h)
        // When layer 1 is hidden, it stays at layer 0's height; legacy numeric IDs resolve to auto_0/auto_1
        assertEquals(hiddenMap.alpha[0], hiddenMap.alpha[7 * w])

        // Reordering layer 0 in front of layer 1 flips relative heights
        val reordered = listOf(
            PaperCutLayer(id = "0", name = "Sky", visible = true, orderIndex = 1, autoBandIndex = null),
            PaperCutLayer(id = "1", name = "Subject", visible = true, orderIndex = 0, autoBandIndex = null),
        )
        val reorderedMap = PaperCutLayerBuilder.composeMultiLayerHeightMap(autoMasks, reordered, w, h)
        val h0 = reorderedMap.alpha[0].toInt() and 0xFF
        val h1 = reorderedMap.alpha[7 * w].toInt() and 0xFF
        assertTrue("Expected reordered layer 0 ($h0) > layer 1 ($h1)", h0 > h1)
    }

    @Test
    fun composeMultiLayerHeightMapIntegratesCustomNamedMaskLayers() {
        val w = 8
        val h = 8
        val labels = IntArray(w * h) { idx -> if (idx / w < 4) 0 else 1 }
        val autoMasks = PaperCutLayerBuilder.extractAutoLayerMasks(labels, w, h, layerCount = 2)

        // Add custom painted silhouette layer on center pixel (x=4, y=2 inside sky region)
        val customMask = FloatArray(w * h)
        customMask[2 * w + 4] = 1f
        val allMasks = autoMasks + ("custom_moon" to customMask)

        val layers = listOf(
            PaperCutLayer(id = "auto_0", name = "Sky", visible = true, orderIndex = 0, autoBandIndex = 0),
            PaperCutLayer(id = "auto_1", name = "Ground", visible = true, orderIndex = 1, autoBandIndex = 1),
            PaperCutLayer(id = "custom_moon", name = "Moon", visible = true, orderIndex = 2, autoBandIndex = null),
        )

        val map = PaperCutLayerBuilder.composeMultiLayerHeightMap(allMasks, layers, w, h)
        val skyH = map.alpha[2 * w + 0].toInt() and 0xFF
        val groundH = map.alpha[6 * w + 0].toInt() and 0xFF
        val moonH = map.alpha[2 * w + 4].toInt() and 0xFF

        assertTrue("Expected ground ($groundH) > sky ($skyH)", groundH > skyH)
        assertTrue("Expected front custom moon ($moonH) > ground ($groundH)", moonH > groundH)
    }
}
