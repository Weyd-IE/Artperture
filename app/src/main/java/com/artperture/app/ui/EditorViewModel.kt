package com.artperture.app.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.artperture.app.BuildConfig
import com.artperture.app.domain.AppliedFilterStackPlanner
import com.artperture.app.domain.InteractiveTilesLogic
import com.artperture.app.domain.MaskDrawingEngine
import com.artperture.app.domain.PresetCatalog
import com.artperture.app.domain.StyleCategory
import com.artperture.app.domain.SwirlAnchorGenerator
import com.artperture.app.domain.TileHistoryStack
import com.artperture.app.io.CubeLutParser
import com.artperture.app.io.ExportRepository
import com.artperture.app.io.ImageDecoderHelper
import com.artperture.app.io.SafDestinationUnavailableException
import com.artperture.app.io.SafStorageManager
import com.artperture.app.io.UpdateCheckResult
import com.artperture.app.io.UpdateChecker
import com.artperture.app.io.UserPresetRepository
import com.artperture.app.ml.ImageMaskGenerator
import com.artperture.app.model.AppliedFilterStage
import com.artperture.app.model.ArcanePaintConfig
import com.artperture.app.model.ArtPreset
import com.artperture.app.model.AsciiColorMode
import com.artperture.app.model.AsciiMatrixConfig
import com.artperture.app.model.BlockHeightMode
import com.artperture.app.model.BlockyReliefConfig
import com.artperture.app.model.ClothWarpConfig
import com.artperture.app.model.ClothWarpLayerOrder
import com.artperture.app.model.ClothWarpMode
import com.artperture.app.model.ClothWarpPoint
import com.artperture.app.model.ConstructivismColorMode
import com.artperture.app.model.ConstructivismConfig
import com.artperture.app.model.CubismConfig
import com.artperture.app.model.CubismMode
import com.artperture.app.model.CubismPalette
import com.artperture.app.model.CurvePoint
import com.artperture.app.model.EffectConfig
import com.artperture.app.model.ExportProgress
import com.artperture.app.model.FauvismConfig
import com.artperture.app.model.FrozenWindowConfig
import com.artperture.app.model.ImpactFramesConfig
import com.artperture.app.model.InteractiveTilesConfig
import com.artperture.app.model.JoJoPalette
import com.artperture.app.model.JoJoStyleConfig
import com.artperture.app.model.JpegQuality
import com.artperture.app.model.KuwaharaConfig
import com.artperture.app.model.LutGradeConfig
import com.artperture.app.model.MangaColorMode
import com.artperture.app.model.MangaConfig
import com.artperture.app.model.MaskConfig
import com.artperture.app.model.MaskMode
import com.artperture.app.model.MaskOverlayColor
import com.artperture.app.model.MirrorDimensionConfig
import com.artperture.app.model.PointillismConfig
import com.artperture.app.model.PortalRippleConfig
import com.artperture.app.model.RainWindowConfig
import com.artperture.app.model.SandevistanConfig
import com.artperture.app.model.ShatterImpactPoint
import com.artperture.app.model.ShatteredGlassConfig
import com.artperture.app.model.ShatteredGlassMode
import com.artperture.app.model.SingularityAnchor
import com.artperture.app.model.SingularityConfig
import com.artperture.app.model.SlashLine
import com.artperture.app.model.SlitScanConfig
import com.artperture.app.model.SpatialSlashConfig
import com.artperture.app.model.StainedGlassConfig
import com.artperture.app.model.SwirlAnchor
import com.artperture.app.model.TileFilterKind
import com.artperture.app.model.TileProportionMode
import com.artperture.app.model.TileTreatment
import com.artperture.app.model.VortexSwirlConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class EditorViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val safStorageManager = SafStorageManager(appContext)
    private val exportRepository = ExportRepository(appContext, safStorageManager)
    private val userPresetRepository = UserPresetRepository(appContext)
    private val maskGenerator = ImageMaskGenerator(appContext)
    @OptIn(ExperimentalCoroutinesApi::class)
    private val maskEditDispatcher = Dispatchers.Default.limitedParallelism(1)
    private val maskBufferLock = Any()
    private var loadPhotoJob: Job? = null
    private var maskJob: Job? = null
    private var layerMapJob: Job? = null
    private var overlayMaskJob: Job? = null
    private var autoPlaceJob: Job? = null
    private var customLutJob: Job? = null
    private var exportJob: Job? = null

    private sealed class UndoTarget {
        data object Effect : UndoTarget()
        data class AppliedStage(val stageId: String) : UndoTarget()
    }

    private data class MaskUndoSnapshot(
        val target: UndoTarget,
        val width: Int,
        val height: Int,
        val buffer: FloatArray,
    )

    private var effectMaskBuffer: FloatArray? = null
    private var effectMaskW: Int = 0
    private var effectMaskH: Int = 0
    private var effectMaskSeedBitmap: Bitmap? = null
    private val tileHistory = TileHistoryStack()
    private var latestRainAnimOffsetSec: Float = 0f

    private val appliedStageMasks = LinkedHashMap<String, Triple<FloatArray, Int, Int>>()

    private val undoStack = ArrayDeque<MaskUndoSnapshot>()

    private val _uiState = MutableStateFlow(
        EditorUiState(safFolderName = safStorageManager.getFolderDisplayName())
    )
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            exportRepository.cleanupStaleCacheFiles()
            val saved = userPresetRepository.listPresets()
            _uiState.update { it.copy(userPresets = saved) }
            val update = UpdateChecker.checkForUpdate(appContext, BuildConfig.VERSION_NAME)
            if (update != null) {
                _uiState.update { it.copy(availableUpdate = update) }
            }
        }
    }

    fun dismissAvailableUpdate() {
        val current = _uiState.value.availableUpdate ?: return
        UpdateChecker.dismissUpdate(appContext, current.versionTag)
        _uiState.update { it.copy(availableUpdate = null) }
    }

    fun checkForUpdatesManually() {
        viewModelScope.launch(Dispatchers.IO) {
            val result = UpdateChecker.checkForUpdateDetailed(
                context = appContext,
                currentVersion = BuildConfig.VERSION_NAME,
                forceCheck = true,
            )
            _uiState.update {
                when (result) {
                    is UpdateCheckResult.UpdateAvailable -> it.copy(
                        availableUpdate = result.update,
                        snackbarMessage = "Update ${result.update.versionTag} available",
                    )
                    is UpdateCheckResult.UpToDate ->
                        it.copy(snackbarMessage = "You're on the latest version (${BuildConfig.VERSION_NAME})")
                    is UpdateCheckResult.Failed ->
                        it.copy(snackbarMessage = "Update check failed: ${result.reason}")
                }
            }
        }
    }

    fun selectTab(tab: EditorTab) {
        _uiState.update { it.copy(activeTab = tab, isPanelExpanded = true) }
    }

    fun togglePanelExpanded() {
        _uiState.update { it.copy(isPanelExpanded = !it.isPanelExpanded) }
    }

    fun selectStyleCategory(category: StyleCategory?) {
        _uiState.update { it.copy(selectedStyleCategory = category) }
    }

    fun refreshSafFolder() {
        _uiState.update { it.copy(safFolderName = safStorageManager.getFolderDisplayName()) }
    }

    fun onSafFolderPicked(uri: Uri) {
        runCatching {
            safStorageManager.persistTreeUri(uri)
        }.onSuccess {
            val name = safStorageManager.getFolderDisplayName()
            _uiState.update {
                it.copy(
                    safFolderName = name,
                    snackbarMessage = if (name != null) "Export folder set: $name" else "Export folder updated",
                )
            }
        }.onFailure { err ->
            _uiState.update {
                it.copy(snackbarMessage = err.message ?: "Failed to save folder permission")
            }
        }
    }

    fun loadImage(uri: Uri, fromShareIntent: Boolean = false) {
        val current = _uiState.value
        if (fromShareIntent && current.sourceUri != null && current.hasUnsavedEdits) {
            _uiState.update { it.copy(pendingIncomingShareUri = uri) }
            return
        }
        decodeAndActivatePhoto(uri)
    }

    fun confirmReplaceWithSharedPhoto() {
        val pending = _uiState.value.pendingIncomingShareUri ?: return
        _uiState.update { it.copy(pendingIncomingShareUri = null) }
        decodeAndActivatePhoto(pending)
    }

    fun dismissIncomingSharePrompt() {
        _uiState.update { it.copy(pendingIncomingShareUri = null) }
    }

    private fun decodeAndActivatePhoto(uri: Uri) {
        loadPhotoJob?.cancel()
        _uiState.update { it.copy(isLoadingImage = true) }
        loadPhotoJob = viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { ImageDecoderHelper.decodeForPreview(appContext, uri) }
            }
            result.onSuccess { decoded ->
                val defaultPreset = PresetCatalog.defaultPreset()
                maskJob?.cancel()
                layerMapJob?.cancel()
                overlayMaskJob?.cancel()
                autoPlaceJob?.cancel()
                synchronized(maskBufferLock) {
                    effectMaskBuffer = null
                    effectMaskSeedBitmap = null
                    appliedStageMasks.clear()
                    undoStack.clear()
                }
                tileHistory.clear()
                _uiState.update {
                    it.copy(
                        sourceUri = uri,
                        displayName = decoded.displayName,
                        originalWidth = decoded.originalWidth,
                        originalHeight = decoded.originalHeight,
                        previewBitmap = decoded.bitmap,
                        isLoadingImage = false,
                        activeStyleId = defaultPreset.styleId,
                        activePresetId = defaultPreset.id,
                        appliedStages = emptyList(),
                        effects = defaultPreset.effects,
                        selectedClothPointIndex = 0,
                        selectedTileKey = null,
                        canUndoTile = false,
                        canRedoTile = false,
                        maskConfig = MaskConfig(),
                        maskData = null,
                        overlayMaskData = null,
                        layerMapData = null,
                        isComputingMask = false,
                        maskTool = MaskTool.NONE,
                        maskEditTarget = MaskEditTarget.EFFECT_MASK,
                        selectedAppliedStageId = null,
                        polygonPoints = emptyList(),
                        showMaskOverlay = false,
                        canUndoMask = false,
                        isComparingOriginal = false,
                        hasUnsavedEdits = false,
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingImage = false,
                        snackbarMessage = "Could not open photo: ${err.message ?: "unsupported format"}",
                    )
                }
            }
        }
    }

    fun selectStyle(styleId: String) {
        val presets = PresetCatalog.presetsForStyle(styleId)
        val first = presets.firstOrNull() ?: return
        tileHistory.clear()
        _uiState.update { state ->
            state.copy(
                activeStyleId = styleId,
                activePresetId = first.id,
                effects = first.effects,
                selectedClothPointIndex = 0,
                selectedTileKey = null,
                canUndoTile = false,
                canRedoTile = false,
                hasUnsavedEdits = true,
            )
        }
    }

    fun selectPreset(preset: ArtPreset) {
        tileHistory.clear()
        _uiState.update { state ->
            state.copy(
                activeStyleId = preset.styleId,
                activePresetId = preset.id,
                effects = preset.effects,
                selectedClothPointIndex = 0,
                selectedTileKey = null,
                canUndoTile = false,
                canRedoTile = false,
                hasUnsavedEdits = true,
            )
        }
    }

    fun resetActiveStyle() {
        val active = _uiState.value.activeStyleId
        val preset = PresetCatalog.presetsForStyle(active).firstOrNull() ?: PresetCatalog.defaultPreset()
        selectPreset(preset)
    }

    // --- Non-Destructive Multi-Filter Application Stack ---

    fun applyCurrentFilter() {
        val state = _uiState.value
        if (!state.hasActiveFilter) return
        val styleName = PresetCatalog.styles
            .firstOrNull { it.id == state.activeStyleId }
            ?.displayName
            ?: "Filter"
        val stage = AppliedFilterStage(
            id = "stage_${System.currentTimeMillis()}",
            styleId = state.activeStyleId,
            styleName = styleName,
            effects = state.effects,
            maskConfig = state.maskConfig,
            maskData = state.maskData,
            layerMapData = state.layerMapData,
            visible = true,
        )
        synchronized(maskBufferLock) {
            effectMaskBuffer = null
            effectMaskSeedBitmap = null
            undoStack.clear()
        }
        tileHistory.clear()
        _uiState.update { cur ->
            cur.copy(
                appliedStages = cur.appliedStages + stage,
                effects = emptyList(),
                activePresetId = "",
                selectedClothPointIndex = 0,
                selectedTileKey = null,
                canUndoTile = false,
                canRedoTile = false,
                maskConfig = MaskConfig(overlayColor = cur.maskConfig.overlayColor),
                maskData = null,
                overlayMaskData = null,
                layerMapData = null,
                maskTool = MaskTool.NONE,
                maskEditTarget = MaskEditTarget.EFFECT_MASK,
                polygonPoints = emptyList(),
                showMaskOverlay = false,
                canUndoMask = false,
                activeTab = EditorTab.STYLES,
                hasUnsavedEdits = true,
                snackbarMessage = "Applied $styleName — pick another style to stack",
            )
        }
    }

    fun undoLastAppliedFilter() {
        val state = _uiState.value
        val last = state.appliedStages.lastOrNull() ?: return
        synchronized(maskBufferLock) {
            effectMaskBuffer = null
            effectMaskSeedBitmap = null
            appliedStageMasks.remove(last.id)
            undoStack.clear()
        }
        tileHistory.clear()
        _uiState.update { cur ->
            cur.copy(
                appliedStages = cur.appliedStages.dropLast(1),
                activeStyleId = last.styleId,
                activePresetId = "custom",
                effects = last.effects,
                selectedClothPointIndex = 0,
                selectedTileKey = null,
                canUndoTile = false,
                canRedoTile = false,
                maskConfig = last.maskConfig,
                maskData = last.maskData,
                layerMapData = last.layerMapData,
                overlayMaskData = null,
                maskTool = MaskTool.NONE,
                polygonPoints = emptyList(),
                showMaskOverlay = false,
                canUndoMask = false,
                hasUnsavedEdits = true,
                snackbarMessage = "Restored ${last.styleName} to active editor",
            )
        }
    }

    fun toggleAppliedStageVisibility(stageId: String) {
        _uiState.update { state ->
            state.copy(
                appliedStages = state.appliedStages.map { st ->
                    if (st.id == stageId) st.copy(visible = !st.visible) else st
                },
                hasUnsavedEdits = true,
            )
        }
    }

    fun moveAppliedStage(stageId: String, delta: Int) {
        _uiState.update { state ->
            state.copy(
                appliedStages = AppliedFilterStackPlanner.moveStage(state.appliedStages, stageId, delta),
                hasUnsavedEdits = true,
            )
        }
    }

    fun removeAppliedStage(stageId: String) {
        synchronized(maskBufferLock) {
            appliedStageMasks.remove(stageId)
        }
        _uiState.update { state ->
            val editingRemoved = state.maskEditTarget == MaskEditTarget.APPLIED_STAGE &&
                state.selectedAppliedStageId == stageId
            state.copy(
                appliedStages = state.appliedStages.filterNot { it.id == stageId },
                maskTool = if (editingRemoved) MaskTool.NONE else state.maskTool,
                selectedAppliedStageId = if (editingRemoved) null else state.selectedAppliedStageId,
                overlayMaskData = if (editingRemoved) null else state.overlayMaskData,
                polygonPoints = if (editingRemoved) emptyList() else state.polygonPoints,
                showMaskOverlay = if (editingRemoved) false else state.showMaskOverlay,
                hasUnsavedEdits = true,
            )
        }
    }

    fun clearAppliedStages() {
        synchronized(maskBufferLock) {
            appliedStageMasks.clear()
        }
        _uiState.update { state ->
            val editingApplied = state.maskEditTarget == MaskEditTarget.APPLIED_STAGE
            state.copy(
                appliedStages = emptyList(),
                maskTool = if (editingApplied) MaskTool.NONE else state.maskTool,
                selectedAppliedStageId = null,
                overlayMaskData = if (editingApplied) null else state.overlayMaskData,
                polygonPoints = if (editingApplied) emptyList() else state.polygonPoints,
                showMaskOverlay = if (editingApplied) false else state.showMaskOverlay,
                hasUnsavedEdits = true,
                snackbarMessage = "Cleared applied filter stack",
            )
        }
    }

    fun resetColorAdjustments() {
        _uiState.update { state ->
            val cleaned = state.effects.mapNotNull { eff ->
                when (eff) {
                    is LutGradeConfig -> if (state.activeStyleId == PresetCatalog.STYLE_LUT_GRADE) eff else null
                    is FauvismConfig -> eff.copy(colorWildness = 0f, hueShiftDeg = 0f)
                    is ConstructivismConfig -> eff.copy(colorMode = ConstructivismColorMode.PHOTO_STRONGEST)
                    is CubismConfig -> eff.copy(palette = CubismPalette.PHOTO_SYNTHETIC)
                    is MangaConfig -> eff.copy(colorMode = MangaColorMode.COLOR_MANGA)
                    is JoJoStyleConfig -> eff.copy(palette = JoJoPalette.ORIGINAL)
                    is ArcanePaintConfig -> eff.copy(tealOrangeGrade = 0f)
                    is FrozenWindowConfig -> eff.copy(iceTint = 0f)
                    is AsciiMatrixConfig -> eff.copy(colorMode = AsciiColorMode.ORIGINAL_COLOR)
                    else -> eff
                }
            }
            state.copy(effects = cleaned, activePresetId = "custom", hasUnsavedEdits = true)
        }
    }

    fun saveCurrentAsPreset(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val state = _uiState.value
        val preset = ArtPreset(
            id = "user_${System.currentTimeMillis()}",
            name = trimmed,
            styleId = state.activeStyleId,
            effects = state.effects,
            mask = state.maskConfig,
        )
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                userPresetRepository.savePreset(preset)
            }
            val updated = withContext(Dispatchers.IO) { userPresetRepository.listPresets() }
            _uiState.update {
                it.copy(
                    userPresets = updated,
                    activePresetId = preset.id,
                    snackbarMessage = "Saved preset \"$trimmed\"",
                )
            }
        }
    }

    fun deleteUserPreset(id: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { userPresetRepository.deletePreset(id) }
            val updated = withContext(Dispatchers.IO) { userPresetRepository.listPresets() }
            _uiState.update {
                it.copy(
                    userPresets = updated,
                    snackbarMessage = "Deleted preset",
                )
            }
        }
    }

    fun setComparingOriginal(comparing: Boolean) {
        _uiState.update { it.copy(isComparingOriginal = comparing) }
    }

    fun toggleHandlesVisible() {
        _uiState.update { it.copy(showHandles = !it.showHandles) }
    }

    // --- Selective Masking & Interactive Mask Editor ---

    fun updateMaskConfig(
        mode: MaskMode? = null,
        featherRadius: Float? = null,
        invert: Boolean? = null,
        overlayColor: MaskOverlayColor? = null,
    ) {
        val prevState = _uiState.value
        val prevMode = prevState.maskConfig.mode
        _uiState.update { state ->
            val next = state.maskConfig.copy(
                mode = mode ?: state.maskConfig.mode,
                featherRadius = featherRadius ?: state.maskConfig.featherRadius,
                invert = invert ?: state.maskConfig.invert,
                overlayColor = overlayColor ?: state.maskConfig.overlayColor,
            )
            state.copy(maskConfig = next, activePresetId = "custom", hasUnsavedEdits = true)
        }
        val modeChanged = mode != null && mode != prevMode
        if (modeChanged) {
            synchronized(maskBufferLock) {
                effectMaskBuffer = null
                effectMaskSeedBitmap = null
                undoStack.clear()
            }
            _uiState.update { it.copy(canUndoMask = false) }
            val modeChangedToMasked = mode != MaskMode.FULL_IMAGE
            recomputeMask(autoPlaceSwirls = modeChangedToMasked)
        } else if (featherRadius != null || invert != null) {
            recomputeMask(autoPlaceSwirls = false)
        }
    }

    fun enterMaskEditMode(
        tool: MaskTool = MaskTool.BRUSH,
        target: MaskEditTarget = MaskEditTarget.EFFECT_MASK,
        appliedStageId: String? = null,
    ) {
        val state = _uiState.value
        val bmp = state.previewBitmap ?: return

        if (target == MaskEditTarget.APPLIED_STAGE && appliedStageId != null) {
            val stage = state.appliedStages.firstOrNull { it.id == appliedStageId } ?: return
            _uiState.update {
                it.copy(
                    maskEditTarget = MaskEditTarget.APPLIED_STAGE,
                    selectedAppliedStageId = appliedStageId,
                    maskTool = tool,
                    maskAddMode = false, // Start directly in Erase mode so user can erase the applied filter
                    polygonPoints = emptyList(),
                    showMaskOverlay = false, // Keep live filter visible while erasing
                    overlayMaskData = stage.maskData,
                )
            }
            viewModelScope.launch(maskEditDispatcher) {
                val (buf, w, h) = ensureAppliedStageMaskBuffer(bmp, stage)
                val previewOverlay = maskGenerator.generateMaskFromFloatBuffer(buf.copyOf(), w, h, 0f, false)
                _uiState.update { cur ->
                    if (cur.maskEditTarget == MaskEditTarget.APPLIED_STAGE && cur.selectedAppliedStageId == appliedStageId) {
                        cur.copy(overlayMaskData = previewOverlay)
                    } else cur
                }
            }
        } else {
            val nextMode = if (state.maskConfig.mode == MaskMode.FULL_IMAGE) MaskMode.CUSTOM else state.maskConfig.mode
            _uiState.update {
                it.copy(
                    maskEditTarget = MaskEditTarget.EFFECT_MASK,
                    maskConfig = it.maskConfig.copy(mode = nextMode),
                    maskTool = tool,
                    overlayMaskData = null,
                    polygonPoints = emptyList(),
                    showMaskOverlay = true,
                )
            }
            if (nextMode != state.maskConfig.mode || effectMaskBuffer == null) {
                recomputeMask(autoPlaceSwirls = false)
            }
        }
    }

    fun exitMaskEditMode() {
        _uiState.update {
            it.copy(
                maskTool = MaskTool.NONE,
                selectedAppliedStageId = null,
                polygonPoints = emptyList(),
                overlayMaskData = null,
                showMaskOverlay = false,
            )
        }
    }

    fun selectMaskTool(tool: MaskTool) {
        _uiState.update {
            it.copy(
                maskTool = tool,
                polygonPoints = emptyList(),
                showMaskOverlay = tool != MaskTool.NONE || it.showMaskOverlay,
            )
        }
    }

    fun setMaskAddMode(isAdd: Boolean) {
        _uiState.update { it.copy(maskAddMode = isAdd) }
    }

    fun updateBrushSize(size: Float) {
        _uiState.update { it.copy(brushSize = size.coerceIn(0.015f, 0.28f)) }
    }

    fun updateBrushHardness(hardness: Float) {
        _uiState.update { it.copy(brushHardness = hardness.coerceIn(0f, 1f)) }
    }

    fun toggleMaskOverlay() {
        _uiState.update { it.copy(showMaskOverlay = !it.showMaskOverlay) }
    }

    fun beginMaskStroke() {
        val state = _uiState.value
        val bmp = state.previewBitmap ?: return
        viewModelScope.launch(maskEditDispatcher) {
            if (state.maskEditTarget == MaskEditTarget.APPLIED_STAGE) {
                val stageId = state.selectedAppliedStageId ?: return@launch
                val stage = state.appliedStages.firstOrNull { it.id == stageId } ?: return@launch
                val (buf, w, h) = ensureAppliedStageMaskBuffer(bmp, stage)
                val snap = synchronized(maskBufferLock) { buf.copyOf() }
                pushUndoSnapshot(UndoTarget.AppliedStage(stageId), w, h, snap)
            } else {
                val (buf, w, h) = ensureEffectMaskBuffer(bmp, state.maskConfig.mode)
                pushUndoSnapshot(UndoTarget.Effect, w, h, buf.copyOf())
            }
        }
    }

    fun paintMaskSegment(x0: Float, y0: Float, x1: Float, y1: Float) {
        val state = _uiState.value
        val bmp = state.previewBitmap ?: return
        viewModelScope.launch(maskEditDispatcher) {
            if (state.maskEditTarget == MaskEditTarget.APPLIED_STAGE) {
                val stageId = state.selectedAppliedStageId ?: return@launch
                val stage = _uiState.value.appliedStages.firstOrNull { it.id == stageId } ?: return@launch
                val (buf, w, h) = ensureAppliedStageMaskBuffer(bmp, stage)
                val bufCopy = synchronized(maskBufferLock) {
                    MaskDrawingEngine.paintBrushStroke(
                        buffer = buf,
                        width = w,
                        height = h,
                        x0 = x0,
                        y0 = y0,
                        x1 = x1,
                        y1 = y1,
                        radiusNorm = state.brushSize,
                        hardness = state.brushHardness,
                        isAdd = state.maskAddMode,
                    )
                    buf.copyOf()
                }
                publishAppliedStageMaskEdit(stageId, bufCopy, w, h)
            } else {
                val (buf, w, h) = ensureEffectMaskBuffer(bmp, state.maskConfig.mode)
                val bufCopy = synchronized(maskBufferLock) {
                    MaskDrawingEngine.paintBrushStroke(
                        buffer = buf,
                        width = w,
                        height = h,
                        x0 = x0,
                        y0 = y0,
                        x1 = x1,
                        y1 = y1,
                        radiusNorm = state.brushSize,
                        hardness = state.brushHardness,
                        isAdd = state.maskAddMode,
                    )
                    buf.copyOf()
                }
                val updatedMask = maskGenerator.generateMaskFromFloatBuffer(
                    rawBuffer = bufCopy,
                    width = w,
                    height = h,
                    featherRadius = state.maskConfig.featherRadius,
                    invert = state.maskConfig.invert,
                )
                _uiState.update { it.copy(maskData = updatedMask, hasUnsavedEdits = true) }
            }
        }
    }

    fun addPolygonPoint(x: Float, y: Float) {
        _uiState.update { state ->
            state.copy(polygonPoints = state.polygonPoints + (x.coerceIn(0f, 1f) to y.coerceIn(0f, 1f)))
        }
    }

    fun movePolygonPoint(index: Int, x: Float, y: Float) {
        _uiState.update { state ->
            if (index !in state.polygonPoints.indices) return@update state
            val updated = state.polygonPoints.toMutableList()
            updated[index] = x.coerceIn(0f, 1f) to y.coerceIn(0f, 1f)
            state.copy(polygonPoints = updated)
        }
    }

    fun removePolygonPoint(index: Int) {
        _uiState.update { state ->
            if (index !in state.polygonPoints.indices) return@update state
            val updated = state.polygonPoints.toMutableList().apply { removeAt(index) }
            state.copy(polygonPoints = updated)
        }
    }

    fun undoPolygonPoint() {
        _uiState.update { state ->
            if (state.polygonPoints.isEmpty()) state else state.copy(polygonPoints = state.polygonPoints.dropLast(1))
        }
    }

    fun cancelPolygon() {
        _uiState.update { it.copy(polygonPoints = emptyList()) }
    }

    fun applyPolygonSelection() {
        val state = _uiState.value
        val bmp = state.previewBitmap ?: return
        val pts = state.polygonPoints
        if (pts.size < 3) return
        _uiState.update { it.copy(polygonPoints = emptyList()) }

        viewModelScope.launch(maskEditDispatcher) {
            if (state.maskEditTarget == MaskEditTarget.APPLIED_STAGE) {
                val stageId = state.selectedAppliedStageId ?: return@launch
                val stage = _uiState.value.appliedStages.firstOrNull { it.id == stageId } ?: return@launch
                val (buf, w, h) = ensureAppliedStageMaskBuffer(bmp, stage)
                val (beforeSnap, afterSnap) = synchronized(maskBufferLock) {
                    val before = buf.copyOf()
                    MaskDrawingEngine.rasterizePolygon(
                        buffer = buf,
                        width = w,
                        height = h,
                        vertices = pts,
                        featherPx = 1.5f,
                        isAdd = state.maskAddMode,
                    )
                    before to buf.copyOf()
                }
                pushUndoSnapshot(UndoTarget.AppliedStage(stageId), w, h, beforeSnap)
                publishAppliedStageMaskEdit(stageId, afterSnap, w, h)
            } else {
                val (buf, w, h) = ensureEffectMaskBuffer(bmp, state.maskConfig.mode)
                val (beforeSnap, afterSnap) = synchronized(maskBufferLock) {
                    val before = buf.copyOf()
                    MaskDrawingEngine.rasterizePolygon(
                        buffer = buf,
                        width = w,
                        height = h,
                        vertices = pts,
                        featherPx = 1.5f,
                        isAdd = state.maskAddMode,
                    )
                    before to buf.copyOf()
                }
                pushUndoSnapshot(UndoTarget.Effect, w, h, beforeSnap)
                val updatedMask = maskGenerator.generateMaskFromFloatBuffer(
                    rawBuffer = afterSnap,
                    width = w,
                    height = h,
                    featherRadius = state.maskConfig.featherRadius,
                    invert = state.maskConfig.invert,
                )
                _uiState.update { it.copy(maskData = updatedMask, hasUnsavedEdits = true) }
            }
        }
    }

    fun undoMaskEdit() {
        viewModelScope.launch(maskEditDispatcher) {
            val (snap, hasMore) = synchronized(maskBufferLock) {
                val popped = undoStack.removeLastOrNull()
                popped to undoStack.isNotEmpty()
            }
            if (snap == null) return@launch
            val state = _uiState.value
            when (val t = snap.target) {
                is UndoTarget.Effect -> {
                    synchronized(maskBufferLock) {
                        effectMaskBuffer = snap.buffer.copyOf()
                        effectMaskW = snap.width
                        effectMaskH = snap.height
                        effectMaskSeedBitmap = state.previewBitmap
                    }
                    val restored = maskGenerator.generateMaskFromFloatBuffer(
                        rawBuffer = snap.buffer,
                        width = snap.width,
                        height = snap.height,
                        featherRadius = state.maskConfig.featherRadius,
                        invert = state.maskConfig.invert,
                    )
                    _uiState.update {
                        it.copy(
                            maskData = restored,
                            canUndoMask = hasMore,
                        )
                    }
                }
                is UndoTarget.AppliedStage -> {
                    synchronized(maskBufferLock) {
                        appliedStageMasks[t.stageId] = Triple(snap.buffer.copyOf(), snap.width, snap.height)
                    }
                    val restored = maskGenerator.generateMaskFromFloatBuffer(snap.buffer, snap.width, snap.height, 0f, false)
                    _uiState.update { cur ->
                        val isEditingThis = cur.maskEditTarget == MaskEditTarget.APPLIED_STAGE &&
                            cur.selectedAppliedStageId == t.stageId
                        cur.copy(
                            appliedStages = cur.appliedStages.map { st ->
                                if (st.id == t.stageId) st.copy(maskData = restored) else st
                            },
                            overlayMaskData = if (isEditingThis) restored else cur.overlayMaskData,
                            canUndoMask = hasMore,
                        )
                    }
                }
            }
        }
    }

    fun resetActiveMaskToPreset() {
        val state = _uiState.value
        val bmp = state.previewBitmap ?: return
        viewModelScope.launch(maskEditDispatcher) {
            if (state.maskEditTarget == MaskEditTarget.APPLIED_STAGE) {
                val stageId = state.selectedAppliedStageId ?: return@launch
                val stage = _uiState.value.appliedStages.firstOrNull { it.id == stageId } ?: return@launch
                val (curBuf, w, h) = ensureAppliedStageMaskBuffer(bmp, stage)
                val prevSnap = synchronized(maskBufferLock) { curBuf.copyOf() }
                pushUndoSnapshot(UndoTarget.AppliedStage(stageId), w, h, prevSnap)
                val fullBuf = FloatArray(w * h) { 1f }
                synchronized(maskBufferLock) {
                    appliedStageMasks[stageId] = Triple(fullBuf, w, h)
                }
                publishAppliedStageMaskEdit(stageId, fullBuf.copyOf(), w, h)
            } else {
                val (prevSnap, prevW, prevH) = synchronized(maskBufferLock) {
                    Triple(effectMaskBuffer?.copyOf(), effectMaskW, effectMaskH)
                }
                if (prevSnap != null) {
                    pushUndoSnapshot(UndoTarget.Effect, prevW, prevH, prevSnap)
                }
                val (w, h) = maskGenerator.getMaskDimensions(bmp)
                val resetRaw = maskGenerator.getRawPresetMask(bmp, state.maskConfig.mode)
                synchronized(maskBufferLock) {
                    effectMaskW = w
                    effectMaskH = h
                    effectMaskBuffer = resetRaw
                    effectMaskSeedBitmap = bmp
                }
                val updated = maskGenerator.generateMaskFromFloatBuffer(
                    rawBuffer = resetRaw,
                    width = w,
                    height = h,
                    featherRadius = state.maskConfig.featherRadius,
                    invert = state.maskConfig.invert,
                )
                _uiState.update { it.copy(maskData = updated, polygonPoints = emptyList()) }
            }
        }
    }

    private fun ensureAppliedStageMaskBuffer(
        bmp: Bitmap,
        stage: AppliedFilterStage,
    ): Triple<FloatArray, Int, Int> {
        synchronized(maskBufferLock) {
            appliedStageMasks[stage.id]?.let { return it }
        }
        val existing = stage.maskData
        val entry = if (existing != null && existing.alpha.isNotEmpty() && existing.width > 0 && existing.height > 0) {
            val buf = FloatArray(existing.alpha.size) { i -> (existing.alpha[i].toInt() and 0xFF) / 255f }
            Triple(buf, existing.width, existing.height)
        } else {
            val (w, h) = maskGenerator.getMaskDimensions(bmp)
            Triple(FloatArray(w * h) { 1f }, w, h)
        }
        synchronized(maskBufferLock) {
            appliedStageMasks[stage.id] = entry
        }
        return entry
    }

    private fun publishAppliedStageMaskEdit(stageId: String, bufCopy: FloatArray, w: Int, h: Int) {
        val updatedMask = maskGenerator.generateMaskFromFloatBuffer(
            rawBuffer = bufCopy,
            width = w,
            height = h,
            featherRadius = 0f,
            invert = false,
        )
        _uiState.update { cur ->
            val isEditingThis = cur.maskEditTarget == MaskEditTarget.APPLIED_STAGE &&
                cur.selectedAppliedStageId == stageId
            cur.copy(
                appliedStages = cur.appliedStages.map { st ->
                    if (st.id == stageId) {
                        st.copy(
                            maskData = updatedMask,
                            maskConfig = st.maskConfig.copy(mode = MaskMode.CUSTOM),
                        )
                    } else st
                },
                overlayMaskData = if (isEditingThis) updatedMask else cur.overlayMaskData,
                hasUnsavedEdits = true,
            )
        }
    }

    private fun pushUndoSnapshot(target: UndoTarget, width: Int, height: Int, buffer: FloatArray) {
        synchronized(maskBufferLock) {
            if (undoStack.size >= 15) undoStack.removeFirst()
            undoStack.addLast(MaskUndoSnapshot(target, width, height, buffer))
        }
        _uiState.update { it.copy(canUndoMask = true) }
    }

    private fun ensureEffectMaskBuffer(bmp: Bitmap, mode: MaskMode): Triple<FloatArray, Int, Int> {
        synchronized(maskBufferLock) {
            val existing = effectMaskBuffer
            if (existing != null && effectMaskSeedBitmap === bmp) {
                return Triple(existing, effectMaskW, effectMaskH)
            }
        }
        val (w, h) = maskGenerator.getMaskDimensions(bmp)
        val raw = maskGenerator.getRawPresetMask(bmp, mode)
        synchronized(maskBufferLock) {
            effectMaskW = w
            effectMaskH = h
            effectMaskBuffer = raw
            effectMaskSeedBitmap = bmp
        }
        return Triple(raw, w, h)
    }

    fun autoPlaceSwirlsInMask() {
        val state = _uiState.value
        val bmp = state.previewBitmap ?: return
        autoPlaceJob?.cancel()
        autoPlaceJob = viewModelScope.launch {
            val provider = withContext(Dispatchers.Default) {
                maskGenerator.anchorWeightProvider(bmp, state.maskData)
            }
            if (_uiState.value.previewBitmap !== bmp) return@launch
            updateEffect<VortexSwirlConfig> { cfg ->
                cfg.copy(
                    anchors = SwirlAnchorGenerator.generate(
                        seed = cfg.seed,
                        count = cfg.swirlCount,
                        weightProvider = provider,
                    )
                )
            }
        }
    }

    private fun recomputeMask(autoPlaceSwirls: Boolean) {
        val state = _uiState.value
        val bmp = state.previewBitmap
        val config = state.maskConfig
        maskJob?.cancel()

        if (bmp == null || config.mode == MaskMode.FULL_IMAGE) {
            synchronized(maskBufferLock) {
                effectMaskBuffer = null
            }
            _uiState.update { it.copy(maskData = null, isComputingMask = false) }
            return
        }

        _uiState.update { it.copy(isComputingMask = true) }
        maskJob = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                runCatching {
                    val (buf, w, h) = ensureEffectMaskBuffer(bmp, config.mode)
                    val bufCopy = synchronized(maskBufferLock) { buf.copyOf() }
                    val mask = maskGenerator.generateMaskFromFloatBuffer(
                        rawBuffer = bufCopy,
                        width = w,
                        height = h,
                        featherRadius = config.featherRadius,
                        invert = config.invert,
                    )
                    val provider = if (autoPlaceSwirls) {
                        maskGenerator.anchorWeightProvider(bmp, mask)
                    } else null
                    mask to provider
                }
            }
            result.onSuccess { (mask, provider) ->
                _uiState.update { cur ->
                    val nextEffects = if (provider != null) {
                        cur.effects.map { eff ->
                            if (eff is VortexSwirlConfig) {
                                eff.copy(
                                    anchors = SwirlAnchorGenerator.generate(
                                        seed = eff.seed,
                                        count = eff.swirlCount,
                                        weightProvider = provider,
                                    )
                                )
                            } else eff
                        }
                    } else cur.effects
                    cur.copy(maskData = mask, effects = nextEffects, isComputingMask = false)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isComputingMask = false,
                        snackbarMessage = "Mask segmentation error: ${err.message}",
                    )
                }
            }
        }
    }

    // --- Vortex Swirl updates ---

    fun updateSwirlParams(
        radiusScale: Float? = null,
        twistScale: Float? = null,
        swirlCount: Int? = null,
        seed: Int? = null,
        opacity: Float? = null,
    ) {
        updateEffect<VortexSwirlConfig> { cfg ->
            val nextCount = swirlCount?.coerceIn(0, SwirlAnchorGenerator.MAX_SWIRLS) ?: cfg.swirlCount
            val nextSeed = seed ?: cfg.seed
            val regenerate = (swirlCount != null && nextCount != cfg.swirlCount) ||
                (seed != null && nextSeed != cfg.seed)
            val nextAnchors = if (regenerate) {
                SwirlAnchorGenerator.generate(seed = nextSeed, count = nextCount)
            } else {
                cfg.anchors
            }
            cfg.copy(
                radiusScale = radiusScale ?: cfg.radiusScale,
                twistScale = twistScale ?: cfg.twistScale,
                swirlCount = nextCount,
                seed = nextSeed,
                anchors = nextAnchors,
                opacity = opacity ?: cfg.opacity,
            )
        }
    }

    fun randomizeSwirlSeed() {
        val seed = _uiState.value.effects.filterIsInstance<VortexSwirlConfig>().firstOrNull()?.seed ?: 42
        val nextSeed = (seed * 1664525 + 1013904223) and 0x7FFF
        updateSwirlParams(seed = nextSeed)
    }

    fun addSwirlAnchor(cx: Float, cy: Float) {
        updateEffect<VortexSwirlConfig> { cfg ->
            if (cfg.anchors.size >= SwirlAnchorGenerator.MAX_SWIRLS) return@updateEffect cfg
            val sign = if (cfg.anchors.size % 2 == 0) 1f else -1f
            val updated = cfg.anchors + SwirlAnchor(
                cx = cx.coerceIn(0.02f, 0.98f),
                cy = cy.coerceIn(0.02f, 0.98f),
                radius = 0.22f,
                strength = sign * 2.4f,
            )
            cfg.copy(anchors = updated, swirlCount = updated.size)
        }
    }

    fun moveSwirlAnchor(index: Int, cx: Float, cy: Float) {
        updateEffect<VortexSwirlConfig> { cfg ->
            if (index !in cfg.anchors.indices) return@updateEffect cfg
            val updated = cfg.anchors.toMutableList()
            updated[index] = updated[index].copy(
                cx = cx.coerceIn(0.02f, 0.98f),
                cy = cy.coerceIn(0.02f, 0.98f),
            )
            cfg.copy(anchors = updated)
        }
    }

    fun removeSwirlAnchor(index: Int) {
        updateEffect<VortexSwirlConfig> { cfg ->
            if (index !in cfg.anchors.indices) return@updateEffect cfg
            val updated = cfg.anchors.toMutableList().apply { removeAt(index) }
            cfg.copy(anchors = updated, swirlCount = updated.size)
        }
    }

    // --- Constructivism / Low-Poly updates ---

    fun updateConstructivismParams(
        colorMode: ConstructivismColorMode? = null,
        shapeScale: Float? = null,
        diagonalAngleDeg: Float? = null,
        beamIntensity: Float? = null,
        posterGrain: Float? = null,
        focalX: Float? = null,
        focalY: Float? = null,
        opacity: Float? = null,
    ) {
        updateEffect<ConstructivismConfig> { cfg ->
            cfg.copy(
                colorMode = colorMode ?: cfg.colorMode,
                shapeScale = shapeScale ?: cfg.shapeScale,
                diagonalAngleDeg = diagonalAngleDeg ?: cfg.diagonalAngleDeg,
                beamIntensity = beamIntensity ?: cfg.beamIntensity,
                posterGrain = posterGrain ?: cfg.posterGrain,
                focalX = focalX?.coerceIn(0.05f, 0.95f) ?: cfg.focalX,
                focalY = focalY?.coerceIn(0.05f, 0.95f) ?: cfg.focalY,
                opacity = opacity ?: cfg.opacity,
            )
        }
    }

    // --- Post-Impressionism (Kuwahara) updates ---

    fun updateKuwaharaParams(
        brushRadius: Float? = null,
        eccentricity: Float? = null,
        sharpness: Float? = null,
        flowSwirl: Float? = null,
        paintTexture: Float? = null,
        opacity: Float? = null,
    ) {
        updateEffect<KuwaharaConfig> { cfg ->
            cfg.copy(
                brushRadius = brushRadius ?: cfg.brushRadius,
                eccentricity = eccentricity ?: cfg.eccentricity,
                sharpness = sharpness ?: cfg.sharpness,
                flowSwirl = flowSwirl ?: cfg.flowSwirl,
                paintTexture = paintTexture ?: cfg.paintTexture,
                opacity = opacity ?: cfg.opacity,
            )
        }
    }

    fun updateCubismParams(
        mode: CubismMode? = null,
        palette: CubismPalette? = null,
        facetSize: Float? = null,
        fractureShift: Float? = null,
        angleJitter: Float? = null,
        edgeInk: Float? = null,
        planeShading: Float? = null,
        brushTexture: Float? = null,
        opacity: Float? = null,
    ) {
        updateEffect<CubismConfig> { cfg ->
            cfg.copy(
                mode = mode ?: cfg.mode,
                palette = palette ?: cfg.palette,
                facetSize = facetSize ?: cfg.facetSize,
                fractureShift = fractureShift ?: cfg.fractureShift,
                angleJitter = angleJitter ?: cfg.angleJitter,
                edgeInk = edgeInk ?: cfg.edgeInk,
                planeShading = planeShading ?: cfg.planeShading,
                brushTexture = brushTexture ?: cfg.brushTexture,
                opacity = opacity ?: cfg.opacity,
            )
        }
    }

    fun updateClothWarpParams(
        mode: ClothWarpMode? = null,
        layerOrder: ClothWarpLayerOrder? = null,
        pullStrength: Float? = null,
        clothRadius: Float? = null,
        foldCount: Float? = null,
        foldSheen: Float? = null,
        refraction: Float? = null,
        radialTwist: Float? = null,
        opacity: Float? = null,
    ) {
        updateEffect<ClothWarpConfig> { cfg ->
            cfg.copy(
                mode = mode ?: cfg.mode,
                layerOrder = layerOrder ?: cfg.layerOrder,
                pullStrength = pullStrength ?: cfg.pullStrength,
                clothRadius = clothRadius ?: cfg.clothRadius,
                foldCount = foldCount ?: cfg.foldCount,
                foldSheen = foldSheen ?: cfg.foldSheen,
                refraction = refraction ?: cfg.refraction,
                radialTwist = radialTwist ?: cfg.radialTwist,
                opacity = opacity ?: cfg.opacity,
            )
        }
    }

    fun selectClothWarpPoint(index: Int) {
        val pts = _uiState.value.effects.filterIsInstance<ClothWarpConfig>().firstOrNull()?.points ?: return
        if (index in pts.indices) {
            _uiState.update { it.copy(selectedClothPointIndex = index) }
        }
    }

    fun addClothWarpPoint(grabX: Float? = null, grabY: Float? = null) {
        var nextIdx = 0
        updateEffect<ClothWarpConfig> { cfg ->
            if (cfg.points.size >= ClothWarpConfig.MAX_POINTS) return@updateEffect cfg
            val gx = (grabX ?: (0.28f + (cfg.points.size * 0.14f) % 0.48f)).coerceIn(0.06f, 0.94f)
            val gy = (grabY ?: (0.62f - (cfg.points.size * 0.11f) % 0.36f)).coerceIn(0.06f, 0.94f)
            val dirX = if (gx < 0.55f) 0.24f else -0.24f
            val dirY = if (gy > 0.35f) -0.22f else 0.22f
            val newPt = ClothWarpPoint(
                grabX = gx,
                grabY = gy,
                pullX = (gx + dirX).coerceIn(0.06f, 0.94f),
                pullY = (gy + dirY).coerceIn(0.06f, 0.94f),
                ctrlX = (gx + dirX * 0.5f - dirY * 0.35f).coerceIn(0.06f, 0.94f),
                ctrlY = (gy + dirY * 0.5f + dirX * 0.35f).coerceIn(0.06f, 0.94f),
            )
            val updated = cfg.points + newPt
            nextIdx = updated.lastIndex
            cfg.copy(points = updated)
        }
        _uiState.update { it.copy(selectedClothPointIndex = nextIdx) }
    }

    fun moveClothWarpPoint(index: Int, isGrab: Boolean, x: Float, y: Float) {
        updateEffect<ClothWarpConfig> { cfg ->
            if (index !in cfg.points.indices) return@updateEffect cfg
            val cx = x.coerceIn(0.03f, 0.97f)
            val cy = y.coerceIn(0.03f, 0.97f)
            val updated = cfg.points.toMutableList()
            updated[index] = if (isGrab) {
                updated[index].copy(grabX = cx, grabY = cy)
            } else {
                updated[index].copy(pullX = cx, pullY = cy)
            }
            cfg.copy(points = updated)
        }
        _uiState.update { it.copy(selectedClothPointIndex = index) }
    }

    fun moveClothWarpControlPoint(index: Int, isSecond: Boolean, x: Float, y: Float) {
        updateEffect<ClothWarpConfig> { cfg ->
            if (index !in cfg.points.indices) return@updateEffect cfg
            val cx = x.coerceIn(0.03f, 0.97f)
            val cy = y.coerceIn(0.03f, 0.97f)
            val updated = cfg.points.toMutableList()
            updated[index] = if (isSecond) {
                updated[index].copy(ctrl2X = cx, ctrl2Y = cy)
            } else {
                updated[index].copy(ctrlX = cx, ctrlY = cy)
            }
            cfg.copy(points = updated)
        }
        _uiState.update { it.copy(selectedClothPointIndex = index) }
    }

    fun updateClothWarpPointScale(
        index: Int,
        radiusScale: Float? = null,
        strengthScale: Float? = null,
    ) {
        updateEffect<ClothWarpConfig> { cfg ->
            if (index !in cfg.points.indices) return@updateEffect cfg
            val updated = cfg.points.toMutableList()
            updated[index] = updated[index].copy(
                radiusScale = radiusScale?.coerceIn(0.35f, 2.0f) ?: updated[index].radiusScale,
                strengthScale = strengthScale?.coerceIn(0.25f, 2.0f) ?: updated[index].strengthScale,
            )
            cfg.copy(points = updated)
        }
    }

    fun removeClothWarpPoint(index: Int) {
        var clampedSel = 0
        updateEffect<ClothWarpConfig> { cfg ->
            if (cfg.points.size <= 1 || index !in cfg.points.indices) return@updateEffect cfg
            val updated = cfg.points.toMutableList().apply { removeAt(index) }
            clampedSel = (_uiState.value.selectedClothPointIndex).coerceIn(0, updated.lastIndex)
            cfg.copy(points = updated)
        }
        _uiState.update { it.copy(selectedClothPointIndex = clampedSel) }
    }

    fun updateBlockyReliefParams(
        heightMode: BlockHeightMode? = null,
        legoStuds: Boolean? = null,
        gridDensity: Float? = null,
        elevation: Float? = null,
        shadowDepth: Float? = null,
        bevelStrength: Float? = null,
        heightJitter: Float? = null,
        lightAngleDeg: Float? = null,
        seed: Int? = null,
        opacity: Float? = null,
    ) {
        updateEffect<BlockyReliefConfig> { cfg ->
            cfg.copy(
                heightMode = heightMode ?: cfg.heightMode,
                legoStuds = legoStuds ?: cfg.legoStuds,
                gridDensity = gridDensity ?: cfg.gridDensity,
                elevation = elevation ?: cfg.elevation,
                shadowDepth = shadowDepth ?: cfg.shadowDepth,
                bevelStrength = bevelStrength ?: cfg.bevelStrength,
                heightJitter = heightJitter ?: cfg.heightJitter,
                lightAngleDeg = lightAngleDeg ?: cfg.lightAngleDeg,
                seed = seed ?: cfg.seed,
                opacity = opacity ?: cfg.opacity,
            )
        }
    }

    fun randomizeBlockySeed() {
        val seed = _uiState.value.effects.filterIsInstance<BlockyReliefConfig>().firstOrNull()?.seed ?: 23
        val nextSeed = (seed * 1664525 + 1013904223) and 0x7FFF
        updateBlockyReliefParams(seed = nextSeed)
    }

    fun updateMangaParams(
        colorMode: MangaColorMode? = null,
        inkWeight: Float? = null,
        screentoneDensity: Float? = null,
        shadowDepth: Float? = null,
        speedLines: Float? = null,
        focusX: Float? = null,
        focusY: Float? = null,
        opacity: Float? = null,
    ) {
        updateEffect<MangaConfig> { cfg ->
            cfg.copy(
                colorMode = colorMode ?: cfg.colorMode,
                inkWeight = inkWeight ?: cfg.inkWeight,
                screentoneDensity = screentoneDensity ?: cfg.screentoneDensity,
                shadowDepth = shadowDepth ?: cfg.shadowDepth,
                speedLines = speedLines ?: cfg.speedLines,
                focusX = focusX?.coerceIn(0.05f, 0.95f) ?: cfg.focusX,
                focusY = focusY?.coerceIn(0.05f, 0.95f) ?: cfg.focusY,
                opacity = opacity ?: cfg.opacity,
            )
        }
    }

    fun updateFauvismParams(
        brushScale: Float? = null,
        simplification: Float? = null,
        contourStrength: Float? = null,
        canvasTexture: Float? = null,
        colorWildness: Float? = null,
        hueShiftDeg: Float? = null,
        opacity: Float? = null,
    ) {
        updateEffect<FauvismConfig> { cfg ->
            cfg.copy(
                brushScale = brushScale ?: cfg.brushScale,
                simplification = simplification ?: cfg.simplification,
                contourStrength = contourStrength ?: cfg.contourStrength,
                canvasTexture = canvasTexture ?: cfg.canvasTexture,
                colorWildness = colorWildness ?: cfg.colorWildness,
                hueShiftDeg = hueShiftDeg ?: cfg.hueShiftDeg,
                opacity = opacity ?: cfg.opacity,
            )
        }
    }

    fun updatePointillismParams(
        dotSize: Float? = null,
        density: Float? = null,
        colorSeparation: Float? = null,
        canvasTooth: Float? = null,
        opacity: Float? = null,
    ) {
        updateEffect<PointillismConfig> { cfg ->
            cfg.copy(
                dotSize = dotSize ?: cfg.dotSize,
                density = density ?: cfg.density,
                colorSeparation = colorSeparation ?: cfg.colorSeparation,
                canvasTooth = canvasTooth ?: cfg.canvasTooth,
                opacity = opacity ?: cfg.opacity,
            )
        }
    }

    fun updateShatteredGlassParams(
        mode: ShatteredGlassMode? = null,
        shardDensity: Float? = null,
        shiftStrength: Float? = null,
        crackHighlight: Float? = null,
        fragmentVariation: Float? = null,
        depthRefraction: Float? = null,
        seed: Int? = null,
        impactX: Float? = null,
        impactY: Float? = null,
        gapSpread: Float? = null,
        backdropColorArgb: Long? = null,
        useBackdropImage: Boolean? = null,
        opacity: Float? = null,
    ) {
        updateEffect<ShatteredGlassConfig> { cfg ->
            val updatedImpacts = if (impactX != null || impactY != null) {
                val base = cfg.impactPoints.ifEmpty { listOf(ShatterImpactPoint(cfg.impactX, cfg.impactY)) }.toMutableList()
                base[0] = base[0].copy(
                    x = impactX?.coerceIn(0.05f, 0.95f) ?: base[0].x,
                    y = impactY?.coerceIn(0.05f, 0.95f) ?: base[0].y,
                )
                base
            } else {
                cfg.impactPoints
            }
            cfg.copy(
                mode = mode ?: cfg.mode,
                shardDensity = shardDensity ?: cfg.shardDensity,
                shiftStrength = shiftStrength ?: cfg.shiftStrength,
                crackHighlight = crackHighlight ?: cfg.crackHighlight,
                fragmentVariation = fragmentVariation ?: cfg.fragmentVariation,
                depthRefraction = depthRefraction ?: cfg.depthRefraction,
                seed = seed ?: cfg.seed,
                impactX = impactX?.coerceIn(0.05f, 0.95f) ?: cfg.impactX,
                impactY = impactY?.coerceIn(0.05f, 0.95f) ?: cfg.impactY,
                impactPoints = updatedImpacts,
                gapSpread = gapSpread ?: cfg.gapSpread,
                backdropColorArgb = backdropColorArgb ?: cfg.backdropColorArgb,
                useBackdropImage = useBackdropImage ?: cfg.useBackdropImage,
                opacity = opacity ?: cfg.opacity,
            )
        }
    }

    fun addShatterImpact(x: Float, y: Float) {
        updateEffect<ShatteredGlassConfig> { cfg ->
            val list = cfg.impactPoints.ifEmpty { listOf(ShatterImpactPoint(cfg.impactX, cfg.impactY)) }
            if (list.size >= ShatteredGlassConfig.MAX_IMPACTS) return@updateEffect cfg
            cfg.copy(impactPoints = list + ShatterImpactPoint(x.coerceIn(0.05f, 0.95f), y.coerceIn(0.05f, 0.95f), 0.92f))
        }
    }

    fun moveShatterImpact(index: Int, x: Float, y: Float) {
        updateEffect<ShatteredGlassConfig> { cfg ->
            val list = cfg.impactPoints.ifEmpty { listOf(ShatterImpactPoint(cfg.impactX, cfg.impactY)) }.toMutableList()
            if (index !in list.indices) return@updateEffect cfg
            val cx = x.coerceIn(0.04f, 0.96f)
            val cy = y.coerceIn(0.04f, 0.96f)
            list[index] = list[index].copy(x = cx, y = cy)
            cfg.copy(impactX = list.first().x, impactY = list.first().y, impactPoints = list)
        }
    }

    fun removeShatterImpact(index: Int) {
        updateEffect<ShatteredGlassConfig> { cfg ->
            val list = cfg.impactPoints.toMutableList()
            if (list.size <= 1 || index !in list.indices) return@updateEffect cfg
            list.removeAt(index)
            cfg.copy(impactX = list.first().x, impactY = list.first().y, impactPoints = list)
        }
    }

    fun loadShatterBackdrop(uri: Uri) {
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                runCatching {
                    ImageDecoderHelper.decodeForPreview(appContext, uri, maxLongEdge = 1440).bitmap
                }.getOrNull()
            }
            if (bmp != null) {
                _uiState.update { state ->
                    val nextEffects = state.effects.map { eff ->
                        if (eff is ShatteredGlassConfig) eff.copy(useBackdropImage = true) else eff
                    }
                    state.copy(
                        shatterBackdropUri = uri,
                        shatterBackdropBitmap = bmp,
                        effects = nextEffects,
                        hasUnsavedEdits = true,
                        snackbarMessage = "Loaded shatter backdrop image",
                    )
                }
            } else {
                _uiState.update { it.copy(snackbarMessage = "Could not load backdrop image") }
            }
        }
    }

    fun clearShatterBackdrop() {
        _uiState.update { state ->
            val nextEffects = state.effects.map { eff ->
                if (eff is ShatteredGlassConfig) eff.copy(useBackdropImage = false) else eff
            }
            state.copy(
                shatterBackdropUri = null,
                shatterBackdropBitmap = null,
                effects = nextEffects,
                hasUnsavedEdits = true,
            )
        }
    }

    // --- Generic updater & canvas gesture handlers for v2 styles ---

    fun updateActiveEffect(transform: (EffectConfig) -> EffectConfig) {
        _uiState.update { state ->
            state.copy(
                effects = state.effects.map(transform),
                activePresetId = "custom",
                hasUnsavedEdits = true,
            )
        }
    }

    fun moveSandevistanPoint(which: Int, x: Float, y: Float) {
        val cx = x.coerceIn(0.04f, 0.96f)
        val cy = y.coerceIn(0.04f, 0.96f)
        updateEffect<SandevistanConfig> { cfg ->
            val pts = cfg.curvePoints.toMutableList()
            if (which in pts.indices) {
                pts[which] = CurvePoint(cx, cy)
            }
            cfg.copy(
                startX = pts.firstOrNull()?.x ?: cfg.startX,
                startY = pts.firstOrNull()?.y ?: cfg.startY,
                ctrlX = pts.getOrNull(pts.size / 2)?.x ?: cfg.ctrlX,
                ctrlY = pts.getOrNull(pts.size / 2)?.y ?: cfg.ctrlY,
                endX = pts.lastOrNull()?.x ?: cfg.endX,
                endY = pts.lastOrNull()?.y ?: cfg.endY,
                curvePoints = pts,
            )
        }
    }

    fun addSlashLine(x: Float, y: Float) {
        updateEffect<SpatialSlashConfig> { cfg ->
            if (cfg.slashes.size >= SpatialSlashConfig.MAX_SLASHES) return@updateEffect cfg
            val cx = x.coerceIn(0.15f, 0.85f)
            val cy = y.coerceIn(0.15f, 0.85f)
            cfg.copy(slashes = cfg.slashes + SlashLine((cx - 0.25f).coerceIn(0.05f, 0.95f), (cy + 0.18f).coerceIn(0.05f, 0.95f), (cx + 0.25f).coerceIn(0.05f, 0.95f), (cy - 0.18f).coerceIn(0.05f, 0.95f)))
        }
    }

    fun moveSlashEndpoint(slashIndex: Int, isStart: Boolean, x: Float, y: Float) {
        val cx = x.coerceIn(0.03f, 0.97f)
        val cy = y.coerceIn(0.03f, 0.97f)
        updateEffect<SpatialSlashConfig> { cfg ->
            if (slashIndex !in cfg.slashes.indices) return@updateEffect cfg
            val list = cfg.slashes.toMutableList()
            list[slashIndex] = if (isStart) list[slashIndex].copy(x1 = cx, y1 = cy) else list[slashIndex].copy(x2 = cx, y2 = cy)
            cfg.copy(slashes = list)
        }
    }

    fun removeSlashLine(index: Int) {
        updateEffect<SpatialSlashConfig> { cfg ->
            if (cfg.slashes.size <= 1 || index !in cfg.slashes.indices) return@updateEffect cfg
            cfg.copy(slashes = cfg.slashes.toMutableList().apply { removeAt(index) })
        }
    }

    fun addSingularityAnchor(x: Float, y: Float) {
        updateEffect<SingularityConfig> { cfg ->
            if (cfg.anchors.size >= SingularityConfig.MAX_ANCHORS) return@updateEffect cfg
            cfg.copy(anchors = cfg.anchors + SingularityAnchor(x.coerceIn(0.05f, 0.95f), y.coerceIn(0.05f, 0.95f)))
        }
    }

    fun moveSingularityAnchor(index: Int, x: Float, y: Float) {
        updateEffect<SingularityConfig> { cfg ->
            if (index !in cfg.anchors.indices) return@updateEffect cfg
            val list = cfg.anchors.toMutableList()
            list[index] = list[index].copy(x = x.coerceIn(0.04f, 0.96f), y = y.coerceIn(0.04f, 0.96f))
            cfg.copy(anchors = list)
        }
    }

    fun removeSingularityAnchor(index: Int) {
        updateEffect<SingularityConfig> { cfg ->
            if (cfg.anchors.size <= 1 || index !in cfg.anchors.indices) return@updateEffect cfg
            cfg.copy(anchors = cfg.anchors.toMutableList().apply { removeAt(index) })
        }
    }

    fun moveCenterHandle(x: Float, y: Float) {
        val cx = x.coerceIn(0.05f, 0.95f)
        val cy = y.coerceIn(0.05f, 0.95f)
        updateActiveEffect { eff ->
            when (eff) {
                is PortalRippleConfig -> eff.copy(centerX = cx, centerY = cy)
                is MirrorDimensionConfig -> eff.copy(centerX = cx, centerY = cy)
                is ImpactFramesConfig -> eff.copy(focusX = cx, focusY = cy)
                else -> eff
            }
        }
    }

    fun randomizeShatteredSeed() {
        val seed = _uiState.value.effects.filterIsInstance<ShatteredGlassConfig>().firstOrNull()?.seed ?: 17
        val nextSeed = (seed * 1664525 + 1013904223) and 0x7FFF
        updateShatteredGlassParams(seed = nextSeed)
    }

    fun updateStainedGlassParams(
        cellSize: Float? = null,
        groutWidth: Float? = null,
        glassLuminance: Float? = null,
        jitter: Float? = null,
        opacity: Float? = null,
    ) {
        updateEffect<StainedGlassConfig> { cfg ->
            cfg.copy(
                cellSize = cellSize ?: cfg.cellSize,
                groutWidth = groutWidth ?: cfg.groutWidth,
                glassLuminance = glassLuminance ?: cfg.glassLuminance,
                jitter = jitter ?: cfg.jitter,
                opacity = opacity ?: cfg.opacity,
            )
        }
    }

    fun updateLutGradeParams(
        lutId: String? = null,
        clearCustomUri: Boolean = false,
        intensity: Float? = null,
        opacity: Float? = null,
    ) {
        _uiState.update { state ->
            val existing = state.effects.filterIsInstance<LutGradeConfig>().firstOrNull()
            val nextEffects = if (existing != null) {
                state.effects.map { eff ->
                    if (eff is LutGradeConfig) {
                        eff.copy(
                            lutId = lutId ?: eff.lutId,
                            customLutUri = if (clearCustomUri) null else eff.customLutUri,
                            intensity = intensity ?: eff.intensity,
                            opacity = opacity ?: eff.opacity,
                        )
                    } else eff
                }
            } else {
                state.effects + LutGradeConfig(
                    lutId = lutId ?: LutGradeConfig.BUILTIN_LUT_STARRY,
                    intensity = intensity ?: 0.85f,
                    opacity = opacity ?: 1f,
                )
            }
            state.copy(effects = nextEffects, activePresetId = "custom", hasUnsavedEdits = true)
        }
    }

    fun toggleStackedLut(enabled: Boolean) {
        _uiState.update { state ->
            val withoutLut = state.effects.filterNot { it is LutGradeConfig }
            val nextEffects = if (enabled) {
                val existing = state.effects.filterIsInstance<LutGradeConfig>().firstOrNull()
                withoutLut + (existing ?: LutGradeConfig())
            } else {
                withoutLut
            }
            state.copy(effects = nextEffects, activePresetId = "custom", hasUnsavedEdits = true)
        }
    }

    fun onCustomLutPicked(uri: Uri) {
        customLutJob?.cancel()
        customLutJob = viewModelScope.launch {
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    runCatching {
                        appContext.contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    }
                    appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        CubeLutParser.parse(stream)
                    } ?: error("Cannot read .cube file")
                }
            }
            parsed.onSuccess { lut ->
                _uiState.update { state ->
                    val existing = state.effects.filterIsInstance<LutGradeConfig>().firstOrNull()
                    val updatedLut = (existing ?: LutGradeConfig()).copy(
                        customLutUri = uri.toString(),
                        enabled = true,
                    )
                    val nextEffects = state.effects.filterNot { it is LutGradeConfig } + updatedLut
                    state.copy(
                        effects = nextEffects,
                        activePresetId = "custom",
                        hasUnsavedEdits = true,
                        snackbarMessage = "Loaded ${lut.size}³ LUT: ${lut.title}",
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(snackbarMessage = "Invalid .cube LUT: ${err.message}")
                }
            }
        }
    }

    // --- Export flow ---

    fun openExportSheet() {
        refreshSafFolder()
        // Auto-freeze animated rain onto the exact currently visible frame for WYSIWYG export
        val animOff = latestRainAnimOffsetSec
        _uiState.update { state ->
            val frozenEffects = if (animOff != 0f) {
                state.effects.map { eff ->
                    if (eff is RainWindowConfig && eff.animatePreview) {
                        val nextPhase = (eff.flowPhase + animOff) % 100f
                        eff.copy(flowPhase = if (nextPhase < 0f) nextPhase + 100f else nextPhase, animatePreview = false)
                    } else eff
                }
            } else state.effects
            latestRainAnimOffsetSec = 0f
            state.copy(
                effects = frozenEffects,
                exportSheetVisible = true,
                exportProgress = ExportProgress.Idle,
            )
        }
    }

    fun onRainAnimOffsetUpdated(offsetSec: Float) {
        latestRainAnimOffsetSec = offsetSec
    }

    fun updateSlitScanFromCanvas(scanOffset: Float, angleDeg: Float? = null) {
        updateEffect<SlitScanConfig> { cfg ->
            cfg.copy(
                scanOffset = scanOffset.coerceIn(0.05f, 0.95f),
                angleDeg = angleDeg?.let { ((it % 360f) + 360f) % 360f } ?: cfg.angleDeg,
            )
        }
    }

    // --- Interactive Tiled Filter ---

    fun onTapInteractiveTile(col: Int, row: Int) {
        val state = _uiState.value
        val cfg = state.effects.filterIsInstance<InteractiveTilesConfig>().firstOrNull() ?: return
        val key = InteractiveTilesLogic.tileKey(col, row)
        if (state.tileTapSelectOnly) {
            _uiState.update { it.copy(selectedTileKey = key) }
            return
        }
        val nextCfg = InteractiveTilesLogic.tapTile(cfg, col, row, selectOnly = false)
        tileHistory.pushSnapshot(cfg)
        commitInteractiveTiles(nextCfg, selectedKey = key)
    }

    fun toggleTileTapSelectOnly() {
        _uiState.update { it.copy(tileTapSelectOnly = !it.tileTapSelectOnly) }
    }

    fun setSelectedTileTreatment(treatment: TileTreatment) {
        val state = _uiState.value
        val key = state.selectedTileKey ?: return
        val cfg = state.effects.filterIsInstance<InteractiveTilesConfig>().firstOrNull() ?: return
        val currentCell = InteractiveTilesLogic.cellStateFor(cfg, key)
        if (currentCell.treatment == treatment) return
        if (treatment == TileTreatment.FILTER &&
            !InteractiveTilesLogic.canAssignFilterKind(cfg, key, currentCell.filterKind)
        ) {
            _uiState.update {
                it.copy(snackbarMessage = "Up to ${InteractiveTilesLogic.MAX_EXTERNAL_SLOTS} Artperture presets can be mixed at once")
            }
            return
        }
        tileHistory.pushSnapshot(cfg)
        val nextCfg = InteractiveTilesLogic.updateTile(cfg, key) { it.copy(treatment = treatment) }
        commitInteractiveTiles(nextCfg, selectedKey = key)
    }

    fun setSelectedTileFlatColor(argb: Long) {
        val state = _uiState.value
        val key = state.selectedTileKey ?: return
        val cfg = state.effects.filterIsInstance<InteractiveTilesConfig>().firstOrNull() ?: return
        tileHistory.pushSnapshot(cfg)
        val nextCfg = InteractiveTilesLogic.updateTile(cfg, key) {
            it.copy(treatment = TileTreatment.FLAT_COLOR, flatColorArgb = argb)
        }.copy(
            defaultFlatColorArgb = argb,
            recentColorsArgb = InteractiveTilesLogic.pushRecentColor(cfg.recentColorsArgb, argb),
        )
        commitInteractiveTiles(nextCfg, selectedKey = key)
    }

    fun setSelectedTileFilterKind(kind: TileFilterKind) {
        val state = _uiState.value
        val key = state.selectedTileKey ?: return
        val cfg = state.effects.filterIsInstance<InteractiveTilesConfig>().firstOrNull() ?: return
        if (!InteractiveTilesLogic.canAssignFilterKind(cfg, key, kind)) {
            _uiState.update {
                it.copy(snackbarMessage = "Up to ${InteractiveTilesLogic.MAX_EXTERNAL_SLOTS} Artperture presets can be mixed at once")
            }
            return
        }
        tileHistory.pushSnapshot(cfg)
        val nextCfg = InteractiveTilesLogic.updateTile(cfg, key) {
            it.copy(treatment = TileTreatment.FILTER, filterKind = kind)
        }.copy(defaultFilterKind = kind)
        commitInteractiveTiles(nextCfg, selectedKey = key)
    }

    fun setSelectedTileFilterStrength(strength: Float) {
        val state = _uiState.value
        val key = state.selectedTileKey ?: return
        val cfg = state.effects.filterIsInstance<InteractiveTilesConfig>().firstOrNull() ?: return
        val clamped = strength.coerceIn(0f, 1f)
        val nextCfg = InteractiveTilesLogic.updateTile(cfg, key) {
            it.copy(filterStrength = clamped)
        }
        commitInteractiveTiles(nextCfg, selectedKey = key)
    }

    fun resetSelectedTile() {
        val state = _uiState.value
        val key = state.selectedTileKey ?: return
        val cfg = state.effects.filterIsInstance<InteractiveTilesConfig>().firstOrNull() ?: return
        if (key !in cfg.tiles) return
        tileHistory.pushSnapshot(cfg)
        val nextCfg = InteractiveTilesLogic.resetTile(cfg, key)
        commitInteractiveTiles(nextCfg, selectedKey = key)
    }

    fun fillUneditedTiles() {
        val state = _uiState.value
        val key = state.selectedTileKey ?: return
        val cfg = state.effects.filterIsInstance<InteractiveTilesConfig>().firstOrNull() ?: return
        val template = InteractiveTilesLogic.cellStateFor(cfg, key)
        if (template.treatment == TileTreatment.ORIGINAL) return
        val bmp = state.previewBitmap
        val (cols, rows) = InteractiveTilesLogic.effectiveGridDims(
            cfg,
            bmp?.width ?: state.originalWidth,
            bmp?.height ?: state.originalHeight,
        )
        tileHistory.pushSnapshot(cfg)
        val nextCfg = InteractiveTilesLogic.fillUneditedTiles(cfg, cols, rows, template)
        commitInteractiveTiles(nextCfg, selectedKey = key)
    }

    fun resetAllTiles() {
        val state = _uiState.value
        val cfg = state.effects.filterIsInstance<InteractiveTilesConfig>().firstOrNull() ?: return
        if (cfg.tiles.isEmpty()) return
        tileHistory.pushSnapshot(cfg)
        val nextCfg = InteractiveTilesLogic.resetAllTiles(cfg)
        commitInteractiveTiles(nextCfg, selectedKey = null)
    }

    fun updateInteractiveTilesGrid(
        columns: Int? = null,
        rows: Int? = null,
        proportionMode: TileProportionMode? = null,
        showBorders: Boolean? = null,
        gutterWidth: Float? = null,
        borderColorArgb: Long? = null,
        opacity: Float? = null,
    ) {
        val cfg = _uiState.value.effects.filterIsInstance<InteractiveTilesConfig>().firstOrNull() ?: return
        val isDiscrete = proportionMode != null || showBorders != null || borderColorArgb != null
        if (isDiscrete) {
            tileHistory.pushSnapshot(cfg)
        }
        val nextCfg = cfg.copy(
            columns = columns?.coerceIn(InteractiveTilesLogic.MIN_GRID, InteractiveTilesLogic.MAX_GRID) ?: cfg.columns,
            rows = rows?.coerceIn(InteractiveTilesLogic.MIN_GRID, InteractiveTilesLogic.MAX_GRID) ?: cfg.rows,
            proportionMode = proportionMode ?: cfg.proportionMode,
            showBorders = showBorders ?: cfg.showBorders,
            gutterWidth = gutterWidth?.coerceIn(0f, 0.08f) ?: cfg.gutterWidth,
            borderColorArgb = borderColorArgb ?: cfg.borderColorArgb,
            opacity = opacity?.coerceIn(0f, 1f) ?: cfg.opacity,
        )
        commitInteractiveTiles(nextCfg, selectedKey = _uiState.value.selectedTileKey)
    }

    fun undoTileEdit() {
        val state = _uiState.value
        val cfg = state.effects.filterIsInstance<InteractiveTilesConfig>().firstOrNull() ?: return
        val restored = tileHistory.undo(cfg) ?: return
        commitInteractiveTiles(restored, selectedKey = state.selectedTileKey)
    }

    fun redoTileEdit() {
        val state = _uiState.value
        val cfg = state.effects.filterIsInstance<InteractiveTilesConfig>().firstOrNull() ?: return
        val restored = tileHistory.redo(cfg) ?: return
        commitInteractiveTiles(restored, selectedKey = state.selectedTileKey)
    }

    private fun commitInteractiveTiles(
        nextCfg: InteractiveTilesConfig,
        selectedKey: String?,
    ) {
        _uiState.update { state ->
            val nextEffects = state.effects.map { eff ->
                if (eff is InteractiveTilesConfig) nextCfg else eff
            }
            state.copy(
                effects = nextEffects,
                selectedTileKey = selectedKey,
                canUndoTile = tileHistory.canUndo,
                canRedoTile = tileHistory.canRedo,
                activePresetId = "custom",
                hasUnsavedEdits = true,
            )
        }
    }

    fun dismissExportSheet() {
        if (_uiState.value.exportProgress is ExportProgress.Rendering ||
            _uiState.value.exportProgress is ExportProgress.Preparing ||
            _uiState.value.exportProgress is ExportProgress.WritingExif ||
            _uiState.value.exportProgress is ExportProgress.SavingToSaf
        ) {
            return
        }
        _uiState.update { it.copy(exportSheetVisible = false, exportProgress = ExportProgress.Idle) }
    }

    fun selectExportQuality(quality: JpegQuality) {
        _uiState.update { it.copy(exportQuality = quality) }
    }

    fun startExport() {
        if (exportJob?.isActive == true) return
        val state = _uiState.value
        val sourceUri = state.sourceUri ?: return
        exportJob = viewModelScope.launch {
            runCatching {
                exportRepository.exportToSaf(
                    sourceUri = sourceUri,
                    sourceDisplayName = state.displayName,
                    effects = state.effects,
                    maskData = state.maskData,
                    layerMapData = state.layerMapData,
                    secondaryBackdropUri = state.shatterBackdropUri,
                    appliedStages = state.appliedStages,
                    quality = state.exportQuality,
                ) { progress ->
                    _uiState.update { it.copy(exportProgress = progress) }
                }
            }.onSuccess { fileName ->
                _uiState.update {
                    it.copy(
                        exportProgress = ExportProgress.Success(fileName),
                        exportSheetVisible = false,
                        hasUnsavedEdits = false,
                        snackbarMessage = "Exported $fileName",
                    )
                }
            }.onFailure { err ->
                val needsRepick = err is SafDestinationUnavailableException
                _uiState.update {
                    it.copy(
                        exportProgress = ExportProgress.Error(
                            message = err.message ?: "Export failed",
                            needsFolderRepick = needsRepick,
                        )
                    )
                }
            }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private inline fun <reified T : EffectConfig> updateEffect(transform: (T) -> T) {
        _uiState.update { state ->
            val nextEffects = state.effects.map { eff ->
                if (eff is T) transform(eff) else eff
            }
            state.copy(effects = nextEffects, activePresetId = "custom", hasUnsavedEdits = true)
        }
    }

    override fun onCleared() {
        super.onCleared()
        loadPhotoJob?.cancel()
        maskJob?.cancel()
        layerMapJob?.cancel()
        overlayMaskJob?.cancel()
        autoPlaceJob?.cancel()
        customLutJob?.cancel()
        exportJob?.cancel()
        maskGenerator.markReleased()
        Thread { maskGenerator.release() }.apply {
            isDaemon = true
            start()
        }
    }
}
