package com.artperture.app.io

import com.artperture.app.domain.BuiltInLuts
import com.artperture.app.model.LutGradeConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CubeLutParserTest {

    @Test
    fun parsesValid2x2x2CubeWithCommentsTitleAndDomain() {
        val cube = """
            # Test LUT
            TITLE "Warm Shift"
            DOMAIN_MIN 0.0 0.0 0.0
            DOMAIN_MAX 2.0 2.0 2.0
            LUT_3D_SIZE 2

            0.0 0.0 0.0
            2.0 0.0 0.0
            0.0 2.0 0.0
            2.0 2.0 0.0
            0.0 0.0 2.0
            2.0 0.0 2.0
            0.0 2.0 2.0
            2.0 2.0 2.0
        """.trimIndent()

        val parsed = CubeLutParser.parse(cube)
        assertEquals("Warm Shift", parsed.title)
        assertEquals(2, parsed.size)
        assertEquals(2 * 2 * 2 * 3, parsed.rgbData.size)
        assertEquals(0f, parsed.rgbData[0], 1e-5f)
        assertEquals(1f, parsed.rgbData[3], 1e-5f)
        assertEquals(1f, parsed.rgbData[parsed.rgbData.lastIndex], 1e-5f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsIncorrectEntryCount() {
        val badCube = """
            LUT_3D_SIZE 2
            0.0 0.0 0.0
            1.0 1.0 1.0
        """.trimIndent()
        CubeLutParser.parse(badCube)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOutOfRangeLutSize() {
        CubeLutParser.parse("LUT_3D_SIZE 1\n0.0 0.0 0.0")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNaNEntries() {
        val badCube = """
            LUT_3D_SIZE 2
            NaN 0.0 0.0
            1.0 0.0 0.0
            0.0 1.0 0.0
            1.0 1.0 0.0
            0.0 0.0 1.0
            1.0 0.0 1.0
            0.0 1.0 1.0
            1.0 1.0 1.0
        """.trimIndent()
        CubeLutParser.parse(badCube)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvertedDomainRange() {
        val badCube = """
            DOMAIN_MIN 1.0 0.0 0.0
            DOMAIN_MAX 0.5 1.0 1.0
            LUT_3D_SIZE 2
            0.0 0.0 0.0
            1.0 0.0 0.0
            0.0 1.0 0.0
            1.0 1.0 0.0
            0.0 0.0 1.0
            1.0 0.0 1.0
            0.0 1.0 1.0
            1.0 1.0 1.0
        """.trimIndent()
        CubeLutParser.parse(badCube)
    }

    @Test
    fun builtInLutsHaveValidSizeAndNormalizedValues() {
        listOf(
            LutGradeConfig.BUILTIN_LUT_STARRY,
            LutGradeConfig.BUILTIN_LUT_SUNSET,
            LutGradeConfig.BUILTIN_LUT_CHIAROSCURO,
        ).forEach { id ->
            val lut = BuiltInLuts.get(id)
            assertEquals(BuiltInLuts.LUT_SIZE, lut.size)
            assertEquals(BuiltInLuts.LUT_SIZE * BuiltInLuts.LUT_SIZE * BuiltInLuts.LUT_SIZE * 3, lut.rgbData.size)
            assertTrue(lut.rgbData.all { it in 0f..1f })
        }
    }
}
