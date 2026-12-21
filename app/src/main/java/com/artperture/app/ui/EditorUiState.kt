package com.artperture.app.ui

import android.graphics.Bitmap
import android.net.Uri
import com.artperture.app.domain.PresetCatalog
import com.artperture.app.domain.StyleCategory
import com.artperture.app.io.AppUpdateInfo
import com.artperture.app.model.AppliedFilterStage
import com.artperture.app.model.ArcanePaintConfig
import com.artperture.app.model.ArtPreset
import com.artperture.app.model.AsciiColorMode
import com.artperture.app.model.AsciiMatrixConfig
import com.artperture.app.model.ConstructivismColorMode
import com.artperture.app.model.ConstructivismConfig
import com.artperture.app.model.CubismConfig
import com.artperture.app.model.CubismPalette
import com.artperture.app.model.EffectConfig
import com.artperture.app.model.ExportProgress
import com.artperture.app.model.FauvismConfig
import com.artperture.app.model.FrozenWindowConfig
import com.artperture.app.model.InteractiveTilesConfig
import com.artperture.app.model.JoJoPalette
import com.artperture.app.model.JoJoStyleConfig
import com.artperture.app.model.JpegQuality
import com.artperture.app.model.LutGradeConfig
import com.artperture.app.model.MangaColorMode
import com.artperture.app.model.MangaConfig
import com.artperture.app.model.MaskConfig
import com.artperture.app.model.MaskData
import com.artperture.app.model.TileTreatment
import kotlin.math.abs

enum class EditorTab(val label: String) {
    STYLES("Styles"),
    ADJUST("Adjust"),
    LAYERS("Layers"),
    COLOR("Color"),
}

enum class MaskTool {
    NONE,
    BRUSH,
    POLYGON,
}

enum class MaskEditTarget {
    EFFECT_MASK,
    APPLIED_STAGE,
}

data class EditorUiState(
    val sourceUri: Uri? = null,
    val displayName: String = "",
    val originalWidth: Int = 0,
    val originalHeight: Int = 0,
    val previewBitmap: Bitmap? = null,
    val shatterBackdropUri: Uri? = null,
    val shatterBackdropBitmap: Bitmap? = null,
    val isLoadingImage: Boolean = false,
    val activeTab: EditorTab = EditorTab.STYLES,
    val isPanelExpanded: Boolean = true,
    val selectedStyleCategory: StyleCategory? = null,
    val activeStyleId: String = PresetCatalog.STYLE_VORTEX_SWIRL,
    val activePresetId: String = PresetCatalog.defaultPreset().id,
    val appliedStages: List<AppliedFilterStage> = emptyList(),
    val effects: List<EffectConfig> = PresetCatalog.defaultPreset().effects,
    val selectedClothPointIndex: Int = 0,
    val selectedTileKey: String? = null,
    val tileTapSelectOnly: Boolean = false,
    val canUndoTile: Boolean = false,
    val canRedoTile: Boolean = false,
    val maskConfig: MaskConfig = MaskConfig(),
    val maskData: MaskData? = null,
    val overlayMaskData: MaskData? = null,
    val layerMapData: MaskData? = null,
    val isComputingMask: Boolean = false,
    val maskTool: MaskTool = MaskTool.NONE,
    val maskEditTarget: MaskEditTarget = MaskEditTarget.EFFECT_MASK,
    val selectedAppliedStageId: String? = null,
    val maskAddMode: Boolean = true,
    val brushSize: Float = 0.08f,
    val brushHardness: Float = 0.65f,
    val polygonPoints: List<Pair<Float, Float>> = emptyList(),
    val showMaskOverlay: Boolean = false,
    val canUndoMask: Boolean = false,
    val userPresets: List<ArtPreset> = emptyList(),
    val isComparingOriginal: Boolean = false,
    val showHandles: Boolean = true,
    val hasUnsavedEdits: Boolean = false,
    val pendingIncomingShareUri: Uri? = null,
    val safFolderName: String? = null,
    val exportSheetVisible: Boolean = false,
    val exportQuality: JpegQuality = JpegQuality.HIGH_95,
    val exportProgress: ExportProgress = ExportProgress.Idle,
    val availableUpdate: AppUpdateInfo? = null,
    val snackbarMessage: String? = null,
) {
    val hasActiveFilter: Boolean
        get() = effects.any { it.enabled && it.opacity > 0.001f }

    val isColorModified: Boolean
        get() = effects.any { eff ->
            when (eff) {
                is LutGradeConfig -> eff.enabled && eff.opacity > 0.001f && eff.intensity > 0.001f
                is FauvismConfig -> eff.colorWildness > 0.001f || abs(eff.hueShiftDeg) > 0.5f
                is ConstructivismConfig -> eff.colorMode != ConstructivismColorMode.PHOTO_STRONGEST
                is CubismConfig -> eff.palette != CubismPalette.PHOTO_SYNTHETIC
                is MangaConfig -> eff.colorMode != MangaColorMode.COLOR_MANGA
                is JoJoStyleConfig -> eff.palette != JoJoPalette.ORIGINAL
                is ArcanePaintConfig -> eff.tealOrangeGrade > 0.001f
                is FrozenWindowConfig -> eff.iceTint > 0.01f
                is AsciiMatrixConfig -> eff.colorMode != AsciiColorMode.ORIGINAL_COLOR
                is InteractiveTilesConfig -> eff.tiles.values.any { it.treatment != TileTreatment.ORIGINAL }
                else -> false
            }
        }
}
