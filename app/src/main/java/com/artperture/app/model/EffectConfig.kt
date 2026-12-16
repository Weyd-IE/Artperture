package com.artperture.app.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface EffectConfig {
    val opacity: Float
    val enabled: Boolean
}

@Serializable
@SerialName("vortex_swirl")
data class VortexSwirlConfig(
    val radiusScale: Float = 1f,
    val twistScale: Float = 1f,
    val swirlCount: Int = 5,
    val seed: Int = 42,
    val anchors: List<SwirlAnchor> = emptyList(),
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
enum class ConstructivismColorMode {
    PHOTO_STRONGEST,
    RODCHENKO,
    INDUSTRIAL,
}

@Serializable
enum class ConstructivismMode {
    POSTER,
    LOW_POLY,
}

@Serializable
@SerialName("constructivism")
data class ConstructivismConfig(
    val mode: ConstructivismMode = ConstructivismMode.POSTER,
    val colorMode: ConstructivismColorMode = ConstructivismColorMode.PHOTO_STRONGEST,
    val shapeScale: Float = 0.055f,
    val diagonalAngleDeg: Float = 24f,
    val beamIntensity: Float = 0.45f,
    val posterGrain: Float = 0.35f,
    val focalX: Float = 0.65f,
    val focalY: Float = 0.32f,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
@SerialName("kuwahara")
data class KuwaharaConfig(
    val brushRadius: Float = 5.0f,
    val eccentricity: Float = 0.80f,
    val sharpness: Float = 8.5f,
    val flowSwirl: Float = 0.35f,
    val paintTexture: Float = 0.65f,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
enum class PaperCutPalette {
    PHOTO_MATTE,
    MOONLIT_TEAL,
    WARM_TERRACOTTA,
}

@Serializable
enum class PaperCutFrame {
    NONE,
    CIRCLE,
    ROUNDED_RECT,
}

@Serializable
@SerialName("paper_cut_3d")
data class PaperCut3DConfig(
    val palette: PaperCutPalette = PaperCutPalette.PHOTO_MATTE,
    val frame: PaperCutFrame = PaperCutFrame.NONE,
    val layerCount: Int = 5,
    val smoothness: Float = 0.65f,
    val shadowDepth: Float = 0.72f,
    val layerSpacing: Float = 0.55f,
    val edgeSimplification: Float = 0.65f,
    val lightAngleDeg: Float = 315f,
    val paperGrain: Float = 0.25f,
    val layers: List<PaperCutLayer> = PaperCutLayer.defaultLayers(5),
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
enum class CubismPalette {
    PHOTO_SYNTHETIC,
    ANALYTICAL_OCHRE,
}

@Serializable
enum class CubismMode {
    HARD_EDGE,
    FACETED,
}

@Serializable
@SerialName("cubism")
data class CubismConfig(
    val mode: CubismMode = CubismMode.HARD_EDGE,
    val palette: CubismPalette = CubismPalette.PHOTO_SYNTHETIC,
    val facetSize: Float = 0.075f,
    val fractureShift: Float = 0.45f,
    val angleJitter: Float = 0.35f,
    val edgeInk: Float = 0.45f,
    val planeShading: Float = 0.65f,
    val brushTexture: Float = 0.45f,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
enum class ClothWarpMode {
    PULL_SWATH,
    RADIAL,
}

@Serializable
enum class ClothWarpLayerOrder {
    OVER_UNMASKED,
    UNDER_UNMASKED,
}

@Serializable
data class ClothWarpPoint(
    val grabX: Float = 0.38f,
    val grabY: Float = 0.62f,
    val pullX: Float = 0.68f,
    val pullY: Float = 0.34f,
    val radiusScale: Float = 1f,
    val strengthScale: Float = 1f,
)

@Serializable
@SerialName("cloth_warp")
data class ClothWarpConfig(
    val mode: ClothWarpMode = ClothWarpMode.PULL_SWATH,
    val layerOrder: ClothWarpLayerOrder = ClothWarpLayerOrder.OVER_UNMASKED,
    val points: List<ClothWarpPoint> = listOf(ClothWarpPoint()),
    val pullStrength: Float = 0.72f,
    val clothRadius: Float = 0.38f,
    val foldCount: Float = 6f,
    val foldSheen: Float = 0.65f,
    val refraction: Float = 0.45f,
    val radialTwist: Float = 0.25f,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig {
    companion object {
        const val MAX_POINTS = 6
    }
}

@Serializable
enum class BlockHeightMode {
    LUMINANCE_RELIEF,
    RANDOM_TILES,
}

@Serializable
@SerialName("blocky_relief")
data class BlockyReliefConfig(
    val heightMode: BlockHeightMode = BlockHeightMode.LUMINANCE_RELIEF,
    val gridDensity: Float = 16f,
    val elevation: Float = 0.68f,
    val shadowDepth: Float = 0.74f,
    val bevelStrength: Float = 0.65f,
    val heightJitter: Float = 0.42f,
    val lightAngleDeg: Float = 315f,
    val seed: Int = 23,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
enum class MangaColorMode {
    CLASSIC_BW,
    COLOR_MANGA,
    WARM_PRINT,
}

@Serializable
@SerialName("manga")
data class MangaConfig(
    val colorMode: MangaColorMode = MangaColorMode.CLASSIC_BW,
    val inkWeight: Float = 0.65f,
    val screentoneDensity: Float = 0.55f,
    val shadowDepth: Float = 0.60f,
    val speedLines: Float = 0f,
    val focusX: Float = 0.5f,
    val focusY: Float = 0.45f,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
@SerialName("fauvism")
data class FauvismConfig(
    val brushScale: Float = 0.55f,
    val simplification: Float = 0.65f,
    val contourStrength: Float = 0.35f,
    val canvasTexture: Float = 0.30f,
    val colorWildness: Float = 0f,
    val hueShiftDeg: Float = 0f,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
@SerialName("pointillism")
data class PointillismConfig(
    val dotSize: Float = 0.012f,
    val density: Float = 0.85f,
    val colorSeparation: Float = 0.55f,
    val canvasTooth: Float = 0.35f,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
enum class ShatteredGlassMode {
    RADIAL,
    FLAT,
}

@Serializable
@SerialName("shattered_glass")
data class ShatteredGlassConfig(
    val mode: ShatteredGlassMode = ShatteredGlassMode.RADIAL,
    val shardDensity: Float = 12f,
    val shiftStrength: Float = 0.45f,
    val crackHighlight: Float = 0.65f,
    val fragmentVariation: Float = 0.65f,
    val depthRefraction: Float = 0.50f,
    val seed: Int = 17,
    val impactX: Float = 0.5f,
    val impactY: Float = 0.45f,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
@SerialName("stained_glass")
data class StainedGlassConfig(
    val cellSize: Float = 0.045f,
    val groutWidth: Float = 0.08f,
    val glassLuminance: Float = 0.65f,
    val jitter: Float = 0.85f,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
@SerialName("lut_grade")
data class LutGradeConfig(
    val lutId: String = BUILTIN_LUT_STARRY,
    val customLutUri: String? = null,
    val intensity: Float = 0.85f,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig {
    companion object {
        const val BUILTIN_LUT_STARRY = "starry_cobalt_gold"
        const val BUILTIN_LUT_SUNSET = "warm_sunset"
        const val BUILTIN_LUT_CHIAROSCURO = "chiaroscuro"
    }
}
