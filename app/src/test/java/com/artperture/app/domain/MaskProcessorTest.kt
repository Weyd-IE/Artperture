package com.artperture.app.domain

import com.artperture.app.model.MaskData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MaskProcessorTest {

    @Test
    fun skyMaskFloodFillSelectsConnectedTopSkyAndExcludesSubjectCutout() {
        val w = 16
        val h = 16
        val pixels = IntArray(w * h)
        val bgMask = FloatArray(w * h) { 1f }

        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                pixels[idx] = when {
                    // Upper half: bright blue sky
                    y < 8 -> 0xFF6BA8E5.toInt()
                    // Lower half: dark ground with an isolated bright blue puddle in bottom-right
                    y >= 11 && x >= 10 -> 0xFF6BA8E5.toInt()
                    else -> 0xFF2B2E22.toInt()
                }
                // Foreground subject silhouette standing in center columns 6..9 across sky & ground
                if (x in 6..9 && y >= 3) {
                    bgMask[idx] = 0f
                }
            }
        }

        val sky = MaskProcessor.buildSkyMask(pixels, w, h, bgMask)
        assertEquals(w * h, sky.size)
        // Upper sky corners are active
        assertTrue(sky[0] > 0.5f)
        assertTrue(sky[2 * w + 14] > 0.5f)
        // Foreground subject silhouette in the sky is carved out
        assertEquals(0f, sky[5 * w + 7], 1e-4f)
        // Isolated lower puddle is NOT connected to top sky border
        assertEquals(0f, sky[13 * w + 12], 1e-4f)
    }

    @Test
    fun featherAndInvertSmoothsEdgesAndFlipsValues() {
        val w = 12
        val h = 12
        val raw = FloatArray(w * h) { idx -> if (idx / w < 6) 1f else 0f }

        val sharp = MaskProcessor.applyFeatherAndInvert(raw, w, h, featherRadius = 0f, invert = false)
        assertEquals(255, sharp[0].toInt() and 0xFF)
        assertEquals(0, sharp[11 * w].toInt() and 0xFF)

        val inverted = MaskProcessor.applyFeatherAndInvert(raw, w, h, featherRadius = 0f, invert = true)
        assertEquals(0, inverted[0].toInt() and 0xFF)
        assertEquals(255, inverted[11 * w].toInt() and 0xFF)

        val feathered = MaskProcessor.applyFeatherAndInvert(raw, w, h, featherRadius = 0.8f, invert = false)
        val boundaryAlpha = feathered[6 * w].toInt() and 0xFF
        assertTrue("Expected softened edge at boundary, got $boundaryAlpha", boundaryAlpha in 20..235)
    }

    @Test
    fun contrastAnchorWeightProviderKeepsAutoSwirlsInsideMask() {
        val w = 20
        val h = 20
        val pixels = IntArray(w * h)
        val alpha = ByteArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                val inSky = y < 9
                alpha[idx] = if (inSky) 255.toByte() else 0
                // Add high-contrast clouds in upper region
                pixels[idx] = if (inSky && (x + y) % 2 == 0) 0xFFFFFFFF.toInt() else 0xFF4477AA.toInt()
            }
        }
        val mask = MaskData(w, h, alpha)
        val provider = MaskProcessor.buildContrastAnchorWeightProvider(mask, pixels, w, h)
        val anchors = SwirlAnchorGenerator.generate(
            seed = 77,
            count = 5,
            margin = 0.08f,
            weightProvider = provider,
        )
        assertEquals(5, anchors.size)
        assertTrue(
            "All anchors should stay in upper masked region (cy < 0.45)",
            anchors.all { it.cy < 0.45f },
        )
    }

    @Test
    fun saliencyForegroundAndBackgroundMasksSeparateBuildingFromSkyBackdrop() {
        val w = 32
        val h = 32
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                val isBuilding = x in 10..21 && y >= 9
                pixels[idx] = when {
                    isBuilding && (x + y) % 2 == 0 -> 0xFF1F2429.toInt()
                    isBuilding -> 0xFF3A444D.toInt()
                    else -> 0xFF8EC5F5.toInt() // Bright sky backdrop on outer/top region
                }
            }
        }

        val sky = MaskProcessor.buildSkyMask(pixels, w, h, backgroundMask = null)
        val subject = MaskProcessor.buildBorderContrastSaliencyMask(pixels, w, h, sky)
        val foreground = MaskProcessor.buildForegroundMask(pixels, w, h, subject, sky)
        val background = MaskProcessor.buildBackgroundMask(subject, foreground, sky)

        val buildingIdx = 18 * w + 16
        val upperSkyIdx = 3 * w + 4

        assertTrue("Expected building center subject score > 0.5, got ${subject[buildingIdx]}", subject[buildingIdx] > 0.5f)
        assertTrue("Expected upper sky score < 0.25 in subject, got ${subject[upperSkyIdx]}", subject[upperSkyIdx] < 0.25f)
        assertTrue("Expected foreground > 0.5 on building, got ${foreground[buildingIdx]}", foreground[buildingIdx] > 0.5f)
        assertTrue("Expected background to exclude building (< 0.35), got ${background[buildingIdx]}", background[buildingIdx] < 0.35f)
        assertTrue("Expected background to include upper sky (> 0.65), got ${background[upperSkyIdx]}", background[upperSkyIdx] > 0.65f)
    }
}
