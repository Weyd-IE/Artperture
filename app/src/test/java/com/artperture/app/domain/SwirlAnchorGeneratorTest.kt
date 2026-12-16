package com.artperture.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SwirlAnchorGeneratorTest {

    @Test
    fun sameSeedAndCountProduceIdenticalAnchors() {
        val a = SwirlAnchorGenerator.generate(seed = 42, count = 6)
        val b = SwirlAnchorGenerator.generate(seed = 42, count = 6)
        assertEquals(a, b)
        assertEquals(6, a.size)
    }

    @Test
    fun differentSeedsProduceDistinctLayouts() {
        val a = SwirlAnchorGenerator.generate(seed = 42, count = 5)
        val b = SwirlAnchorGenerator.generate(seed = 99, count = 5)
        assertNotEquals(a, b)
    }

    @Test
    fun anchorsStayWithinMarginBoundsAndClampCount() {
        val empty = SwirlAnchorGenerator.generate(seed = 1, count = -5)
        assertTrue(empty.isEmpty())

        val capped = SwirlAnchorGenerator.generate(seed = 7, count = 50, margin = 0.15f)
        assertEquals(SwirlAnchorGenerator.MAX_SWIRLS, capped.size)
        capped.forEachIndexed { index, anchor ->
            assertTrue("cx out of bounds: ${anchor.cx}", anchor.cx in 0.15f..0.85f)
            assertTrue("cy out of bounds: ${anchor.cy}", anchor.cy in 0.15f..0.85f)
            if (index % 2 == 0) {
                assertTrue("Expected positive CCW strength at even index", anchor.strength > 0f)
            } else {
                assertTrue("Expected negative CW strength at odd index", anchor.strength < 0f)
            }
        }
    }

    @Test
    fun weightProviderBiasesAnchorsIntoActiveRegion() {
        // Simulate Milestone 3 sky mask covering only the upper 45% of the frame (v < 0.45)
        val upperSkyMask = AnchorWeightProvider { _, v -> if (v < 0.45f) 1f else 0f }
        val anchors = SwirlAnchorGenerator.generate(
            seed = 123,
            count = 5,
            margin = 0.08f,
            weightProvider = upperSkyMask,
        )
        assertEquals(5, anchors.size)
        assertTrue(
            "All anchors should fall inside non-zero weight region (cy < 0.45)",
            anchors.all { it.cy < 0.45f },
        )
    }
}
