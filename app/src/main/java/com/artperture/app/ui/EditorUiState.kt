package com.artperture.app.ui

import android.graphics.Bitmap
import android.net.Uri
import com.artperture.app.domain.PresetCatalog
import com.artperture.app.domain.StyleCategory
import com.artperture.app.model.ArtPreset
import com.artperture.app.model.ConstructivismColorMode
import com.artperture.app.model.ConstructivismConfig
import com.artperture.app.model.CubismConfig
import com.artperture.app.model.CubismPalette
import com.artperture.app.model.EffectConfig
import com.artperture.app.model.ExportProgress
import com.artperture.app.model.FauvismConfig
import com.artperture.app.model.JpegQuality
import com.artperture.app.model.LutGradeConfig
import com.artperture.app.model.MaskConfig
import com.artperture.app.model.MaskData
import com.artperture.app.model.PaperCut3DConfig
import com.artperture.app.model.PaperCutFrame
import com.artperture.app.model.PaperCutPalette
import kotlin.math.abs

enum class EditorTab(val label: String) {
    STYLES("Styles"),
    ADJUST("Adjust"),
    LAYERS("Layers"),
    COLOR("Color"),
}

data class EditorUiState(
    val sourceUri: Uri? = null,
    val displayName: String = "",
    val originalWidth: Int = 0,
    val originalHeight: Int = 0,
    val previewBitmap: Bitmap? = null,
    val isLoadingImage: Boolean = false,
    val activeTab: EditorTab = EditorTab.STYLES,
    val isPanelExpanded: Boolean = true,
    val selectedStyleCategory: StyleCategory? = null,
    val activeStyleId: String = PresetCatalog.STYLE_VORTEX_SWIRL,
    val activePresetId: String = PresetCatalog.defaultPreset().id,
    val effects: List<EffectConfig> = PresetCatalog.defaultPreset().effects,
    val maskConfig: MaskConfig = MaskConfig(),
    val maskData: MaskData? = null,
    val layerMapData: MaskData? = null,
    val isComputingMask: Boolean = false,
    val userPresets: List<ArtPreset> = emptyList(),
    val isComparingOriginal: Boolean = false,
    val showHandles: Boolean = true,
    val hasUnsavedEdits: Boolean = false,
    val pendingIncomingShareUri: Uri? = null,
    val safFolderName: String? = null,
    val exportSheetVisible: Boolean = false,
    val exportQuality: JpegQuality = JpegQuality.HIGH_95,
    val exportProgress: ExportProgress = ExportProgress.Idle,
    val snackbarMessage: String? = null,
) {
    val isColorModified: Boolean
        get() = effects.any { eff ->
            when (eff) {
                is LutGradeConfig -> eff.enabled && eff.opacity > 0.001f && eff.intensity > 0.001f
                is FauvismConfig -> eff.colorWildness > 0.001f || abs(eff.hueShiftDeg) > 0.5f
                is PaperCut3DConfig -> eff.palette != PaperCutPalette.PHOTO_MATTE || eff.frame != PaperCutFrame.NONE
                is ConstructivismConfig -> eff.colorMode != ConstructivismColorMode.PHOTO_STRONGEST
                is CubismConfig -> eff.palette != CubismPalette.PHOTO_SYNTHETIC
                else -> false
            }
        }
}
