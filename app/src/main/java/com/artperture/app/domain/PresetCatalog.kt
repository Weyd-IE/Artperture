package com.artperture.app.domain

import com.artperture.app.model.ArtPreset
import com.artperture.app.model.ConstructivismColorMode
import com.artperture.app.model.ConstructivismConfig
import com.artperture.app.model.ConstructivismMode
import com.artperture.app.model.CubismConfig
import com.artperture.app.model.CubismPalette
import com.artperture.app.model.EffectConfig
import com.artperture.app.model.FauvismConfig
import com.artperture.app.model.KuwaharaConfig
import com.artperture.app.model.LutGradeConfig
import com.artperture.app.model.PaperCut3DConfig
import com.artperture.app.model.PaperCutFrame
import com.artperture.app.model.PaperCutLayer
import com.artperture.app.model.PaperCutPalette
import com.artperture.app.model.PointillismConfig
import com.artperture.app.model.ShatteredGlassConfig
import com.artperture.app.model.ShatteredGlassMode
import com.artperture.app.model.StainedGlassConfig
import com.artperture.app.model.VortexSwirlConfig

enum class StyleCategory(val label: String) {
    DISTORTION("Distortion"),
    GEOMETRIC("Geometric"),
    PAINTERLY("Painterly"),
    PAPER_3D("3D Paper"),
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
    const val STYLE_PAPER_CUT_3D = "paper_cut_3d"
    const val STYLE_CONSTRUCTIVISM = "constructivism"
    const val STYLE_LOW_POLY = "low_poly"
    const val STYLE_CUBISM = "cubism"
    const val STYLE_FAUVISM = "fauvism"
    const val STYLE_POINTILLISM = "pointillism"
    const val STYLE_SHATTERED_GLASS = "shattered_glass"
    const val STYLE_STAINED_GLASS = "stained_glass"
    const val STYLE_LUT_GRADE = "lut_grade"

    val styles: List<StyleDescriptor> = listOf(
        StyleDescriptor(STYLE_VORTEX_SWIRL, "Sunset Swirls", StyleCategory.DISTORTION),
        StyleDescriptor(STYLE_POST_IMPRESSIONISM, "Post-Impressionism", StyleCategory.PAINTERLY),
        StyleDescriptor(STYLE_PAPER_CUT_3D, "3D Paper Cut", StyleCategory.PAPER_3D),
        StyleDescriptor(STYLE_FAUVISM, "Fauvism", StyleCategory.PAINTERLY),
        StyleDescriptor(STYLE_SHATTERED_GLASS, "Shattered Glass", StyleCategory.DISTORTION),
        StyleDescriptor(STYLE_CONSTRUCTIVISM, "Constructivism", StyleCategory.GEOMETRIC),
        StyleDescriptor(STYLE_LOW_POLY, "Low-Poly Facets", StyleCategory.GEOMETRIC),
        StyleDescriptor(STYLE_CUBISM, "Cubism", StyleCategory.GEOMETRIC),
        StyleDescriptor(STYLE_POINTILLISM, "Pointillism", StyleCategory.PAINTERLY),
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
            // 3D Layered Paper Cut (Original photo colors & Full Bleed by default)
            ArtPreset(
                id = "papercut_photo_matte",
                name = "Photo Paper Cut",
                styleId = STYLE_PAPER_CUT_3D,
                effects = listOf(
                    PaperCut3DConfig(
                        palette = PaperCutPalette.PHOTO_MATTE,
                        frame = PaperCutFrame.NONE,
                        layerCount = 5,
                        smoothness = 0.65f,
                        shadowDepth = 0.72f,
                        layerSpacing = 0.55f,
                        edgeSimplification = 0.68f,
                        lightAngleDeg = 315f,
                        paperGrain = 0.25f,
                        layers = PaperCutLayer.defaultLayers(5),
                    )
                ),
            ),
            ArtPreset(
                id = "papercut_deep_relief",
                name = "Deep Craft Relief",
                styleId = STYLE_PAPER_CUT_3D,
                effects = listOf(
                    PaperCut3DConfig(
                        palette = PaperCutPalette.PHOTO_MATTE,
                        frame = PaperCutFrame.NONE,
                        layerCount = 6,
                        smoothness = 0.72f,
                        shadowDepth = 0.86f,
                        layerSpacing = 0.80f,
                        edgeSimplification = 0.75f,
                        lightAngleDeg = 315f,
                        paperGrain = 0.30f,
                        layers = PaperCutLayer.defaultLayers(6),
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
                        shiftStrength = 0.48f,
                        crackHighlight = 0.68f,
                        fragmentVariation = 0.68f,
                        depthRefraction = 0.55f,
                        impactX = 0.52f,
                        impactY = 0.42f,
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
            // Cubism
            ArtPreset(
                id = "cubism_synthetic",
                name = "Synthetic Cubism",
                styleId = STYLE_CUBISM,
                effects = listOf(
                    CubismConfig(
                        palette = CubismPalette.PHOTO_SYNTHETIC,
                        facetSize = 0.075f,
                        fractureShift = 0.48f,
                        angleJitter = 0.35f,
                        edgeInk = 0.45f,
                    )
                ),
            ),
            ArtPreset(
                id = "cubism_subtle_fracture",
                name = "Clean Planes",
                styleId = STYLE_CUBISM,
                effects = listOf(
                    CubismConfig(
                        palette = CubismPalette.PHOTO_SYNTHETIC,
                        facetSize = 0.095f,
                        fractureShift = 0.32f,
                        angleJitter = 0.22f,
                        edgeInk = 0.25f,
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
        )
    }

    fun defaultPreset(): ArtPreset = presets.first()

    fun presetsForStyle(styleId: String): List<ArtPreset> =
        presets.filter { it.styleId == styleId }

    fun defaultEffectsForStyle(styleId: String): List<EffectConfig> =
        presetsForStyle(styleId).firstOrNull()?.effects ?: defaultPreset().effects
}
