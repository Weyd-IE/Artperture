package com.artperture.app.model

import com.artperture.app.domain.PresetCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtPresetSerializationTest {

    @Test
    fun roundTripAllCatalogPresetsAndStylesPreserveDefaultColors() {
        assertEquals(11, PresetCatalog.styles.size)
        for (style in PresetCatalog.styles) {
            assertTrue("Missing presets for style ${style.id}", PresetCatalog.presetsForStyle(style.id).isNotEmpty())
        }
        for (preset in PresetCatalog.presets) {
            val encoded = ArtPresetCodec.encode(preset)
            val decoded = ArtPresetCodec.decode(encoded)
            assertEquals(preset, decoded)
            assertEquals(ArtPreset.CURRENT_SCHEMA_VERSION, decoded.schemaVersion)

            // Every non-LUT style preset must preserve original image colors by default
            if (preset.styleId != PresetCatalog.STYLE_LUT_GRADE) {
                assertFalse(
                    "Preset ${preset.id} unexpectedly modifies original colors by default",
                    preset.effects.any { it is LutGradeConfig },
                )
                preset.effects.filterIsInstance<FauvismConfig>().forEach { f ->
                    assertEquals(0f, f.colorWildness, 1e-4f)
                    assertEquals(0f, f.hueShiftDeg, 1e-4f)
                }
                preset.effects.filterIsInstance<PaperCut3DConfig>().forEach { p ->
                    assertEquals(PaperCutPalette.PHOTO_MATTE, p.palette)
                    assertEquals(PaperCutFrame.NONE, p.frame)
                }
                preset.effects.filterIsInstance<ConstructivismConfig>().forEach { c ->
                    assertEquals(ConstructivismColorMode.PHOTO_STRONGEST, c.colorMode)
                }
            }
        }
    }

    @Test
    fun roundTripAllEffectSubtypesAndModes() {
        val allEffects = ArtPreset(
            id = "all_ten",
            name = "Full Catalog Stack",
            styleId = PresetCatalog.STYLE_POST_IMPRESSIONISM,
            effects = listOf(
                VortexSwirlConfig(anchors = listOf(SwirlAnchor(0.3f, 0.4f, 0.2f, 2.0f))),
                ConstructivismConfig(mode = ConstructivismMode.LOW_POLY, colorMode = ConstructivismColorMode.RODCHENKO),
                KuwaharaConfig(brushRadius = 5.5f, eccentricity = 0.85f, paintTexture = 0.7f),
                PaperCut3DConfig(
                    palette = PaperCutPalette.MOONLIT_TEAL,
                    frame = PaperCutFrame.CIRCLE,
                    layers = PaperCutLayer.defaultLayers(5),
                ),
                CubismConfig(palette = CubismPalette.ANALYTICAL_OCHRE),
                FauvismConfig(brushScale = 0.65f, colorWildness = 0.85f),
                PointillismConfig(dotSize = 0.014f),
                ShatteredGlassConfig(mode = ShatteredGlassMode.FLAT, shardDensity = 14f, seed = 99),
                StainedGlassConfig(cellSize = 0.05f),
                LutGradeConfig(lutId = LutGradeConfig.BUILTIN_LUT_STARRY),
            ),
            mask = MaskConfig(mode = MaskMode.SKY_ONLY, featherRadius = 0.25f, invert = true),
        )

        val json = ArtPresetCodec.encode(allEffects)
        listOf(
            "vortex_swirl",
            "constructivism",
            "kuwahara",
            "paper_cut_3d",
            "cubism",
            "fauvism",
            "pointillism",
            "shattered_glass",
            "stained_glass",
            "lut_grade",
        ).forEach { discriminator ->
            assertTrue("Missing discriminator $discriminator", json.contains("\"type\": \"$discriminator\""))
        }

        val decoded = ArtPresetCodec.decode(json)
        assertEquals(allEffects, decoded)
    }

    @Test
    fun legacyM2PresetsDeserializeSafelyWithNewDefaults() {
        val legacyJson = """
            {
              "id": "legacy_plus",
              "name": "Legacy M2 Preset",
              "styleId": "shattered_glass",
              "schemaVersion": 1,
              "effects": [
                {
                  "type": "shattered_glass",
                  "shardDensity": 12.0,
                  "shiftStrength": 0.45,
                  "crackHighlight": 0.65
                }
              ]
            }
        """.trimIndent()

        val decoded = ArtPresetCodec.decode(legacyJson)
        val cfg = decoded.effects.single() as ShatteredGlassConfig
        assertEquals(ShatteredGlassMode.RADIAL, cfg.mode)
        assertEquals(17, cfg.seed)
        assertTrue(cfg.enabled)
    }
}
