package com.artperture.app.model

import com.artperture.app.domain.PresetCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtPresetSerializationTest {

    @Test
    fun roundTripAllCatalogPresetsAndStylesPreserveDefaultColors() {
        assertEquals(34, PresetCatalog.styles.size)
        for (style in PresetCatalog.styles) {
            assertTrue("Missing presets for style ${style.id}", PresetCatalog.presetsForStyle(style.id).isNotEmpty())
        }
        for (preset in PresetCatalog.presets) {
            val encoded = ArtPresetCodec.encode(preset)
            val decoded = ArtPresetCodec.decode(encoded)
            assertEquals(preset, decoded)
            assertEquals(ArtPreset.CURRENT_SCHEMA_VERSION, decoded.schemaVersion)

            // Every non-LUT, non-monochrome-Manga style preset must preserve original image colors by default
            if (preset.styleId != PresetCatalog.STYLE_LUT_GRADE) {
                assertFalse(
                    "Preset ${preset.id} unexpectedly modifies original colors by default",
                    preset.effects.any { it is LutGradeConfig },
                )
                preset.effects.filterIsInstance<FauvismConfig>().forEach { f ->
                    assertEquals(0f, f.colorWildness, 1e-4f)
                    assertEquals(0f, f.hueShiftDeg, 1e-4f)
                }
                preset.effects.filterIsInstance<ConstructivismConfig>().forEach { c ->
                    assertEquals(ConstructivismColorMode.PHOTO_STRONGEST, c.colorMode)
                }
                preset.effects.filterIsInstance<CubismConfig>().forEach { c ->
                    assertEquals(CubismPalette.PHOTO_SYNTHETIC, c.palette)
                }
                preset.effects.filterIsInstance<FrozenWindowConfig>().forEach { fw ->
                    assertEquals(0f, fw.iceTint, 1e-4f)
                }
                preset.effects.filterIsInstance<AsciiMatrixConfig>().forEach { asc ->
                    assertEquals(AsciiColorMode.ORIGINAL_COLOR, asc.colorMode)
                }
                preset.effects.filterIsInstance<InteractiveTilesConfig>().forEach { itc ->
                    assertTrue(itc.tiles.isEmpty())
                }
            }
        }
    }

    @Test
    fun roundTripAllEffectSubtypesAndModes() {
        val allEffects = ArtPreset(
            id = "all_twelve",
            name = "Full Catalog Stack",
            styleId = PresetCatalog.STYLE_POST_IMPRESSIONISM,
            effects = listOf(
                VortexSwirlConfig(anchors = listOf(SwirlAnchor(0.3f, 0.4f, 0.2f, 2.0f))),
                ClothWarpConfig(
                    mode = ClothWarpMode.RADIAL,
                    layerOrder = ClothWarpLayerOrder.UNDER_UNMASKED,
                    points = listOf(
                        ClothWarpPoint(0.35f, 0.60f, 0.70f, 0.30f, radiusScale = 1.2f, strengthScale = 0.9f),
                        ClothWarpPoint(0.75f, 0.25f, 0.50f, 0.20f, radiusScale = 0.8f, strengthScale = 1.1f),
                    ),
                    pullStrength = 0.8f,
                    radialTwist = 0.45f,
                ),
                BlockyReliefConfig(heightMode = BlockHeightMode.RANDOM_TILES, gridDensity = 14f, elevation = 0.75f, seed = 88),
                ConstructivismConfig(mode = ConstructivismMode.LOW_POLY, colorMode = ConstructivismColorMode.RODCHENKO),
                KuwaharaConfig(brushRadius = 5.5f, eccentricity = 0.85f, paintTexture = 0.7f),
                CubismConfig(mode = CubismMode.HARD_EDGE, palette = CubismPalette.ANALYTICAL_OCHRE, planeShading = 0.7f, brushTexture = 0.5f),
                MangaConfig(colorMode = MangaColorMode.COLOR_MANGA, speedLines = 0.45f),
                FauvismConfig(brushScale = 0.65f, colorWildness = 0.85f),
                PointillismConfig(dotSize = 0.014f),
                ShatteredGlassConfig(
                    mode = ShatteredGlassMode.RADIAL,
                    shardDensity = 14f,
                    seed = 99,
                    impactPoints = listOf(ShatterImpactPoint(0.4f, 0.4f), ShatterImpactPoint(0.7f, 0.6f)),
                    gapSpread = 0.55f,
                ),
                StainedGlassConfig(cellSize = 0.05f),
                LutGradeConfig(lutId = LutGradeConfig.BUILTIN_LUT_STARRY),
                SandevistanConfig(trailCount = 9),
                CyberpsychosisConfig(echoCount = 5),
                SpatialSlashConfig(
                    slashes = listOf(SlashLine(0.1f, 0.8f, 0.9f, 0.2f)),
                    tearOpen = 0.45f,
                    seamColorArgb = 0xFFD91E2AL,
                ),
                SingularityConfig(anchors = listOf(SingularityAnchor(0.5f, 0.5f, 0.3f, 1.2f))),
                PortalRippleConfig(shapeMode = PortalShapeMode.MASK_REGION),
                MirrorDimensionConfig(mode = MirrorDimensionMode.KALEIDOSCOPE, foldCount = 8f),
                ImpactFramesConfig(speedLines = 0.8f),
                JoJoStyleConfig(palette = JoJoPalette.ORIGINAL),
                CelAnime90sConfig(halationGlow = 0.7f),
                MobAuraConfig(prismaticAura = true),
                PhantomThiefConfig(accentColorArgb = 0xFFD91E2AL),
                Ps1RetroConfig(pixelResolution = 240f),
                CelComicConfig(hatchShadows = 0.65f),
                SpiderVerseConfig(cmykOffset = 0.7f),
                ArcanePaintConfig(tealOrangeGrade = 0f),
                SlitScanConfig(
                    mode = SlitScanMode.TIME_SLICE,
                    direction = SlitScanDirection.CUSTOM,
                    angleDeg = 35f,
                    extrudeSide = SlitExtrudeSide.BOTH_SIDES,
                ),
                RainWindowConfig(density = 0.7f, flowPhase = 12.5f, animatePreview = true, seed = 44),
                FrozenWindowConfig(frostDensity = 0.8f, edgeCreep = 0.7f, iceTint = 0.25f, seed = 77),
                AsciiMatrixConfig(
                    charset = AsciiCharset.CUSTOM,
                    customChars = " .:-=+*#%@",
                    autoSortCustom = true,
                    colorMode = AsciiColorMode.CUSTOM_TINT,
                    glyphColorArgb = 0xFF38BDF8L,
                ),
                InteractiveTilesConfig(
                    columns = 10,
                    rows = 8,
                    proportionMode = TileProportionMode.CUSTOM_GRID,
                    recentColorsArgb = listOf(0xFFFFFFFFL, 0xFFA855F7L),
                    tiles = mapOf(
                        "2,3" to TileCellState(
                            treatment = TileTreatment.FLAT_COLOR,
                            flatColorArgb = 0xFFA855F7L,
                        ),
                        "4,1" to TileCellState(
                            treatment = TileTreatment.FILTER,
                            filterKind = TileFilterKind.COOL_MINT,
                            filterStrength = 0.85f,
                        ),
                    ),
                ),
            ),
            mask = MaskConfig(
                mode = MaskMode.SUBJECT_ONLY,
                featherRadius = 0.25f,
                invert = true,
                overlayColor = MaskOverlayColor.CYAN,
            ),
        )

        val json = ArtPresetCodec.encode(allEffects)
        listOf(
            "vortex_swirl",
            "cloth_warp",
            "blocky_relief",
            "constructivism",
            "kuwahara",
            "cubism",
            "manga",
            "fauvism",
            "pointillism",
            "shattered_glass",
            "stained_glass",
            "lut_grade",
            "sandevistan",
            "cyberpsychosis",
            "spatial_slash",
            "singularity",
            "portal_ripple",
            "mirror_dimension",
            "impact_frames",
            "jojo_style",
            "cel_anime_90s",
            "mob_aura",
            "phantom_thief",
            "ps1_retro",
            "cel_comic",
            "spiderverse",
            "arcane_paint",
            "slit_scan",
            "rain_window",
            "frozen_window",
            "ascii_matrix",
            "interactive_tiles",
        ).forEach { discriminator ->
            assertTrue("Missing discriminator $discriminator", json.contains("\"type\": \"$discriminator\""))
        }

        val decoded = ArtPresetCodec.decode(json)
        assertEquals(allEffects, decoded)
    }

    @Test
    fun legacyM2PresetsDeserializeSafely() {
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
                },
                {
                  "type": "cloth_warp",
                  "grabX": 0.3,
                  "grabY": 0.6,
                  "pullX": 0.7,
                  "pullY": 0.3,
                  "pullStrength": 0.75
                }
              ]
            }
        """.trimIndent()

        val decoded = ArtPresetCodec.decode(legacyJson)
        val cfg = decoded.effects[0] as ShatteredGlassConfig
        assertEquals(ShatteredGlassMode.RADIAL, cfg.mode)
        assertEquals(17, cfg.seed)
        assertTrue(cfg.enabled)

        val cloth = decoded.effects[1] as ClothWarpConfig
        assertEquals(ClothWarpMode.PULL_SWATH, cloth.mode)
        assertEquals(ClothWarpLayerOrder.OVER_UNMASKED, cloth.layerOrder)
        assertEquals(1, cloth.points.size)
    }
}
