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
    BEZIER_CURVE,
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
    val ctrlX: Float = 0.44f,
    val ctrlY: Float = 0.34f,
    val ctrl2X: Float = 0.60f,
    val ctrl2Y: Float = 0.60f,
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
    val legoStuds: Boolean = false,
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
data class ShatterImpactPoint(
    val x: Float = 0.5f,
    val y: Float = 0.45f,
    val radiusScale: Float = 1f,
)

@Serializable
@SerialName("shattered_glass")
data class ShatteredGlassConfig(
    val mode: ShatteredGlassMode = ShatteredGlassMode.RADIAL,
    val shardDensity: Float = 12f,
    val shiftStrength: Float = 0.55f,
    val crackHighlight: Float = 0.68f,
    val fragmentVariation: Float = 0.72f,
    val depthRefraction: Float = 0.68f,
    val secondaryFracture: Float = 0.55f,
    val dispersion: Float = 0.35f,
    val seed: Int = 17,
    val impactX: Float = 0.5f,
    val impactY: Float = 0.45f,
    val impactPoints: List<ShatterImpactPoint> = listOf(ShatterImpactPoint()),
    val impactRadius: Float = 0.52f,
    val gapSpread: Float = 0f,
    val backdropColorArgb: Long = 0xFF0A0A0EL,
    val useBackdropImage: Boolean = false,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig {
    companion object {
        const val MAX_IMPACTS = 6
    }
}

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

// --- Phase 2: Cyberpunk VFX & Spatial Distortions ---

@Serializable
enum class SandevistanGradientPreset {
    EDGERUNNERS,
    CYBER_NEON,
    SOLAR_FLARE,
    CUSTOM,
}

@Serializable
data class CurvePoint(
    val x: Float = 0.5f,
    val y: Float = 0.5f,
)

@Serializable
@SerialName("sandevistan")
data class SandevistanConfig(
    val startX: Float = 0.22f,
    val startY: Float = 0.66f,
    val ctrlX: Float = 0.42f,
    val ctrlY: Float = 0.24f,
    val endX: Float = 0.72f,
    val endY: Float = 0.56f,
    val curvePoints: List<CurvePoint> = listOf(
        CurvePoint(0.18f, 0.70f),
        CurvePoint(0.36f, 0.28f),
        CurvePoint(0.56f, 0.68f),
        CurvePoint(0.76f, 0.36f),
    ),
    val trailCount: Int = 8,
    val fadeStrength: Float = 0.72f,
    val outlineGlow: Float = 0.55f,
    val gradientPreset: SandevistanGradientPreset = SandevistanGradientPreset.EDGERUNNERS,
    val colorStartArgb: Long = 0xFF38BDF8L,
    val colorMidArgb: Long = 0xFFA855F7L,
    val colorEndArgb: Long = 0xFFEF4444L,
    val layerOrder: ClothWarpLayerOrder = ClothWarpLayerOrder.UNDER_UNMASKED,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig {
    companion object {
        const val MAX_CURVE_POINTS = 6
    }
}

@Serializable
enum class CyberpsychosisPalette {
    LUCY_NEON,
    CHROME_RED,
    ORIGINAL_GHOST,
}

@Serializable
@SerialName("cyberpsychosis")
data class CyberpsychosisConfig(
    val echoCount: Int = 4,
    val spread: Float = 0.095f,
    val warpAmount: Float = 0.52f,
    val neonEdgeStrength: Float = 0.75f,
    val subjectClarity: Float = 0.84f,
    val glitchIntensity: Float = 0.52f,
    val palette: CyberpsychosisPalette = CyberpsychosisPalette.LUCY_NEON,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
data class SlashLine(
    val x1: Float = 0.14f,
    val y1: Float = 0.74f,
    val x2: Float = 0.86f,
    val y2: Float = 0.26f,
)

@Serializable
@SerialName("spatial_slash")
data class SpatialSlashConfig(
    val slashes: List<SlashLine> = listOf(SlashLine()),
    val offsetAmount: Float = 0.50f,
    val tearOpen: Float = 0f,
    val seamWidth: Float = 0.40f,
    val chromaticFringe: Float = 0.50f,
    val glowIntensity: Float = 0.65f,
    val edgeIrregularity: Float = 0.55f,
    val voidDepth: Float = 0.72f,
    val seamColorArgb: Long = 0xFF38BDF8L,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig {
    companion object {
        const val MAX_SLASHES = 4
    }
}

@Serializable
data class SingularityAnchor(
    val x: Float = 0.5f,
    val y: Float = 0.45f,
    val radius: Float = 0.26f,
    val strength: Float = 1f,
)

@Serializable
@SerialName("singularity")
data class SingularityConfig(
    val anchors: List<SingularityAnchor> = listOf(SingularityAnchor()),
    val pullStrength: Float = 0.72f,
    val twistStrength: Float = 0.65f,
    val eventHorizon: Float = 0.24f,
    val einsteinRing: Float = 0.78f,
    val chromaticFringe: Float = 0.68f,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig {
    companion object {
        const val MAX_ANCHORS = 6
    }
}

@Serializable
enum class PortalShapeMode {
    MASK_REGION,
    RECT_FRAME,
    CIRCLE_FRAME,
}

@Serializable
enum class PortalRippleMode {
    LIQUID_RINGS,
    DOMAIN_SWIRL,
}

@Serializable
@SerialName("portal_ripple")
data class PortalRippleConfig(
    val shapeMode: PortalShapeMode = PortalShapeMode.RECT_FRAME,
    val rippleMode: PortalRippleMode = PortalRippleMode.LIQUID_RINGS,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val frameWidth: Float = 0.52f,
    val frameHeight: Float = 0.62f,
    val rippleFrequency: Float = 0.55f,
    val warpStrength: Float = 0.65f,
    val refraction: Float = 0.55f,
    val edgeRimGlow: Float = 0.45f,
    val invertPortal: Boolean = false,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
enum class MirrorDimensionMode {
    SHARD_TESSELLATION,
    KALEIDOSCOPE,
}

@Serializable
@SerialName("mirror_dimension")
data class MirrorDimensionConfig(
    val mode: MirrorDimensionMode = MirrorDimensionMode.SHARD_TESSELLATION,
    val layerOrder: ClothWarpLayerOrder = ClothWarpLayerOrder.UNDER_UNMASKED,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val foldCount: Float = 6f,
    val cellDensity: Float = 8f,
    val tiltAmount: Float = 0.62f,
    val refraction: Float = 0.50f,
    val bevelHighlight: Float = 0.55f,
    val seed: Int = 31,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

// --- Phase 3: Anime, Comic & Retro Filters ---

@Serializable
enum class ImpactFrameStyle {
    VERTICAL_SLASH,
    CROSS_BURST,
}

@Serializable
@SerialName("impact_frames")
data class ImpactFramesConfig(
    val style: ImpactFrameStyle = ImpactFrameStyle.VERTICAL_SLASH,
    val threshold: Float = 0.50f,
    val invertHighlights: Float = 0.65f,
    val speedLines: Float = 0.78f,
    val lineDensity: Float = 0.68f,
    val focusX: Float = 0.5f,
    val focusY: Float = 0.48f,
    val inkColorArgb: Long = 0xFF05070AL,
    val paperColorArgb: Long = 0xFFCFFAFEL,
    val accentColorArgb: Long = 0xFF22D3EEL,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
enum class JoJoPalette {
    ORIGINAL,
    MORIOH_POP,
    STARDUST_CRIMSON,
    GOLDEN_WIND,
}

@Serializable
@SerialName("jojo_style")
data class JoJoStyleConfig(
    val palette: JoJoPalette = JoJoPalette.ORIGINAL,
    val inkWeight: Float = 0.72f,
    val hatchDensity: Float = 0.68f,
    val contrastBoost: Float = 0.55f,
    val colorBands: Float = 4f,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
@SerialName("cel_anime_90s")
data class CelAnime90sConfig(
    val celBands: Float = 5f,
    val inkSoftness: Float = 0.55f,
    val halationGlow: Float = 0.62f,
    val filmGrain: Float = 0.38f,
    val chromaFringe: Float = 0.35f,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
@SerialName("mob_aura")
data class MobAuraConfig(
    val auraThickness: Float = 0.62f,
    val auraJitter: Float = 0.68f,
    val prismaticAura: Boolean = true,
    val sketchDarkness: Float = 0.82f,
    val contourThreshold: Float = 0.42f,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
@SerialName("phantom_thief")
data class PhantomThiefConfig(
    val shadowCut: Float = 0.42f,
    val highlightCut: Float = 0.72f,
    val halftoneScale: Float = 0.55f,
    val accentColorArgb: Long = 0xFFD91E2AL,
    val inkEdge: Float = 0.65f,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
@SerialName("ps1_retro")
data class Ps1RetroConfig(
    val pixelResolution: Float = 260f,
    val colorBits: Float = 5f,
    val ditherStrength: Float = 0.78f,
    val fogDensity: Float = 0.48f,
    val desaturation: Float = 0.45f,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
@SerialName("cel_comic")
data class CelComicConfig(
    val inkWeight: Float = 0.68f,
    val colorBands: Float = 5f,
    val hatchShadows: Float = 0.62f,
    val saturationPreserve: Float = 0.50f,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
@SerialName("spiderverse")
data class SpiderVerseConfig(
    val cmykOffset: Float = 0.62f,
    val benDayScale: Float = 0.58f,
    val shadowHatch: Float = 0.65f,
    val inkOutline: Float = 0.55f,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
@SerialName("arcane_paint")
data class ArcanePaintConfig(
    val brushRadius: Float = 4.4f,
    val edgeCrispness: Float = 0.72f,
    val canvasGrain: Float = 0.42f,
    val rimLight: Float = 0.45f,
    val tealOrangeGrade: Float = 0f,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

// --- Phase 4: Optical Glass, Slit-Scan, ASCII Matrix & Interactive Tiled Filter ---

@Serializable
enum class SlitScanMode {
    EXTRUSION,
    TIME_SLICE,
    ECHO_SLIT,
}

@Serializable
enum class SlitScanDirection {
    VERTICAL,
    HORIZONTAL,
    CUSTOM,
}

@Serializable
enum class SlitExtrudeSide {
    AFTER_SLIT,
    BEFORE_SLIT,
    BOTH_SIDES,
}

@Serializable
@SerialName("slit_scan")
data class SlitScanConfig(
    val mode: SlitScanMode = SlitScanMode.EXTRUSION,
    val direction: SlitScanDirection = SlitScanDirection.VERTICAL,
    val angleDeg: Float = 0f,
    val scanOffset: Float = 0.50f,
    val slitWidth: Float = 0.16f,
    val distortion: Float = 0.55f,
    val sliceCount: Int = 24,
    val extrudeSide: SlitExtrudeSide = SlitExtrudeSide.AFTER_SLIT,
    val edgeSoftness: Float = 0.12f,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
@SerialName("rain_window")
data class RainWindowConfig(
    val density: Float = 0.58f,
    val dropletSize: Float = 0.55f,
    val streakLength: Float = 0.62f,
    val glassFog: Float = 0.50f,
    val refraction: Float = 0.60f,
    val highlightIntensity: Float = 0.65f,
    val variation: Float = 0.70f,
    val flowPhase: Float = 0f,
    val animatePreview: Boolean = false,
    val seed: Int = 19,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
@SerialName("frozen_window")
data class FrozenWindowConfig(
    val frostDensity: Float = 0.62f,
    val crystalScale: Float = 0.55f,
    val edgeCreep: Float = 0.50f,
    val glassBlur: Float = 0.58f,
    val iceRefraction: Float = 0.52f,
    val crystalSparkle: Float = 0.60f,
    val iceTint: Float = 0f,
    val seed: Int = 29,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
enum class AsciiCharset {
    STANDARD,
    BLOCKS,
    NUMBERS,
    SYMBOLS,
    MATRIX,
    CUSTOM,
}

@Serializable
enum class AsciiColorMode {
    ORIGINAL_COLOR,
    MONO_GREEN,
    PAPER_INK,
    CUSTOM_TINT,
}

@Serializable
@SerialName("ascii_matrix")
data class AsciiMatrixConfig(
    val charset: AsciiCharset = AsciiCharset.STANDARD,
    val customChars: String = " .:-=+*#%@",
    val autoSortCustom: Boolean = true,
    val gridDensity: Int = 68,
    val charSpacing: Float = 0.88f,
    val contrast: Float = 1.15f,
    val brightnessBias: Float = 0f,
    val variation: Float = 0f,
    val invertRamp: Boolean = false,
    val colorMode: AsciiColorMode = AsciiColorMode.ORIGINAL_COLOR,
    val glyphColorArgb: Long = 0xFF22C55EL,
    val backgroundColorArgb: Long = 0xFF0A0D0EL,
    val backgroundPhotoMix: Float = 0.12f,
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig

@Serializable
enum class TileTreatment {
    ORIGINAL,
    FLAT_COLOR,
    FILTER,
}

@Serializable
enum class TileProportionMode {
    SQUARE_FIT,
    CUSTOM_GRID,
}

@Serializable
enum class TileFilterKind(val label: String, val isExternalTier2: Boolean = false) {
    MONOCHROME("B&W"),
    COOL_MINT("Mint"),
    LAVENDER_TINT("Lavender"),
    EMERALD_TINT("Emerald"),
    WARM_SEPIA("Sepia"),
    NEGATIVE("Negative"),
    POSTERIZE("Posterize"),
    HALFTONE("Halftone"),
    PIXELATE("Pixelate"),
    INK_SKETCH("Ink Sketch"),
    MANGA_PRESET("Manga", isExternalTier2 = true),
    PS1_PRESET("PS1 Lo-Fi", isExternalTier2 = true),
    CEL_ANIME_PRESET("90s Anime", isExternalTier2 = true),
    SPIDERVERSE_PRESET("Print", isExternalTier2 = true),
    STAINED_GLASS_PRESET("Stained", isExternalTier2 = true),
}

@Serializable
data class TileCellState(
    val treatment: TileTreatment = TileTreatment.ORIGINAL,
    val flatColorArgb: Long = 0xFFFFFFFFL,
    val filterKind: TileFilterKind = TileFilterKind.MONOCHROME,
    val filterStrength: Float = 1f,
)

@Serializable
@SerialName("interactive_tiles")
data class InteractiveTilesConfig(
    val columns: Int = 8,
    val rows: Int = 6,
    val proportionMode: TileProportionMode = TileProportionMode.SQUARE_FIT,
    val gutterWidth: Float = 0.018f,
    val showBorders: Boolean = true,
    val borderColorArgb: Long = 0xFFFFFFFFL,
    val defaultFlatColorArgb: Long = 0xFFFFFFFFL,
    val defaultFilterKind: TileFilterKind = TileFilterKind.MONOCHROME,
    val recentColorsArgb: List<Long> = emptyList(),
    val tiles: Map<String, TileCellState> = emptyMap(),
    override val opacity: Float = 1f,
    override val enabled: Boolean = true,
) : EffectConfig
