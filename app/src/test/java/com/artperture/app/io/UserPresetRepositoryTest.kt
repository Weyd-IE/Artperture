package com.artperture.app.io

import com.artperture.app.domain.PresetCatalog
import com.artperture.app.model.ArtPreset
import com.artperture.app.model.CubismConfig
import com.artperture.app.model.CubismPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
