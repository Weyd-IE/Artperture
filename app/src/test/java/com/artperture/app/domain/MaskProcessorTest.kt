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

    @Test
    fun slidingWindowBoxBlurMatchesNaiveReference() {
        val w = 17
        val h = 13
        val input = FloatArray(w * h) { i -> ((i * 37) % 100) / 100f }

        for (radius in listOf(1, 3, 9)) {
            val actual = MaskProcessor.boxBlurFloat(input, w, h, radius)
            val expectedHoriz = FloatArray(w * h)
            for (y in 0 until h) {
                for (x in 0 until w) {
                    val x0 = (x - radius).coerceAtLeast(0)
                    val x1 = (x + radius).coerceAtMost(w - 1)
                    var sum = 0f
                    for (xx in x0..x1) sum += input[y * w + xx]
                    expectedHoriz[y * w + x] = sum / (x1 - x0 + 1)
                }
            }
            val expected = FloatArray(w * h)
            for (y in 0 until h) {
                val y0 = (y - radius).coerceAtLeast(0)
                val y1 = (y + radius).coerceAtMost(h - 1)
                for (x in 0 until w) {
                    var sum = 0f
                    for (yy in y0..y1) sum += expectedHoriz[yy * w + x]
                    expected[y * w + x] = sum / (y1 - y0 + 1)
                }
            }
            for (i in input.indices) {
                assertEquals("Mismatch at r=$radius idx=$i", expected[i], actual[i], 1e-4f)
            }
        }
    }

    @Test
    fun separableMorphOpsMatch2DReference() {
        val w = 14
        val h = 12
        val input = FloatArray(w * h) { i -> ((i * 53 + 11) % 97) / 97f }
        val r = 2

        val eroded = MaskProcessor.morphErode(input, w, h, r)
        val dilated = MaskProcessor.morphDilate(input, w, h, r)

        for (y in 0 until h) {
            for (x in 0 until w) {
                var minV = Float.POSITIVE_INFINITY
                var maxV = Float.NEGATIVE_INFINITY
                for (yy in (y - r).coerceAtLeast(0)..(y + r).coerceAtMost(h - 1)) {
                    for (xx in (x - r).coerceAtLeast(0)..(x + r).coerceAtMost(w - 1)) {
                        val v = input[yy * w + xx]
                        if (v < minV) minV = v
                        if (v > maxV) maxV = v
                    }
                }
                val idx = y * w + x
                assertEquals(minV, eroded[idx], 1e-5f)
                assertEquals(maxV, dilated[idx], 1e-5f)
            }
        }
    }

    @Test
    fun guidedFilterSnapsBlurryMaskOntoSharpLuminanceEdge() {
        val w = 32
        val h = 16
        // Sharp vertical edge at x = 16: left dark (0.1), right bright (0.9)
        val guideLuma = FloatArray(w * h) { i -> if (i % w < 16) 0.1f else 0.9f }
        // Coarse/blurry mask shifted slightly past the edge
        val coarseMask = FloatArray(w * h) { i ->
            val x = i % w
            when {
                x < 14 -> 1f
                x < 19 -> 0.5f
                else -> 0f
            }
        }

        val refined = MaskProcessor.guidedFilterMask(coarseMask, guideLuma, w, h, radius = 4, eps = 0.005f)
        val plainBlurred = MaskProcessor.boxBlurFloat(coarseMask, w, h, radius = 4)
        val guidedDrop = refined[8 * w + 15] - refined[8 * w + 16]
        val plainDrop = plainBlurred[8 * w + 15] - plainBlurred[8 * w + 16]
        assertTrue(
            "Expected guided filter to snap edge much sharper than box blur: guidedDrop=$guidedDrop plainDrop=$plainDrop",
            guidedDrop > 0.35f && guidedDrop > plainDrop * 2.5f,
        )
    }

    @Test
    fun skyMaskFollowsSmoothSunsetGradientAndStopsAtDarkHorizon() {
        val w = 24
        val h = 24
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            val t = (y / 13f).coerceIn(0f, 1f)
            // Smooth blue-to-warm-peach sunset sky in rows 0..13, dark landscape in rows 14..23
            val r = (90 + (155 * t)).toInt().coerceIn(0, 255)
            val g = (145 + (35 * t)).toInt().coerceIn(0, 255)
            val b = (230 - (115 * t)).toInt().coerceIn(0, 255)
            val skyColor = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            for (x in 0 until w) {
                pixels[y * w + x] = if (y <= 13) skyColor else 0xFF1A1E18.toInt()
            }
        }

        val sky = MaskProcessor.buildSkyMask(pixels, w, h, backgroundMask = null)
        assertTrue("Top blue sky should be active", sky[1 * w + 12] > 0.7f)
        assertTrue("Warm sunset horizon row should stay connected", sky[12 * w + 12] > 0.35f)
        assertTrue("Dark ground below horizon should be excluded", sky[18 * w + 12] < 0.1f)
    }

    @Test
    fun removeSmallIslandsStripsStraySpecksButKeepsMainSubject() {
        val w = 32
        val h = 32
        val mask = FloatArray(w * h)
        // Main subject: 10x10 block (100 px ~ 9.7% of image)
        for (y in 10 until 20) {
            for (x in 10 until 20) {
                mask[y * w + x] = 0.9f
            }
        }
        // Stray 2x2 speck (4 px < 1%)
        mask[2 * w + 2] = 0.85f
        mask[2 * w + 3] = 0.85f
        mask[3 * w + 2] = 0.85f
        mask[3 * w + 3] = 0.85f

        val cleaned = MaskProcessor.removeSmallIslands(mask, w, h, activeThreshold = 0.45f, minAreaFraction = 0.01f)
        assertEquals(0.9f, cleaned[15 * w + 15], 1e-4f)
        assertEquals(0f, cleaned[2 * w + 2], 1e-4f)
        assertEquals(0f, cleaned[3 * w + 3], 1e-4f)
    }
}
