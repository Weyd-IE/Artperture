package com.artperture.app.io

import com.artperture.app.domain.PresetCatalog
import com.artperture.app.model.ArtPreset
import com.artperture.app.model.ArtPresetCodec
import com.artperture.app.model.ClothWarpConfig
import com.artperture.app.model.CubismConfig
import com.artperture.app.model.CubismPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UserPresetRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun saveListAndDeleteRoundTripsPresets() {
        val repo = UserPresetRepository(tempFolder.newFolder("presets"))
        assertTrue(repo.listPresets().isEmpty())

        val preset = ArtPreset(
            id = "user/test:1",
            name = "My Cubism",
            styleId = PresetCatalog.STYLE_CUBISM,
            effects = listOf(CubismConfig(palette = CubismPalette.ANALYTICAL_OCHRE, facetSize = 0.06f)),
        )
        repo.savePreset(preset)

        val loaded = repo.listPresets()
        assertEquals(1, loaded.size)
        assertEquals(preset, loaded.single())

        assertTrue(repo.deletePreset("user/test:1"))
        assertFalse(repo.deletePreset("user/test:1"))
        assertTrue(repo.listPresets().isEmpty())
    }

    @Test
    fun sanitizedIdsDoNotCollide() {
        assertNotEquals(
            UserPresetRepository.presetFileName("user/a:1"),
            UserPresetRepository.presetFileName("user_a_1"),
        )
    }

    @Test
    fun decodesLegacyM2ClothWarpSinglePointPreset() {
        val legacyJson = """
            {
              "id": "legacy_cloth",
              "name": "Legacy Swath",
              "styleId": "cloth_warp",
              "effects": [
                {
                  "type": "cloth_warp",
                  "grabX": 0.25,
                  "grabY": 0.75,
                  "pullX": 0.80,
                  "pullY": 0.20,
                  "pullStrength": 0.85
                }
              ]
            }
        """.trimIndent()
        val decoded = ArtPresetCodec.decode(legacyJson)
        val cloth = decoded.effects.single() as ClothWarpConfig
        assertEquals(1, cloth.points.size)
        assertEquals(0.25f, cloth.points[0].grabX, 1e-5f)
        assertEquals(0.75f, cloth.points[0].grabY, 1e-5f)
        assertEquals(0.80f, cloth.points[0].pullX, 1e-5f)
        assertEquals(0.20f, cloth.points[0].pullY, 1e-5f)
    }
}
