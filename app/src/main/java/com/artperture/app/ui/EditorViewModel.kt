package com.artperture.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.artperture.app.domain.PresetCatalog
import com.artperture.app.domain.StyleCategory
import com.artperture.app.domain.SwirlAnchorGenerator
import com.artperture.app.io.CubeLutParser
import com.artperture.app.io.ExportRepository
import com.artperture.app.io.ImageDecoderHelper
import com.artperture.app.io.SafDestinationUnavailableException
import com.artperture.app.io.SafStorageManager
import com.artperture.app.io.UserPresetRepository
import com.artperture.app.ml.ImageMaskGenerator
import com.artperture.app.model.ArtPreset
import com.artperture.app.model.ConstructivismColorMode
import com.artperture.app.model.ConstructivismConfig
import com.artperture.app.model.CubismConfig
import com.artperture.app.model.CubismPalette
import com.artperture.app.model.EffectConfig
import com.artperture.app.model.ExportProgress
import com.artperture.app.model.FauvismConfig
import com.artperture.app.model.JpegQuality
import com.artperture.app.model.KuwaharaConfig
import com.artperture.app.model.LutGradeConfig
import com.artperture.app.model.MaskConfig
import com.artperture.app.model.MaskMode
import com.artperture.app.model.PaperCut3DConfig
import com.artperture.app.model.PaperCutFrame
import com.artperture.app.model.PaperCutLayer
import com.artperture.app.model.PaperCutPalette
import com.artperture.app.model.PointillismConfig
import com.artperture.app.model.ShatteredGlassConfig
import com.artperture.app.model.ShatteredGlassMode
import com.artperture.app.model.StainedGlassConfig
import com.artperture.app.model.SwirlAnchor
import com.artperture.app.model.VortexSwirlConfig
import kotlinx.coroutines.Dispatchers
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
    private var maskJob: Job? = null
    private var layerMapJob: Job? = null

    private val _uiState = MutableStateFlow(
        EditorUiState(safFolderName = safStorageManager.getFolderDisplayName())
    )
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            exportRepository.cleanupStaleCacheFiles()
            val saved = userPresetRepository.listPresets()
            _uiState.update { it.copy(userPresets = saved) }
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
        _uiState.update { it.copy(isLoadingImage = true) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { ImageDecoderHelper.decodeForPreview(appContext, uri) }
            }
            result.onSuccess { decoded ->
                val defaultPreset = PresetCatalog.defaultPreset()
                val oldBitmap = _uiState.value.previewBitmap
                maskJob?.cancel()
                layerMapJob?.cancel()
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
                        effects = defaultPreset.effects,
                        maskConfig = MaskConfig(),
                        maskData = null,
                        layerMapData = null,
                        isComputingMask = false,
                        isComparingOriginal = false,
                        hasUnsavedEdits = false,
                    )
                }
                if (oldBitmap != null && oldBitmap !== decoded.bitmap && !oldBitmap.isRecycled) {
                    oldBitmap.recycle()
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
        _uiState.update {
            it.copy(
                activeStyleId = styleId,
                activePresetId = first.id,
                effects = first.effects,
                hasUnsavedEdits = true,
            )
        }
        recomputePaperCutLayerMap()
    }

    fun selectPreset(preset: ArtPreset) {
        _uiState.update {
            it.copy(
                activeStyleId = preset.styleId,
                activePresetId = preset.id,
                effects = preset.effects,
                maskConfig = preset.mask,
                hasUnsavedEdits = true,
            )
        }
        recomputeMask(autoPlaceSwirls = false)
        recomputePaperCutLayerMap()
    }

    fun resetActiveStyle() {
        val active = _uiState.value.activeStyleId
        val preset = PresetCatalog.presetsForStyle(active).firstOrNull() ?: PresetCatalog.defaultPreset()
        selectPreset(preset)
    }

    fun resetColorAdjustments() {
        _uiState.update { state ->
            val cleaned = state.effects.mapNotNull { eff ->
                when (eff) {
                    is LutGradeConfig -> if (state.activeStyleId == PresetCatalog.STYLE_LUT_GRADE) eff else null
                    is FauvismConfig -> eff.copy(colorWildness = 0f, hueShiftDeg = 0f)
                    is PaperCut3DConfig -> eff.copy(palette = PaperCutPalette.PHOTO_MATTE, frame = PaperCutFrame.NONE)
                    is ConstructivismConfig -> eff.copy(colorMode = ConstructivismColorMode.PHOTO_STRONGEST)
                    is CubismConfig -> eff.copy(palette = CubismPalette.PHOTO_SYNTHETIC)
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

    // --- Selective Masking ---

    fun updateMaskConfig(
        mode: MaskMode? = null,
        featherRadius: Float? = null,
        invert: Boolean? = null,
    ) {
        val prevMode = _uiState.value.maskConfig.mode
        _uiState.update { state ->
            val next = state.maskConfig.copy(
                mode = mode ?: state.maskConfig.mode,
                featherRadius = featherRadius ?: state.maskConfig.featherRadius,
                invert = invert ?: state.maskConfig.invert,
            )
            state.copy(maskConfig = next, activePresetId = "custom", hasUnsavedEdits = true)
        }
        val modeChangedToMasked = mode != null && mode != prevMode && mode != MaskMode.FULL_IMAGE
        recomputeMask(autoPlaceSwirls = modeChangedToMasked)
    }

    fun autoPlaceSwirlsInMask() {
        val state = _uiState.value
        val bmp = state.previewBitmap ?: return
        viewModelScope.launch {
            val provider = withContext(Dispatchers.Default) {
                maskGenerator.anchorWeightProvider(bmp, state.maskData)
            }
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
            _uiState.update { it.copy(maskData = null, isComputingMask = false) }
            return
        }

        _uiState.update { it.copy(isComputingMask = true) }
        maskJob = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                runCatching {
                    val mask = maskGenerator.generateMask(bmp, config)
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

    // --- 3D Paper Cut Layer Management ---

    private fun recomputePaperCutLayerMap() {
        val state = _uiState.value
        val bmp = state.previewBitmap
        val paperCfg = state.effects.filterIsInstance<PaperCut3DConfig>().firstOrNull()
        layerMapJob?.cancel()

        if (bmp == null || paperCfg == null) {
            _uiState.update { it.copy(layerMapData = null) }
            return
        }

        layerMapJob = viewModelScope.launch {
            val map = withContext(Dispatchers.Default) {
                runCatching { maskGenerator.generatePaperCutLayerMap(bmp, paperCfg) }.getOrNull()
            }
            if (map != null) {
                _uiState.update { it.copy(layerMapData = map) }
            }
        }
    }

    fun togglePaperLayerVisibility(layerId: Int) {
        updateEffect<PaperCut3DConfig> { cfg ->
            val updated = cfg.layers.map { l ->
                if (l.id == layerId) l.copy(visible = !l.visible) else l
            }
            cfg.copy(layers = updated)
        }
        recomputePaperCutLayerMap()
    }

    fun movePaperLayer(layerId: Int, deltaOrder: Int) {
        updateEffect<PaperCut3DConfig> { cfg ->
            val sorted = cfg.layers.sortedBy { it.orderIndex }.toMutableList()
            val pos = sorted.indexOfFirst { it.id == layerId }
            val target = (pos + deltaOrder).coerceIn(0, sorted.lastIndex)
            if (pos < 0 || pos == target) return@updateEffect cfg

            val item = sorted.removeAt(pos)
            sorted.add(target, item)
            val reindexed = sorted.mapIndexed { idx, layer -> layer.copy(orderIndex = idx) }
            cfg.copy(layers = reindexed)
        }
        recomputePaperCutLayerMap()
    }

    fun updatePaperLayerDepth(layerId: Int, depthOffset: Float) {
        updateEffect<PaperCut3DConfig> { cfg ->
            val updated = cfg.layers.map { l ->
                if (l.id == layerId) l.copy(depthOffset = depthOffset.coerceIn(-0.4f, 0.4f)) else l
            }
            cfg.copy(layers = updated)
        }
        recomputePaperCutLayerMap()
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

    // --- 3D Paper Cut updates ---

    fun updatePaperCut3DParams(
        palette: PaperCutPalette? = null,
        frame: PaperCutFrame? = null,
        layerCount: Int? = null,
        smoothness: Float? = null,
        shadowDepth: Float? = null,
        layerSpacing: Float? = null,
        edgeSimplification: Float? = null,
        lightAngleDeg: Float? = null,
        paperGrain: Float? = null,
        opacity: Float? = null,
    ) {
        var needsLayerRebuild = false
        updateEffect<PaperCut3DConfig> { cfg ->
            val nextCount = layerCount?.coerceIn(3, 7) ?: cfg.layerCount
            val countChanged = nextCount != cfg.layerCount
            val nextLayers = if (countChanged) PaperCutLayer.defaultLayers(nextCount) else cfg.layers
            if (countChanged || edgeSimplification != null) {
                needsLayerRebuild = true
            }
            cfg.copy(
                palette = palette ?: cfg.palette,
                frame = frame ?: cfg.frame,
                layerCount = nextCount,
                smoothness = smoothness ?: cfg.smoothness,
                shadowDepth = shadowDepth ?: cfg.shadowDepth,
                layerSpacing = layerSpacing ?: cfg.layerSpacing,
                edgeSimplification = edgeSimplification ?: cfg.edgeSimplification,
                lightAngleDeg = lightAngleDeg ?: cfg.lightAngleDeg,
                paperGrain = paperGrain ?: cfg.paperGrain,
                layers = nextLayers,
                opacity = opacity ?: cfg.opacity,
            )
        }
        if (needsLayerRebuild) {
            recomputePaperCutLayerMap()
        }
    }

    fun updateCubismParams(
        palette: CubismPalette? = null,
        facetSize: Float? = null,
        fractureShift: Float? = null,
        angleJitter: Float? = null,
        edgeInk: Float? = null,
        opacity: Float? = null,
    ) {
        updateEffect<CubismConfig> { cfg ->
            cfg.copy(
                palette = palette ?: cfg.palette,
                facetSize = facetSize ?: cfg.facetSize,
                fractureShift = fractureShift ?: cfg.fractureShift,
                angleJitter = angleJitter ?: cfg.angleJitter,
                edgeInk = edgeInk ?: cfg.edgeInk,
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
        opacity: Float? = null,
    ) {
        updateEffect<ShatteredGlassConfig> { cfg ->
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
                opacity = opacity ?: cfg.opacity,
            )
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
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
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
        _uiState.update {
            it.copy(
                exportSheetVisible = true,
                exportProgress = ExportProgress.Idle,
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
        val state = _uiState.value
        val sourceUri = state.sourceUri ?: return
        viewModelScope.launch {
            runCatching {
                exportRepository.exportToSaf(
                    sourceUri = sourceUri,
                    sourceDisplayName = state.displayName,
                    effects = state.effects,
                    maskData = state.maskData,
                    layerMapData = state.layerMapData,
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
        maskJob?.cancel()
        layerMapJob?.cancel()
        maskGenerator.release()
        val bmp: Bitmap? = _uiState.value.previewBitmap
        if (bmp != null && !bmp.isRecycled) {
            bmp.recycle()
        }
    }
}
