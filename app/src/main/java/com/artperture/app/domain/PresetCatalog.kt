package com.artperture.app.domain

import com.artperture.app.model.ArcanePaintConfig
import com.artperture.app.model.ArtPreset
import com.artperture.app.model.AsciiCharset
import com.artperture.app.model.AsciiColorMode
import com.artperture.app.model.AsciiMatrixConfig
import com.artperture.app.model.BlockHeightMode
import com.artperture.app.model.BlockyReliefConfig
import com.artperture.app.model.CelAnime90sConfig
import com.artperture.app.model.CelComicConfig
import com.artperture.app.model.ClothWarpConfig
import com.artperture.app.model.ClothWarpLayerOrder
import com.artperture.app.model.ClothWarpMode
import com.artperture.app.model.ClothWarpPoint
import com.artperture.app.model.ConstructivismColorMode
import com.artperture.app.model.ConstructivismConfig
import com.artperture.app.model.ConstructivismMode
import com.artperture.app.model.CubismConfig
import com.artperture.app.model.CubismMode
import com.artperture.app.model.CubismPalette
import com.artperture.app.model.CyberpsychosisConfig
import com.artperture.app.model.CyberpsychosisPalette
import com.artperture.app.model.EffectConfig
import com.artperture.app.model.FauvismConfig
import com.artperture.app.model.FrozenWindowConfig
import com.artperture.app.model.ImpactFrameStyle
import com.artperture.app.model.ImpactFramesConfig
import com.artperture.app.model.InteractiveTilesConfig
import com.artperture.app.model.JoJoPalette
import com.artperture.app.model.JoJoStyleConfig
import com.artperture.app.model.KuwaharaConfig
import com.artperture.app.model.LutGradeConfig
import com.artperture.app.model.MangaColorMode
import com.artperture.app.model.MangaConfig
import com.artperture.app.model.MirrorDimensionConfig
import com.artperture.app.model.MirrorDimensionMode
import com.artperture.app.model.MobAuraConfig
import com.artperture.app.model.PhantomThiefConfig
import com.artperture.app.model.PointillismConfig
import com.artperture.app.model.PortalRippleConfig
import com.artperture.app.model.PortalRippleMode
import com.artperture.app.model.PortalShapeMode
import com.artperture.app.model.Ps1RetroConfig
import com.artperture.app.model.RainWindowConfig
import com.artperture.app.model.SandevistanConfig
import com.artperture.app.model.SandevistanGradientPreset
import com.artperture.app.model.ShatterImpactPoint
import com.artperture.app.model.ShatteredGlassConfig
import com.artperture.app.model.ShatteredGlassMode
import com.artperture.app.model.SingularityAnchor
import com.artperture.app.model.SingularityConfig
import com.artperture.app.model.SlashLine
import com.artperture.app.model.SlitScanConfig
import com.artperture.app.model.SlitScanDirection
import com.artperture.app.model.SlitScanMode
import com.artperture.app.model.SpatialSlashConfig
import com.artperture.app.model.SpiderVerseConfig
import com.artperture.app.model.StainedGlassConfig
import com.artperture.app.model.TileProportionMode
import com.artperture.app.model.VortexSwirlConfig

enum class StyleCategory(val label: String) {
    DISTORTION("Distortion"),
    CYBER_VFX("Cyber & VFX"),
    ANIME_COMIC("Anime & Comic"),
    GEOMETRIC("Geometric"),
    PAINTERLY("Painterly"),
    COLOR("Color"),
}

data class StyleDescriptor(
    val id: String,
    val displayName: String,
    val category: StyleCategory,
)

object PresetCatalog {
    const val STYLE_VORTEX_SWIRL = "vortex_swirl"
    const val STYLE_POST_IMPRESSIONISM = "kuwahara"
    const val STYLE_CONSTRUCTIVISM = "constructivism"
    const val STYLE_LOW_POLY = "low_poly"
    const val STYLE_CUBISM = "cubism"
    const val STYLE_BLOCKY_RELIEF = "blocky_relief"
    const val STYLE_CLOTH_WARP = "cloth_warp"
    const val STYLE_MANGA = "manga"
    const val STYLE_FAUVISM = "fauvism"
    const val STYLE_POINTILLISM = "pointillism"
    const val STYLE_SHATTERED_GLASS = "shattered_glass"
    const val STYLE_STAINED_GLASS = "stained_glass"
    const val STYLE_LUT_GRADE = "lut_grade"
    const val STYLE_SANDEVISTAN = "sandevistan"
    const val STYLE_CYBERPSYCHOSIS = "cyberpsychosis"
    const val STYLE_SPATIAL_SLASH = "spatial_slash"
    const val STYLE_SINGULARITY = "singularity"
    const val STYLE_PORTAL_RIPPLE = "portal_ripple"
    const val STYLE_MIRROR_DIMENSION = "mirror_dimension"
    const val STYLE_MIRROR_KALEIDOSCOPE = "mirror_kaleidoscope"
    const val STYLE_IMPACT_FRAMES = "impact_frames"
    const val STYLE_JOJO = "jojo_style"
    const val STYLE_CEL_ANIME_90S = "cel_anime_90s"
    const val STYLE_MOB_AURA = "mob_aura"
    const val STYLE_PHANTOM_THIEF = "phantom_thief"
    const val STYLE_PS1_RETRO = "ps1_retro"
    const val STYLE_CEL_COMIC = "cel_comic"
    const val STYLE_SPIDERVERSE = "spiderverse"
    const val STYLE_ARCANE = "arcane_paint"
    const val STYLE_SLIT_SCAN = "slit_scan"
    const val STYLE_RAIN_WINDOW = "rain_window"
    const val STYLE_FROZEN_WINDOW = "frozen_window"
    const val STYLE_ASCII_MATRIX = "ascii_matrix"
    const val STYLE_INTERACTIVE_TILES = "interactive_tiles"

    val styles: List<StyleDescriptor> = listOf(
        StyleDescriptor(STYLE_VORTEX_SWIRL, "Sunset Swirls", StyleCategory.DISTORTION),
        StyleDescriptor(STYLE_CLOTH_WARP, "Cloth Warp", StyleCategory.DISTORTION),
        StyleDescriptor(STYLE_SHATTERED_GLASS, "Shattered Glass", StyleCategory.DISTORTION),
        StyleDescriptor(STYLE_SPATIAL_SLASH, "Spatial Slash", StyleCategory.DISTORTION),
        StyleDescriptor(STYLE_SINGULARITY, "Singularity", StyleCategory.DISTORTION),
        StyleDescriptor(STYLE_PORTAL_RIPPLE, "Portal Ripple", StyleCategory.DISTORTION),
        StyleDescriptor(STYLE_MIRROR_DIMENSION, "Mirror Dimension", StyleCategory.DISTORTION),
        StyleDescriptor(STYLE_MIRROR_KALEIDOSCOPE, "Mirror Kaleidoscope", StyleCategory.DISTORTION),
        StyleDescriptor(STYLE_SLIT_SCAN, "Slit-Scan", StyleCategory.DISTORTION),
        StyleDescriptor(STYLE_RAIN_WINDOW, "Rain Window", StyleCategory.DISTORTION),
        StyleDescriptor(STYLE_FROZEN_WINDOW, "Frozen Window", StyleCategory.DISTORTION),
        StyleDescriptor(STYLE_SANDEVISTAN, "Sandevistan", StyleCategory.CYBER_VFX),
        StyleDescriptor(STYLE_CYBERPSYCHOSIS, "Cyberpsychosis", StyleCategory.CYBER_VFX),
        StyleDescriptor(STYLE_PS1_RETRO, "PS1 Lo-Fi", StyleCategory.CYBER_VFX),
        StyleDescriptor(STYLE_ASCII_MATRIX, "ASCII Matrix", StyleCategory.CYBER_VFX),
        StyleDescriptor(STYLE_IMPACT_FRAMES, "Impact Frames", StyleCategory.ANIME_COMIC),
        StyleDescriptor(STYLE_JOJO, "Bizarre Style", StyleCategory.ANIME_COMIC),
        StyleDescriptor(STYLE_CEL_ANIME_90S, "90s Cel Anime", StyleCategory.ANIME_COMIC),
        StyleDescriptor(STYLE_MOB_AURA, "Psychic Aura", StyleCategory.ANIME_COMIC),
        StyleDescriptor(STYLE_PHANTOM_THIEF, "Phantom Thief", StyleCategory.ANIME_COMIC),
        StyleDescriptor(STYLE_CEL_COMIC, "Cel Comic", StyleCategory.ANIME_COMIC),
        StyleDescriptor(STYLE_SPIDERVERSE, "Halftone Print", StyleCategory.ANIME_COMIC),
        StyleDescriptor(STYLE_MANGA, "Manga", StyleCategory.ANIME_COMIC),
        StyleDescriptor(STYLE_ARCANE, "Hand-Painted 3D", StyleCategory.PAINTERLY),
        StyleDescriptor(STYLE_POST_IMPRESSIONISM, "Post-Impressionism", StyleCategory.PAINTERLY),
        StyleDescriptor(STYLE_FAUVISM, "Fauvism", StyleCategory.PAINTERLY),
        StyleDescriptor(STYLE_POINTILLISM, "Pointillism", StyleCategory.PAINTERLY),
        StyleDescriptor(STYLE_INTERACTIVE_TILES, "Interactive Tiles", StyleCategory.GEOMETRIC),
        StyleDescriptor(STYLE_BLOCKY_RELIEF, "Blocky Relief", StyleCategory.GEOMETRIC),
        StyleDescriptor(STYLE_CONSTRUCTIVISM, "Constructivism", StyleCategory.GEOMETRIC),
        StyleDescriptor(STYLE_LOW_POLY, "Low-Poly Facets", StyleCategory.GEOMETRIC),
        StyleDescriptor(STYLE_CUBISM, "Cubism", StyleCategory.GEOMETRIC),
        StyleDescriptor(STYLE_STAINED_GLASS, "Stained Glass", StyleCategory.GEOMETRIC),
        StyleDescriptor(STYLE_LUT_GRADE, "Color Grade", StyleCategory.COLOR),
    )

    val presets: List<ArtPreset> by lazy {
        listOf(
            // Sunset Swirls
            ArtPreset(
                id = "sunset_swirls_default",
                name = "Sunset Swirls",
                styleId = STYLE_VORTEX_SWIRL,
                effects = listOf(
                    VortexSwirlConfig(
                        radiusScale = 1.0f,
                        twistScale = 1.0f,
                        swirlCount = 5,
                        seed = 42,
                        anchors = SwirlAnchorGenerator.generate(seed = 42, count = 5),
                    )
                ),
            ),
            ArtPreset(
                id = "sunset_swirls_subtle",
                name = "Subtle Drift",
                styleId = STYLE_VORTEX_SWIRL,
                effects = listOf(
                    VortexSwirlConfig(
                        radiusScale = 1.25f,
                        twistScale = 0.55f,
                        swirlCount = 3,
                        seed = 17,
                        anchors = SwirlAnchorGenerator.generate(seed = 17, count = 3),
                        opacity = 0.85f,
                    )
                ),
            ),
            ArtPreset(
                id = "sunset_swirls_storm",
                name = "Vortex Storm",
                styleId = STYLE_VORTEX_SWIRL,
                effects = listOf(
                    VortexSwirlConfig(
                        radiusScale = 0.85f,
                        twistScale = 1.6f,
                        swirlCount = 9,
                        seed = 108,
                        anchors = SwirlAnchorGenerator.generate(seed = 108, count = 9),
                    )
                ),
            ),
            // Post-Impressionism (Original photo colors preserved by default; optional LUTs in Color tab)
            ArtPreset(
                id = "post_imp_impasto_swirl",
                name = "Impasto Swirl",
                styleId = STYLE_POST_IMPRESSIONISM,
                effects = listOf(
                    KuwaharaConfig(
                        brushRadius = 5.2f,
                        eccentricity = 0.82f,
                        sharpness = 8.5f,
                        flowSwirl = 0.42f,
                        paintTexture = 0.72f,
                    )
                ),
            ),
            ArtPreset(
                id = "post_imp_fine_oil",
                name = "Fine Oil Brush",
                styleId = STYLE_POST_IMPRESSIONISM,
                effects = listOf(
                    KuwaharaConfig(
                        brushRadius = 3.8f,
                        eccentricity = 0.72f,
                        sharpness = 9.0f,
                        flowSwirl = 0.12f,
                        paintTexture = 0.55f,
                    )
                ),
            ),
            ArtPreset(
                id = "post_imp_bold_dab",
                name = "Bold Van Gogh",
                styleId = STYLE_POST_IMPRESSIONISM,
                effects = listOf(
                    KuwaharaConfig(
                        brushRadius = 6.2f,
                        eccentricity = 0.90f,
                        sharpness = 10.0f,
                        flowSwirl = 0.65f,
                        paintTexture = 0.85f,
                    )
                ),
            ),
            // Fauvism (Broad painted forms with original colors preserved by default)
            ArtPreset(
                id = "fauvism_broad_brush",
                name = "Broad Brush",
                styleId = STYLE_FAUVISM,
                effects = listOf(
                    FauvismConfig(
                        brushScale = 0.58f,
                        simplification = 0.68f,
                        contourStrength = 0.35f,
                        canvasTexture = 0.30f,
                        colorWildness = 0f,
                        hueShiftDeg = 0f,
                    )
                ),
            ),
            ArtPreset(
                id = "fauvism_bold_planes",
                name = "Bold Planes",
                styleId = STYLE_FAUVISM,
                effects = listOf(
                    FauvismConfig(
                        brushScale = 0.78f,
                        simplification = 0.85f,
                        contourStrength = 0.50f,
                        canvasTexture = 0.38f,
                        colorWildness = 0f,
                        hueShiftDeg = 0f,
                    )
                ),
            ),
            // Shattered Glass (Radial + Flat modes)
            ArtPreset(
                id = "shattered_radial_impact",
                name = "Radial Impact",
                styleId = STYLE_SHATTERED_GLASS,
                effects = listOf(
                    ShatteredGlassConfig(
                        mode = ShatteredGlassMode.RADIAL,
                        shardDensity = 12f,
                        shiftStrength = 0.55f,
                        crackHighlight = 0.68f,
                        fragmentVariation = 0.72f,
                        depthRefraction = 0.68f,
                        secondaryFracture = 0.55f,
                        dispersion = 0.35f,
                        impactX = 0.52f,
                        impactY = 0.42f,
                        impactPoints = listOf(ShatterImpactPoint(0.52f, 0.42f, 1f)),
                        impactRadius = 0.52f,
                    )
                ),
            ),
            ArtPreset(
                id = "shattered_mirror_fracture",
                name = "Mirror Fracture",
                styleId = STYLE_SHATTERED_GLASS,
                effects = listOf(
                    ShatteredGlassConfig(
                        mode = ShatteredGlassMode.RADIAL,
                        shardDensity = 7.5f,
                        shiftStrength = 0.72f,
                        crackHighlight = 0.70f,
                        fragmentVariation = 0.78f,
                        depthRefraction = 0.85f,
                        secondaryFracture = 0.25f,
                        dispersion = 0.40f,
                        seed = 29,
                        impactX = 0.50f,
                        impactY = 0.48f,
                        impactPoints = listOf(ShatterImpactPoint(0.50f, 0.48f, 1f)),
                        impactRadius = 0.92f,
                    )
                ),
            ),
            ArtPreset(
                id = "shattered_heavy_shatter",
                name = "Heavy Shatter",
                styleId = STYLE_SHATTERED_GLASS,
                effects = listOf(
                    ShatteredGlassConfig(
                        mode = ShatteredGlassMode.RADIAL,
                        shardDensity = 10f,
                        shiftStrength = 0.62f,
                        crackHighlight = 0.70f,
                        fragmentVariation = 0.75f,
                        depthRefraction = 0.78f,
                        secondaryFracture = 0.62f,
                        dispersion = 0.38f,
                        seed = 17,
                        impactX = 0.50f,
                        impactY = 0.46f,
                        impactPoints = listOf(ShatterImpactPoint(0.50f, 0.46f, 1f)),
                        impactRadius = 0.62f,
                        gapSpread = 0.42f,
                    )
                ),
            ),
            ArtPreset(
                id = "shattered_fine_fractures",
                name = "Fine Fractures",
                styleId = STYLE_SHATTERED_GLASS,
                effects = listOf(
                    ShatteredGlassConfig(
                        mode = ShatteredGlassMode.RADIAL,
                        shardDensity = 19f,
                        shiftStrength = 0.38f,
                        crackHighlight = 0.70f,
                        fragmentVariation = 0.70f,
                        depthRefraction = 0.62f,
                        secondaryFracture = 0.85f,
                        dispersion = 0.30f,
                        seed = 41,
                        impactX = 0.48f,
                        impactY = 0.50f,
                        impactPoints = listOf(ShatterImpactPoint(0.48f, 0.50f, 1f)),
                        impactRadius = 0.58f,
                    )
                ),
            ),
            ArtPreset(
                id = "shattered_flat_fracture",
                name = "Flat Shatter",
                styleId = STYLE_SHATTERED_GLASS,
                effects = listOf(
                    ShatteredGlassConfig(
                        mode = ShatteredGlassMode.FLAT,
                        shardDensity = 10f,
                        shiftStrength = 0.45f,
                        crackHighlight = 0.65f,
                        fragmentVariation = 0.75f,
                        depthRefraction = 0.60f,
                        seed = 17,
                    )
                ),
            ),
            ArtPreset(
                id = "shattered_flat_fine",
                name = "Fine Plate Cracks",
                styleId = STYLE_SHATTERED_GLASS,
                effects = listOf(
                    ShatteredGlassConfig(
                        mode = ShatteredGlassMode.FLAT,
                        shardDensity = 16f,
                        shiftStrength = 0.30f,
                        crackHighlight = 0.78f,
                        fragmentVariation = 0.85f,
                        depthRefraction = 0.45f,
                        seed = 43,
                    )
                ),
            ),
            // Constructivism (Bold architectural silhouette planes + radiating poster rays)
            ArtPreset(
                id = "constructivism_photo_poster",
                name = "Photo Construct",
                styleId = STYLE_CONSTRUCTIVISM,
                effects = listOf(
                    ConstructivismConfig(
                        mode = ConstructivismMode.POSTER,
                        colorMode = ConstructivismColorMode.PHOTO_STRONGEST,
                        shapeScale = 0.055f,
                        diagonalAngleDeg = 20f,
                        beamIntensity = 0.55f,
                        posterGrain = 0.30f,
                        focalX = 0.55f,
                        focalY = 0.22f,
                    )
                ),
            ),
            ArtPreset(
                id = "constructivism_architecture_clean",
                name = "Graphic Silhouette",
                styleId = STYLE_CONSTRUCTIVISM,
                effects = listOf(
                    ConstructivismConfig(
                        mode = ConstructivismMode.POSTER,
                        colorMode = ConstructivismColorMode.PHOTO_STRONGEST,
                        shapeScale = 0.075f,
                        diagonalAngleDeg = 14f,
                        beamIntensity = 0.70f,
                        posterGrain = 0.15f,
                        focalX = 0.50f,
                        focalY = 0.18f,
                    )
                ),
            ),
            // Low-Poly Facets (Preserves the previous diagonal triangle-mesh algorithm under its own name)
            ArtPreset(
                id = "lowpoly_facets_default",
                name = "Low-Poly Mesh",
                styleId = STYLE_LOW_POLY,
                effects = listOf(
                    ConstructivismConfig(
                        mode = ConstructivismMode.LOW_POLY,
                        colorMode = ConstructivismColorMode.PHOTO_STRONGEST,
                        shapeScale = 0.055f,
                        diagonalAngleDeg = 24f,
                        beamIntensity = 0.0f,
                        posterGrain = 0.18f,
                        focalX = 0.65f,
                        focalY = 0.32f,
                    )
                ),
            ),
            ArtPreset(
                id = "lowpoly_fine_prism",
                name = "Fine Triangles",
                styleId = STYLE_LOW_POLY,
                effects = listOf(
                    ConstructivismConfig(
                        mode = ConstructivismMode.LOW_POLY,
                        colorMode = ConstructivismColorMode.PHOTO_STRONGEST,
                        shapeScale = 0.036f,
                        diagonalAngleDeg = 18f,
                        beamIntensity = 0.0f,
                        posterGrain = 0.0f,
                        focalX = 0.5f,
                        focalY = 0.5f,
                    )
                ),
            ),
            // Cloth Warp (Uro-style space-fabric pinch & folds, original colors preserved)
            ArtPreset(
                id = "cloth_warp_silk_pinch",
                name = "Silk Pinch",
                styleId = STYLE_CLOTH_WARP,
                effects = listOf(
                    ClothWarpConfig(
                        mode = ClothWarpMode.PULL_SWATH,
                        layerOrder = ClothWarpLayerOrder.OVER_UNMASKED,
                        points = listOf(ClothWarpPoint(grabX = 0.38f, grabY = 0.62f, pullX = 0.68f, pullY = 0.34f)),
                        pullStrength = 0.72f,
                        clothRadius = 0.38f,
                        foldCount = 6f,
                        foldSheen = 0.65f,
                        refraction = 0.45f,
                    )
                ),
            ),
            ArtPreset(
                id = "cloth_warp_sky_pull",
                name = "Sky Pull",
                styleId = STYLE_CLOTH_WARP,
                effects = listOf(
                    ClothWarpConfig(
                        mode = ClothWarpMode.PULL_SWATH,
                        layerOrder = ClothWarpLayerOrder.OVER_UNMASKED,
                        points = listOf(ClothWarpPoint(grabX = 0.30f, grabY = 0.45f, pullX = 0.72f, pullY = 0.18f)),
                        pullStrength = 0.85f,
                        clothRadius = 0.48f,
                        foldCount = 7f,
                        foldSheen = 0.72f,
                        refraction = 0.55f,
                    )
                ),
            ),
            ArtPreset(
                id = "cloth_warp_radial_pinch",
                name = "Radial Pinch",
                styleId = STYLE_CLOTH_WARP,
                effects = listOf(
                    ClothWarpConfig(
                        mode = ClothWarpMode.RADIAL,
                        layerOrder = ClothWarpLayerOrder.OVER_UNMASKED,
                        points = listOf(ClothWarpPoint(grabX = 0.50f, grabY = 0.48f, pullX = 0.72f, pullY = 0.35f)),
                        pullStrength = 0.76f,
                        clothRadius = 0.42f,
                        foldCount = 8f,
                        foldSheen = 0.68f,
                        refraction = 0.48f,
                        radialTwist = 0.30f,
                    )
                ),
            ),
            ArtPreset(
                id = "cloth_warp_dual_fold",
                name = "Dual Fold",
                styleId = STYLE_CLOTH_WARP,
                effects = listOf(
                    ClothWarpConfig(
                        mode = ClothWarpMode.PULL_SWATH,
                        layerOrder = ClothWarpLayerOrder.OVER_UNMASKED,
                        points = listOf(
                            ClothWarpPoint(grabX = 0.32f, grabY = 0.64f, pullX = 0.66f, pullY = 0.36f),
                            ClothWarpPoint(grabX = 0.68f, grabY = 0.28f, pullX = 0.35f, pullY = 0.18f, radiusScale = 0.85f),
                        ),
                        pullStrength = 0.74f,
                        clothRadius = 0.34f,
                        foldCount = 6f,
                        foldSheen = 0.66f,
                        refraction = 0.45f,
                    )
                ),
            ),
            // Blocky Relief (3D elevated/recessed square block grid with cast shadows, original colors preserved)
            ArtPreset(
                id = "blocky_relief_grid",
                name = "3D Block Grid",
                styleId = STYLE_BLOCKY_RELIEF,
                effects = listOf(
                    BlockyReliefConfig(
                        heightMode = BlockHeightMode.LUMINANCE_RELIEF,
                        gridDensity = 16f,
                        elevation = 0.68f,
                        shadowDepth = 0.74f,
                        bevelStrength = 0.65f,
                        heightJitter = 0.42f,
                        lightAngleDeg = 315f,
                        seed = 23,
                    )
                ),
            ),
            ArtPreset(
                id = "blocky_relief_kinetic",
                name = "Kinetic Tiles",
                styleId = STYLE_BLOCKY_RELIEF,
                effects = listOf(
                    BlockyReliefConfig(
                        heightMode = BlockHeightMode.RANDOM_TILES,
                        gridDensity = 12f,
                        elevation = 0.80f,
                        shadowDepth = 0.82f,
                        bevelStrength = 0.75f,
                        heightJitter = 0.85f,
                        lightAngleDeg = 315f,
                        seed = 71,
                    )
                ),
            ),
            ArtPreset(
                id = "blocky_relief_micro",
                name = "Micro Cubes",
                styleId = STYLE_BLOCKY_RELIEF,
                effects = listOf(
                    BlockyReliefConfig(
                        heightMode = BlockHeightMode.LUMINANCE_RELIEF,
                        gridDensity = 28f,
                        elevation = 0.55f,
                        shadowDepth = 0.65f,
                        bevelStrength = 0.55f,
                        heightJitter = 0.30f,
                        lightAngleDeg = 315f,
                        seed = 11,
                    )
                ),
            ),
            // Cubism
            ArtPreset(
                id = "cubism_hard_edge",
                name = "Analytical Hard-Edge",
                styleId = STYLE_CUBISM,
                effects = listOf(
                    CubismConfig(
                        mode = CubismMode.HARD_EDGE,
                        palette = CubismPalette.PHOTO_SYNTHETIC,
                        facetSize = 0.085f,
                        fractureShift = 0.42f,
                        angleJitter = 0.32f,
                        edgeInk = 0.48f,
                        planeShading = 0.68f,
                        brushTexture = 0.45f,
                    )
                ),
            ),
            ArtPreset(
                id = "cubism_faceted",
                name = "Synthetic Facets",
                styleId = STYLE_CUBISM,
                effects = listOf(
                    CubismConfig(
                        mode = CubismMode.FACETED,
                        palette = CubismPalette.PHOTO_SYNTHETIC,
                        facetSize = 0.075f,
                        fractureShift = 0.48f,
                        angleJitter = 0.35f,
                        edgeInk = 0.45f,
                        planeShading = 0.40f,
                        brushTexture = 0.25f,
                    )
                ),
            ),
            // Manga (G-Pen ink contours, Ben-Day screentones, cross-hatching & optional action speedlines)
            ArtPreset(
                id = "manga_classic_shonen",
                name = "Classic Shonen",
                styleId = STYLE_MANGA,
                effects = listOf(
                    MangaConfig(
                        colorMode = MangaColorMode.CLASSIC_BW,
                        inkWeight = 0.65f,
                        screentoneDensity = 0.55f,
                        shadowDepth = 0.60f,
                        speedLines = 0f,
                    )
                ),
            ),
            ArtPreset(
                id = "manga_color_edition",
                name = "Color Manga",
                styleId = STYLE_MANGA,
                effects = listOf(
                    MangaConfig(
                        colorMode = MangaColorMode.COLOR_MANGA,
                        inkWeight = 0.60f,
                        screentoneDensity = 0.42f,
                        shadowDepth = 0.50f,
                        speedLines = 0f,
                    )
                ),
            ),
            ArtPreset(
                id = "manga_action_panel",
                name = "Action Panel",
                styleId = STYLE_MANGA,
                effects = listOf(
                    MangaConfig(
                        colorMode = MangaColorMode.CLASSIC_BW,
                        inkWeight = 0.72f,
                        screentoneDensity = 0.50f,
                        shadowDepth = 0.68f,
                        speedLines = 0.65f,
                        focusX = 0.5f,
                        focusY = 0.45f,
                    )
                ),
            ),
            // Pointillism
            ArtPreset(
                id = "pointillism_seurat",
                name = "Seurat Divisionism",
                styleId = STYLE_POINTILLISM,
                effects = listOf(
                    PointillismConfig(dotSize = 0.011f, density = 0.88f, colorSeparation = 0.55f, canvasTooth = 0.35f)
                ),
            ),
            ArtPreset(
                id = "pointillism_bold_stipple",
                name = "Bold Stipple",
                styleId = STYLE_POINTILLISM,
                effects = listOf(
                    PointillismConfig(dotSize = 0.019f, density = 0.78f, colorSeparation = 0.70f, canvasTooth = 0.45f)
                ),
            ),
            // Stained Glass
            ArtPreset(
                id = "stained_cathedral",
                name = "Cathedral Lead",
                styleId = STYLE_STAINED_GLASS,
                effects = listOf(
                    StainedGlassConfig(cellSize = 0.042f, groutWidth = 0.085f, glassLuminance = 0.65f, jitter = 0.88f)
                ),
            ),
            ArtPreset(
                id = "stained_mosaic_grid",
                name = "Tile Mosaic",
                styleId = STYLE_STAINED_GLASS,
                effects = listOf(
                    StainedGlassConfig(cellSize = 0.028f, groutWidth = 0.06f, glassLuminance = 0.50f, jitter = 0.22f)
                ),
            ),
            // Color Grade (3D LUT)
            ArtPreset(
                id = "lut_starry_cobalt",
                name = "Starry Cobalt & Gold",
                styleId = STYLE_LUT_GRADE,
                effects = listOf(LutGradeConfig(lutId = LutGradeConfig.BUILTIN_LUT_STARRY, intensity = 0.90f)),
            ),
            ArtPreset(
                id = "lut_warm_sunset",
                name = "Warm Sunset",
                styleId = STYLE_LUT_GRADE,
                effects = listOf(LutGradeConfig(lutId = LutGradeConfig.BUILTIN_LUT_SUNSET, intensity = 0.90f)),
            ),
            ArtPreset(
                id = "lut_chiaroscuro",
                name = "Chiaroscuro",
                styleId = STYLE_LUT_GRADE,
                effects = listOf(LutGradeConfig(lutId = LutGradeConfig.BUILTIN_LUT_CHIAROSCURO, intensity = 0.90f)),
            ),
            // Upgraded Presets: LEGO Bricks, Cloth Bezier
            ArtPreset(
                id = "blocky_lego_bricks",
                name = "LEGO Bricks",
                styleId = STYLE_BLOCKY_RELIEF,
                effects = listOf(
                    BlockyReliefConfig(
                        heightMode = BlockHeightMode.LUMINANCE_RELIEF,
                        legoStuds = true,
                        gridDensity = 14f,
                        elevation = 0.70f,
                        shadowDepth = 0.76f,
                        bevelStrength = 0.68f,
                        heightJitter = 0.25f,
                    )
                ),
            ),
            ArtPreset(
                id = "cloth_bezier_ribbon",
                name = "Bezier Ribbon",
                styleId = STYLE_CLOTH_WARP,
                effects = listOf(
                    ClothWarpConfig(
                        mode = ClothWarpMode.BEZIER_CURVE,
                        layerOrder = ClothWarpLayerOrder.OVER_UNMASKED,
                        points = listOf(ClothWarpPoint(grabX = 0.22f, grabY = 0.70f, pullX = 0.80f, pullY = 0.30f, ctrlX = 0.36f, ctrlY = 0.22f)),
                        pullStrength = 0.78f,
                        clothRadius = 0.36f,
                        foldCount = 7f,
                    )
                ),
            ),
            // Cyberpunk Sandevistan
            ArtPreset(
                id = "sandevistan_edgerunners",
                name = "Edgerunners Trail",
                styleId = STYLE_SANDEVISTAN,
                effects = listOf(SandevistanConfig(gradientPreset = SandevistanGradientPreset.EDGERUNNERS)),
            ),
            ArtPreset(
                id = "sandevistan_cyber_neon",
                name = "Neon Afterimage",
                styleId = STYLE_SANDEVISTAN,
                effects = listOf(SandevistanConfig(gradientPreset = SandevistanGradientPreset.CYBER_NEON, trailCount = 10)),
            ),
            // Cyberpunk Cyberpsychosis
            ArtPreset(
                id = "cyberpsychosis_lucy",
                name = "Neon Vertigo",
                styleId = STYLE_CYBERPSYCHOSIS,
                effects = listOf(
                    CyberpsychosisConfig(
                        echoCount = 4,
                        spread = 0.10f,
                        warpAmount = 0.52f,
                        neonEdgeStrength = 0.75f,
                        subjectClarity = 0.84f,
                        glitchIntensity = 0.55f,
                        palette = CyberpsychosisPalette.LUCY_NEON,
                    )
                ),
            ),
            ArtPreset(
                id = "cyberpsychosis_chrome",
                name = "Chrome Overload",
                styleId = STYLE_CYBERPSYCHOSIS,
                effects = listOf(
                    CyberpsychosisConfig(
                        echoCount = 5,
                        spread = 0.12f,
                        warpAmount = 0.65f,
                        neonEdgeStrength = 0.82f,
                        subjectClarity = 0.78f,
                        glitchIntensity = 0.72f,
                        palette = CyberpsychosisPalette.CHROME_RED,
                    )
                ),
            ),
            ArtPreset(
                id = "cyberpsychosis_ghost",
                name = "Original Echo",
                styleId = STYLE_CYBERPSYCHOSIS,
                effects = listOf(
                    CyberpsychosisConfig(
                        echoCount = 4,
                        spread = 0.085f,
                        warpAmount = 0.38f,
                        neonEdgeStrength = 0.22f,
                        subjectClarity = 0.86f,
                        glitchIntensity = 0.25f,
                        palette = CyberpsychosisPalette.ORIGINAL_GHOST,
                    )
                ),
            ),
            // Spatial Slash (Reality Cleave)
            ArtPreset(
                id = "spatial_slash_single",
                name = "Reality Cleave",
                styleId = STYLE_SPATIAL_SLASH,
                effects = listOf(
                    SpatialSlashConfig(
                        slashes = listOf(SlashLine()),
                        offsetAmount = 0.52f,
                        tearOpen = 0.30f,
                        seamWidth = 0.38f,
                        chromaticFringe = 0.48f,
                        glowIntensity = 0.65f,
                        edgeIrregularity = 0.55f,
                        voidDepth = 0.72f,
                    )
                ),
            ),
            ArtPreset(
                id = "spatial_slash_cross",
                name = "Cross Dimension",
                styleId = STYLE_SPATIAL_SLASH,
                effects = listOf(
                    SpatialSlashConfig(
                        slashes = listOf(
                            SlashLine(0.12f, 0.75f, 0.88f, 0.24f),
                            SlashLine(0.18f, 0.22f, 0.84f, 0.78f),
                        ),
                        offsetAmount = 0.56f,
                        tearOpen = 0.65f,
                        seamWidth = 0.40f,
                        chromaticFringe = 0.50f,
                        glowIntensity = 0.65f,
                        edgeIrregularity = 0.62f,
                        voidDepth = 0.78f,
                    )
                ),
            ),
            ArtPreset(
                id = "spatial_slash_void_rupture",
                name = "Void Rupture",
                styleId = STYLE_SPATIAL_SLASH,
                effects = listOf(
                    SpatialSlashConfig(
                        slashes = listOf(SlashLine(0.16f, 0.72f, 0.84f, 0.28f)),
                        offsetAmount = 0.62f,
                        tearOpen = 0.92f,
                        seamWidth = 0.44f,
                        chromaticFringe = 0.50f,
                        glowIntensity = 0.72f,
                        edgeIrregularity = 0.80f,
                        voidDepth = 0.84f,
                        seamColorArgb = 0xFFA855F7L,
                    )
                ),
            ),
            // Gravitational Singularity (Kamui / Black Hole)
            ArtPreset(
                id = "singularity_kamui",
                name = "Kamui Vortex",
                styleId = STYLE_SINGULARITY,
                effects = listOf(SingularityConfig(eventHorizon = 0.0f, twistStrength = 0.82f, einsteinRing = 0.52f)),
            ),
            ArtPreset(
                id = "singularity_black_hole",
                name = "Event Horizon",
                styleId = STYLE_SINGULARITY,
                effects = listOf(SingularityConfig(anchors = listOf(SingularityAnchor()), eventHorizon = 0.34f, einsteinRing = 0.88f)),
            ),
            // Portal / Mirror Ripple
            ArtPreset(
                id = "portal_mirror_rect",
                name = "Mirror Frame",
                styleId = STYLE_PORTAL_RIPPLE,
                effects = listOf(PortalRippleConfig(shapeMode = PortalShapeMode.RECT_FRAME, rippleMode = PortalRippleMode.LIQUID_RINGS)),
            ),
            ArtPreset(
                id = "portal_mask_swirl",
                name = "Custom Mask Swirl",
                styleId = STYLE_PORTAL_RIPPLE,
                effects = listOf(PortalRippleConfig(shapeMode = PortalShapeMode.MASK_REGION, rippleMode = PortalRippleMode.DOMAIN_SWIRL)),
            ),
            // Mirror Dimension & Kaleidoscope
            ArtPreset(
                id = "mirror_dim_shards",
                name = "Strange Fractures",
                styleId = STYLE_MIRROR_DIMENSION,
                effects = listOf(MirrorDimensionConfig(mode = MirrorDimensionMode.SHARD_TESSELLATION)),
            ),
            ArtPreset(
                id = "mirror_kaleidoscope_6",
                name = "6-Fold Prism",
                styleId = STYLE_MIRROR_KALEIDOSCOPE,
                effects = listOf(MirrorDimensionConfig(mode = MirrorDimensionMode.KALEIDOSCOPE, foldCount = 6f)),
            ),
            ArtPreset(
                id = "mirror_kaleidoscope_12",
                name = "12-Fold Mandala",
                styleId = STYLE_MIRROR_KALEIDOSCOPE,
                effects = listOf(MirrorDimensionConfig(mode = MirrorDimensionMode.KALEIDOSCOPE, foldCount = 12f)),
            ),
            // Impact Frames (Vertical Slash Glow + Radiant Cross Burst)
            ArtPreset(
                id = "impact_classic_bw",
                name = "Vertical Slash",
                styleId = STYLE_IMPACT_FRAMES,
                effects = listOf(ImpactFramesConfig(style = ImpactFrameStyle.VERTICAL_SLASH)),
            ),
            ArtPreset(
                id = "impact_crimson",
                name = "Cross Burst",
                styleId = STYLE_IMPACT_FRAMES,
                effects = listOf(
                    ImpactFramesConfig(
                        style = ImpactFrameStyle.CROSS_BURST,
                        inkColorArgb = 0xFF0A0605L,
                        paperColorArgb = 0xFFFFFBEBL,
                        accentColorArgb = 0xFFEA2815L,
                    )
                ),
            ),
            // Bizarre Style (Original colors by default)
            ArtPreset(
                id = "jojo_original_ink",
                name = "Menacing Ink",
                styleId = STYLE_JOJO,
                effects = listOf(JoJoStyleConfig(palette = JoJoPalette.ORIGINAL)),
            ),
            ArtPreset(
                id = "jojo_morioh_pop",
                name = "Pop Art Shift",
                styleId = STYLE_JOJO,
                effects = listOf(JoJoStyleConfig(palette = JoJoPalette.MORIOH_POP)),
            ),
            // 90s Cel Anime
            ArtPreset(
                id = "cel_anime_90s_ova",
                name = "90s OVA Film",
                styleId = STYLE_CEL_ANIME_90S,
                effects = listOf(CelAnime90sConfig()),
            ),
            ArtPreset(
                id = "cel_anime_90s_dreamy",
                name = "Dreamy Halation",
                styleId = STYLE_CEL_ANIME_90S,
                effects = listOf(CelAnime90sConfig(halationGlow = 0.85f, filmGrain = 0.45f)),
            ),
            // Psychic Aura (Prismatic Crystal + Radiant Outline)
            ArtPreset(
                id = "mob_aura_prismatic",
                name = "Prismatic Crystal",
                styleId = STYLE_MOB_AURA,
                effects = listOf(MobAuraConfig(prismaticAura = true)),
            ),
            ArtPreset(
                id = "mob_aura_white",
                name = "Radiant Aura",
                styleId = STYLE_MOB_AURA,
                effects = listOf(MobAuraConfig(prismaticAura = false)),
            ),
            // Phantom Thief (Persona 5)
            ArtPreset(
                id = "phantom_thief_crimson",
                name = "All-Out Crimson",
                styleId = STYLE_PHANTOM_THIEF,
                effects = listOf(PhantomThiefConfig(accentColorArgb = 0xFFD91E2AL)),
            ),
            ArtPreset(
                id = "phantom_thief_cobalt",
                name = "Velvet Blue",
                styleId = STYLE_PHANTOM_THIEF,
                effects = listOf(PhantomThiefConfig(accentColorArgb = 0xFF2563EBL)),
            ),
            // PS1 / Retro Lo-Fi
            ArtPreset(
                id = "ps1_silent_fog",
                name = "Silent Fog",
                styleId = STYLE_PS1_RETRO,
                effects = listOf(Ps1RetroConfig(pixelResolution = 240f, fogDensity = 0.58f, desaturation = 0.55f)),
            ),
            ArtPreset(
                id = "ps1_signalis",
                name = "CRT 15-Bit",
                styleId = STYLE_PS1_RETRO,
                effects = listOf(Ps1RetroConfig(pixelResolution = 300f, fogDensity = 0.28f, desaturation = 0.25f)),
            ),
            // Cel-Shaded Comic (Borderlands / Jet Set Radio)
            ArtPreset(
                id = "cel_comic_borderlands",
                name = "Vault Ink",
                styleId = STYLE_CEL_COMIC,
                effects = listOf(CelComicConfig(inkWeight = 0.74f, hatchShadows = 0.68f)),
            ),
            ArtPreset(
                id = "cel_comic_jsr",
                name = "Street Cel",
                styleId = STYLE_CEL_COMIC,
                effects = listOf(CelComicConfig(inkWeight = 0.56f, hatchShadows = 0.25f, colorBands = 4f)),
            ),
            // Halftone Print (CMYK Comic Print)
            ArtPreset(
                id = "spiderverse_print",
                name = "CMYK Print",
                styleId = STYLE_SPIDERVERSE,
                effects = listOf(SpiderVerseConfig()),
            ),
            ArtPreset(
                id = "spiderverse_heavy_cmyk",
                name = "Heavy Misprint",
                styleId = STYLE_SPIDERVERSE,
                effects = listOf(SpiderVerseConfig(cmykOffset = 0.85f, benDayScale = 0.72f)),
            ),
            // Hand-Painted 3D (Arcane — original colors preserved by default)
            ArtPreset(
                id = "arcane_original",
                name = "Painted Planes",
                styleId = STYLE_ARCANE,
                effects = listOf(ArcanePaintConfig(tealOrangeGrade = 0f)),
            ),
            ArtPreset(
                id = "arcane_piltover",
                name = "Teal & Amber",
                styleId = STYLE_ARCANE,
                effects = listOf(ArcanePaintConfig(tealOrangeGrade = 0.65f, rimLight = 0.58f)),
            ),
            // Slit-Scan (Original photo colors preserved)
            ArtPreset(
                id = "slit_scan_ribbon",
                name = "Ribbon Extrude",
                styleId = STYLE_SLIT_SCAN,
                effects = listOf(
                    SlitScanConfig(
                        mode = SlitScanMode.EXTRUSION,
                        direction = SlitScanDirection.VERTICAL,
                        scanOffset = 0.52f,
                        slitWidth = 0.12f,
                        distortion = 0.35f,
                    )
                ),
            ),
            ArtPreset(
                id = "slit_scan_time_slice",
                name = "Time Slice Warp",
                styleId = STYLE_SLIT_SCAN,
                effects = listOf(
                    SlitScanConfig(
                        mode = SlitScanMode.TIME_SLICE,
                        direction = SlitScanDirection.HORIZONTAL,
                        sliceCount = 28,
                        distortion = 0.65f,
                    )
                ),
            ),
            ArtPreset(
                id = "slit_scan_echo",
                name = "Symmetric Slit",
                styleId = STYLE_SLIT_SCAN,
                effects = listOf(
                    SlitScanConfig(
                        mode = SlitScanMode.ECHO_SLIT,
                        direction = SlitScanDirection.VERTICAL,
                        slitWidth = 0.22f,
                        sliceCount = 14,
                        distortion = 0.50f,
                    )
                ),
            ),
            // Rain-Streaked Window
            ArtPreset(
                id = "rain_window_downpour",
                name = "Heavy Downpour",
                styleId = STYLE_RAIN_WINDOW,
                effects = listOf(
                    RainWindowConfig(
                        density = 0.62f,
                        glassFog = 0.52f,
                        streakLength = 0.68f,
                        refraction = 0.62f,
                    )
                ),
            ),
            ArtPreset(
                id = "rain_window_drizzle",
                name = "Light Drizzle",
                styleId = STYLE_RAIN_WINDOW,
                effects = listOf(
                    RainWindowConfig(
                        density = 0.34f,
                        glassFog = 0.25f,
                        streakLength = 0.30f,
                        refraction = 0.48f,
                    )
                ),
            ),
            ArtPreset(
                id = "rain_window_steamy",
                name = "Steamy Night Glass",
                styleId = STYLE_RAIN_WINDOW,
                effects = listOf(
                    RainWindowConfig(
                        density = 0.64f,
                        dropletSize = 0.75f,
                        glassFog = 0.78f,
                        highlightIntensity = 0.80f,
                    )
                ),
            ),
            // Frozen Window (iceTint = 0f preserves original colors by default)
            ArtPreset(
                id = "frozen_window_pane",
                name = "Frosted Pane",
                styleId = STYLE_FROZEN_WINDOW,
                effects = listOf(
                    FrozenWindowConfig(
                        frostDensity = 0.62f,
                        edgeCreep = 0.50f,
                        glassBlur = 0.58f,
                        iceTint = 0f,
                    )
                ),
            ),
            ArtPreset(
                id = "frozen_window_hoarfrost",
                name = "Heavy Hoarfrost",
                styleId = STYLE_FROZEN_WINDOW,
                effects = listOf(
                    FrozenWindowConfig(
                        frostDensity = 0.82f,
                        edgeCreep = 0.15f,
                        crystalScale = 0.72f,
                        glassBlur = 0.75f,
                        iceTint = 0f,
                    )
                ),
            ),
            ArtPreset(
                id = "frozen_window_frame",
                name = "Winter Frame",
                styleId = STYLE_FROZEN_WINDOW,
                effects = listOf(
                    FrozenWindowConfig(
                        frostDensity = 0.75f,
                        edgeCreep = 0.88f,
                        crystalSparkle = 0.75f,
                        iceTint = 0f,
                    )
                ),
            ),
            // ASCII / Glyph Matrix (ORIGINAL_COLOR preserves photo colors by default)
            ArtPreset(
                id = "ascii_color_standard",
                name = "Color ASCII",
                styleId = STYLE_ASCII_MATRIX,
                effects = listOf(
                    AsciiMatrixConfig(
                        charset = AsciiCharset.STANDARD,
                        colorMode = AsciiColorMode.ORIGINAL_COLOR,
                        gridDensity = 72,
                        contrast = 1.15f,
                    )
                ),
            ),
            ArtPreset(
                id = "ascii_glyph_blocks",
                name = "Glyph Blocks",
                styleId = STYLE_ASCII_MATRIX,
                effects = listOf(
                    AsciiMatrixConfig(
                        charset = AsciiCharset.BLOCKS,
                        colorMode = AsciiColorMode.ORIGINAL_COLOR,
                        gridDensity = 60,
                        charSpacing = 0.96f,
                    )
                ),
            ),
            ArtPreset(
                id = "ascii_symbol_matrix",
                name = "Symbol Matrix",
                styleId = STYLE_ASCII_MATRIX,
                effects = listOf(
                    AsciiMatrixConfig(
                        charset = AsciiCharset.SYMBOLS,
                        colorMode = AsciiColorMode.ORIGINAL_COLOR,
                        gridDensity = 84,
                        contrast = 1.25f,
                    )
                ),
            ),
            // Interactive Tiled Filter
            ArtPreset(
                id = "interactive_tiles_grid",
                name = "Photo Tile Grid",
                styleId = STYLE_INTERACTIVE_TILES,
                effects = listOf(
                    InteractiveTilesConfig(
                        columns = 8,
                        proportionMode = TileProportionMode.SQUARE_FIT,
                        showBorders = true,
                        borderColorArgb = 0xFFFFFFFFL,
                    )
                ),
            ),
            ArtPreset(
                id = "interactive_tiles_fine",
                name = "Fine Mosaic Grid",
                styleId = STYLE_INTERACTIVE_TILES,
                effects = listOf(
                    InteractiveTilesConfig(
                        columns = 11,
                        proportionMode = TileProportionMode.SQUARE_FIT,
                        gutterWidth = 0.014f,
                        showBorders = true,
                        borderColorArgb = 0xFFFFFFFFL,
                    )
                ),
            ),
            ArtPreset(
                id = "interactive_tiles_borderless",
                name = "Borderless Collage",
                styleId = STYLE_INTERACTIVE_TILES,
                effects = listOf(
                    InteractiveTilesConfig(
                        columns = 6,
                        proportionMode = TileProportionMode.SQUARE_FIT,
                        showBorders = false,
                    )
                ),
            ),
        )
    }

    fun defaultPreset(): ArtPreset = presets.first()

    fun presetsForStyle(styleId: String): List<ArtPreset> =
        presets.filter { it.styleId == styleId }
}
