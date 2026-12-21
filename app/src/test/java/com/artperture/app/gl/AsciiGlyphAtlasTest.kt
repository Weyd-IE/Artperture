package com.artperture.app.gl

import com.artperture.app.model.AsciiCharset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AsciiGlyphAtlasTest {

    @Test
    fun resolveCharactersDeduplicatesAndFallsBackOnInvalidCustomInput() {
        val deduped = AsciiGlyphAtlas.resolveCharacters(AsciiCharset.CUSTOM, " ..@@##\n\t")
        assertEquals(listOf(' ', '.', '@', '#'), deduped)

        val emptyFallback = AsciiGlyphAtlas.resolveCharacters(AsciiCharset.CUSTOM, "")
        assertEquals(AsciiGlyphAtlas.CHARS_STANDARD_16.toList(), emptyFallback)

        val whitespaceFallback = AsciiGlyphAtlas.resolveCharacters(AsciiCharset.CUSTOM, "   \n\t ")
        assertEquals(AsciiGlyphAtlas.CHARS_STANDARD_16.toList(), whitespaceFallback)

        val singleCharFallback = AsciiGlyphAtlas.resolveCharacters(AsciiCharset.CUSTOM, "A")
        assertEquals(AsciiGlyphAtlas.CHARS_STANDARD_16.toList(), singleCharFallback)
    }

    @Test
    fun resolveCharactersCapsAtMaxGlyphs() {
        val longUnique = (32..126).map { it.toChar() }.joinToString("")
        val resolved = AsciiGlyphAtlas.resolveCharacters(AsciiCharset.CUSTOM, longUnique)
        assertEquals(AsciiGlyphAtlas.MAX_GLYPHS, resolved.size)
    }

    @Test
    fun sortByInkDensityOrdersLightToDarkAndPreservesTieOrder() {
        val sorted = AsciiGlyphAtlas.sortByInkDensity(
            chars = listOf('@', ' ', '.'),
            measureInk = AsciiGlyphAtlas::estimateInkDensity,
        )
        assertEquals(listOf(' ', '.', '@'), sorted)

        val blocksSorted = AsciiGlyphAtlas.sortByInkDensity(
            chars = listOf('█', '▒', ' ', '▓', '░'),
            measureInk = AsciiGlyphAtlas::estimateInkDensity,
        )
        assertEquals(listOf(' ', '░', '▒', '▓', '█'), blocksSorted)
    }

    @Test
    fun atlasUvRectStaysStrictlyWithinUnitBounds() {
        val first = AsciiGlyphAtlas.atlasUvRect(0)
        assertEquals(0f, first[0], 1e-5f)
        assertEquals(0f, first[1], 1e-5f)
        assertEquals(0.125f, first[2], 1e-5f)
        assertEquals(0.125f, first[3], 1e-5f)

        val last = AsciiGlyphAtlas.atlasUvRect(63)
        assertEquals(0.875f, last[0], 1e-5f)
        assertEquals(0.875f, last[1], 1e-5f)
        assertEquals(1f, last[2], 1e-5f)
        assertEquals(1f, last[3], 1e-5f)

        val clampedNeg = AsciiGlyphAtlas.atlasUvRect(-10)
        assertEquals(0f, clampedNeg[0], 1e-5f)
        assertTrue(clampedNeg[2] <= 1f && clampedNeg[3] <= 1f)
    }
}
