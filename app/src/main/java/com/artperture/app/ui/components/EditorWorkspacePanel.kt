package com.artperture.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Cyclone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.filled.Window
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artperture.app.domain.PresetCatalog
import com.artperture.app.domain.StyleCategory
import com.artperture.app.domain.StyleDescriptor
import com.artperture.app.domain.SwirlAnchorGenerator
import com.artperture.app.model.ArtPreset
import com.artperture.app.model.BlockHeightMode
import com.artperture.app.model.BlockyReliefConfig
import com.artperture.app.model.ClothWarpConfig
import com.artperture.app.model.ClothWarpLayerOrder
import com.artperture.app.model.ClothWarpMode
import com.artperture.app.model.ConstructivismColorMode
import com.artperture.app.model.ConstructivismConfig
import com.artperture.app.model.CubismConfig
import com.artperture.app.model.CubismMode
import com.artperture.app.model.CubismPalette
import com.artperture.app.model.EffectConfig
import com.artperture.app.model.FauvismConfig
import com.artperture.app.model.KuwaharaConfig
import com.artperture.app.model.LutGradeConfig
import com.artperture.app.model.MangaColorMode
import com.artperture.app.model.MangaConfig
import com.artperture.app.model.MaskConfig
import com.artperture.app.model.MaskMode
import com.artperture.app.model.MaskOverlayColor
import com.artperture.app.model.PaperCut3DConfig
import com.artperture.app.model.PaperCutFrame
import com.artperture.app.model.PaperCutLayer
import com.artperture.app.model.PaperCutPalette
import com.artperture.app.model.PointillismConfig
import com.artperture.app.model.ShatteredGlassConfig
import com.artperture.app.model.ShatteredGlassMode
import com.artperture.app.model.StainedGlassConfig
import com.artperture.app.model.VortexSwirlConfig
import com.artperture.app.ui.EditorTab
import com.artperture.app.ui.EditorUiState
import com.artperture.app.ui.MaskEditTarget
import com.artperture.app.ui.MaskTool
import com.artperture.app.ui.theme.ArtpertureColors
import kotlin.math.roundToInt

data class WorkspaceCallbacks(
    val onSelectTab: (EditorTab) -> Unit,
    val onToggleExpanded: () -> Unit,
    val onSelectCategory: (StyleCategory?) -> Unit,
    val onSelectStyle: (String) -> Unit,
    val onSelectPreset: (ArtPreset) -> Unit,
    val onApplyCurrentFilter: () -> Unit,
    val onUndoLastApplied: () -> Unit,
    val onToggleAppliedStageVisibility: (String) -> Unit,
    val onMoveAppliedStage: (String, Int) -> Unit,
    val onRemoveAppliedStage: (String) -> Unit,
    val onEraseAppliedStage: (String) -> Unit,
    val onClearAppliedStages: () -> Unit,
    val onResetStyle: () -> Unit,
    val onResetColor: () -> Unit,
    val onSavePreset: (String) -> Unit,
    val onDeleteUserPreset: (String) -> Unit,
    val onPickCustomLut: () -> Unit,
    val onPickShatterBackdrop: () -> Unit,
    val onClearShatterBackdrop: () -> Unit,
    val onUpdateActiveEffect: ((EffectConfig) -> EffectConfig) -> Unit,
    val onRandomizeSwirlSeed: () -> Unit,
    val onRandomizeShatterSeed: () -> Unit,
    val onRandomizeBlockySeed: () -> Unit,
    val onUpdateSwirl: (radiusScale: Float?, twistScale: Float?, swirlCount: Int?, seed: Int?, opacity: Float?) -> Unit,
    val onUpdateClothWarp: (
        mode: ClothWarpMode?,
        layerOrder: ClothWarpLayerOrder?,
        pullStrength: Float?,
        clothRadius: Float?,
        foldCount: Float?,
        foldSheen: Float?,
        refraction: Float?,
        radialTwist: Float?,
        opacity: Float?,
    ) -> Unit,
    val onSelectClothPoint: (Int) -> Unit,
    val onAddClothPoint: () -> Unit,
    val onRemoveClothPoint: (Int) -> Unit,
    val onUpdateClothPointScale: (index: Int, radiusScale: Float?, strengthScale: Float?) -> Unit,
    val onUpdateBlockyRelief: (
        heightMode: BlockHeightMode?,
        gridDensity: Float?,
        elevation: Float?,
        shadowDepth: Float?,
        bevelStrength: Float?,
        heightJitter: Float?,
        lightAngleDeg: Float?,
        opacity: Float?,
    ) -> Unit,
    val onUpdateConstructivism: (
        colorMode: ConstructivismColorMode?,
        shapeScale: Float?,
        diagonalAngleDeg: Float?,
        beamIntensity: Float?,
        posterGrain: Float?,
        opacity: Float?,
    ) -> Unit,
    val onUpdateKuwahara: (
        brushRadius: Float?,
        eccentricity: Float?,
        sharpness: Float?,
        flowSwirl: Float?,
        paintTexture: Float?,
        opacity: Float?,
    ) -> Unit,
    val onUpdatePaperCut3D: (
        palette: PaperCutPalette?,
        frame: PaperCutFrame?,
        layerCount: Int?,
        smoothness: Float?,
        shadowDepth: Float?,
        layerSpacing: Float?,
        edgeSimplification: Float?,
        lightAngleDeg: Float?,
        paperGrain: Float?,
        opacity: Float?,
    ) -> Unit,
    val onSelectPaperLayer: (String) -> Unit,
    val onAddPaperLayer: (name: String, seedMode: MaskMode?) -> Unit,
    val onRenamePaperLayer: (layerId: String, newName: String) -> Unit,
    val onDeletePaperLayer: (layerId: String) -> Unit,
    val onEditPaperLayerMask: (layerId: String) -> Unit,
    val onTogglePaperLayerVisibility: (String) -> Unit,
    val onMovePaperLayer: (String, Int) -> Unit,
    val onUpdatePaperLayerDepth: (String, Float) -> Unit,
    val onUpdateCubism: (
        mode: CubismMode?,
        palette: CubismPalette?,
        facetSize: Float?,
        fractureShift: Float?,
        angleJitter: Float?,
        edgeInk: Float?,
        planeShading: Float?,
        brushTexture: Float?,
        opacity: Float?,
    ) -> Unit,
    val onUpdateManga: (
        colorMode: MangaColorMode?,
        inkWeight: Float?,
        screentoneDensity: Float?,
        shadowDepth: Float?,
        speedLines: Float?,
        opacity: Float?,
    ) -> Unit,
    val onUpdateFauvism: (
        brushScale: Float?,
        simplification: Float?,
        contourStrength: Float?,
        canvasTexture: Float?,
        colorWildness: Float?,
        hueShiftDeg: Float?,
        opacity: Float?,
    ) -> Unit,
    val onUpdatePointillism: (dotSize: Float?, density: Float?, colorSeparation: Float?, canvasTooth: Float?, opacity: Float?) -> Unit,
    val onUpdateShatteredGlass: (
        mode: ShatteredGlassMode?,
        shardDensity: Float?,
        shiftStrength: Float?,
        crackHighlight: Float?,
        fragmentVariation: Float?,
        depthRefraction: Float?,
        opacity: Float?,
    ) -> Unit,
    val onUpdateStainedGlass: (cellSize: Float?, groutWidth: Float?, glassLuminance: Float?, jitter: Float?, opacity: Float?) -> Unit,
    val onUpdateLutGrade: (lutId: String?, clearCustomUri: Boolean, intensity: Float?, opacity: Float?) -> Unit,
    val onToggleStackedLut: (Boolean) -> Unit,
    val onUpdateMask: (mode: MaskMode?, featherRadius: Float?, invert: Boolean?, overlayColor: MaskOverlayColor?) -> Unit,
    val onAutoPlaceSwirlsInMask: () -> Unit,
    val onEnterMaskEdit: (MaskTool) -> Unit,
    val onExitMaskEdit: () -> Unit,
    val onSelectMaskTool: (MaskTool) -> Unit,
    val onSetMaskAddMode: (Boolean) -> Unit,
    val onUpdateBrushSize: (Float) -> Unit,
    val onUpdateBrushHardness: (Float) -> Unit,
    val onToggleMaskOverlay: () -> Unit,
    val onUndoPolygonPoint: () -> Unit,
    val onApplyPolygon: () -> Unit,
    val onCancelPolygon: () -> Unit,
    val onUndoMaskEdit: () -> Unit,
    val onResetMaskToPreset: () -> Unit,
)

@Composable
fun EditorWorkspacePanel(
    state: EditorUiState,
    callbacks: WorkspaceCallbacks,
    modifier: Modifier = Modifier,
) {
    var showSaveDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ArtpertureColors.SurfaceDark),
    ) {
        if (state.isPanelExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(206.dp)
                    .padding(top = 8.dp),
            ) {
                when (state.activeTab) {
                    EditorTab.STYLES -> StylesTabContent(
                        activeStyleId = state.activeStyleId,
                        activePresetId = state.activePresetId,
                        hasActiveFilter = state.hasActiveFilter,
                        selectedCategory = state.selectedStyleCategory,
                        userPresets = state.userPresets,
                        onSelectCategory = callbacks.onSelectCategory,
                        onSelectStyle = callbacks.onSelectStyle,
                        onSelectPreset = callbacks.onSelectPreset,
                        onApplyFilter = callbacks.onApplyCurrentFilter,
                        onSaveClick = { showSaveDialog = true },
                        onDeleteUserPreset = callbacks.onDeleteUserPreset,
                        onResetStyle = callbacks.onResetStyle,
                    )
                    EditorTab.ADJUST -> AdjustTabContent(
                        effects = state.effects,
                        hasActiveFilter = state.hasActiveFilter,
                        selectedClothPointIndex = state.selectedClothPointIndex,
                        callbacks = callbacks,
                    )
                    EditorTab.LAYERS -> LayersTabContent(
                        state = state,
                        callbacks = callbacks,
                    )
                    EditorTab.COLOR -> ColorTabContent(
                        activeStyleId = state.activeStyleId,
                        effects = state.effects,
                        isColorModified = state.isColorModified,
                        callbacks = callbacks,
                    )
                }
            }
        }

        HorizontalDivider(color = ArtpertureColors.BorderSubtle)

        // Compact 4-tab bar + collapse/expand toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                Triple(EditorTab.STYLES, Icons.Default.Style, false),
                Triple(EditorTab.ADJUST, Icons.Default.Tune, false),
                Triple(EditorTab.LAYERS, Icons.Default.Layers, state.maskConfig.mode != MaskMode.FULL_IMAGE || state.appliedStages.isNotEmpty()),
                Triple(EditorTab.COLOR, Icons.Default.Palette, state.isColorModified),
            ).forEach { (tab, icon, hasBadge) ->
                val selected = state.isPanelExpanded && state.activeTab == tab
                val tint = if (selected) ArtpertureColors.AccentAmber else ArtpertureColors.TextSecondary
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { callbacks.onSelectTab(tab) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, contentDescription = tab.label, tint = tint, modifier = Modifier.size(18.dp))
                        if (hasBadge) {
                            Spacer(Modifier.width(3.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = ArtpertureColors.AccentAmber,
                                modifier = Modifier.size(6.dp),
                            ) {}
                        }
                    }
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = tint,
                    )
                }
            }

            IconButton(
                onClick = callbacks.onToggleExpanded,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = if (state.isPanelExpanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                    contentDescription = if (state.isPanelExpanded) "Collapse controls" else "Expand controls",
                    tint = ArtpertureColors.TextSecondary,
                )
            }
        }
    }

    if (showSaveDialog) {
        SavePresetDialog(
            onConfirm = { name ->
                showSaveDialog = false
                callbacks.onSavePreset(name)
            },
            onDismiss = { showSaveDialog = false },
        )
    }
}

@Composable
private fun StylesTabContent(
    activeStyleId: String,
    activePresetId: String,
    hasActiveFilter: Boolean,
    selectedCategory: StyleCategory?,
    userPresets: List<ArtPreset>,
    onSelectCategory: (StyleCategory?) -> Unit,
    onSelectStyle: (String) -> Unit,
    onSelectPreset: (ArtPreset) -> Unit,
    onApplyFilter: () -> Unit,
    onSaveClick: () -> Unit,
    onDeleteUserPreset: (String) -> Unit,
    onResetStyle: () -> Unit,
) {
    val visibleStyles = if (selectedCategory == null) {
        PresetCatalog.styles
    } else {
        PresetCatalog.styles.filter { it.category == selectedCategory }
    }
    val builtInPresets = PresetCatalog.presetsForStyle(activeStyleId)
    val customPresets = userPresets.filter { it.styleId == activeStyleId }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Category pills
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item(key = "cat_all", contentType = "cat") {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { onSelectCategory(null) },
                    label = { Text("All") },
                )
            }
            items(StyleCategory.entries, key = { it.name }, contentType = { "cat" }) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { onSelectCategory(if (selectedCategory == cat) null else cat) },
                    label = { Text(cat.label) },
                )
            }
        }

        // Visual style cards
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(visibleStyles, key = { it.id }, contentType = { "style_card" }) { style ->
                StyleCard(
                    style = style,
                    selected = hasActiveFilter && style.id == activeStyleId,
                    onClick = { onSelectStyle(style.id) },
                )
            }
        }

        // Presets for active style
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(builtInPresets, key = { it.id }, contentType = { "preset" }) { preset ->
                FilterChip(
                    selected = preset.id == activePresetId,
                    onClick = { onSelectPreset(preset) },
                    label = { Text(preset.name) },
                )
            }
            items(customPresets, key = { it.id }, contentType = { "user_preset" }) { preset ->
                InputChip(
                    selected = preset.id == activePresetId,
                    onClick = { onSelectPreset(preset) },
                    label = { Text(preset.name) },
                    trailingIcon = {
                        IconButton(onClick = { onDeleteUserPreset(preset.id) }, modifier = Modifier.size(16.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Delete preset", modifier = Modifier.size(13.dp))
                        }
                    },
                )
            }
            if (hasActiveFilter) {
                item(key = "apply_btn", contentType = "action") {
                    FilterChip(
                        selected = true,
                        onClick = onApplyFilter,
                        leadingIcon = { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("Apply") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ArtpertureColors.AccentAmber,
                            selectedLabelColor = Color.Black,
                            selectedLeadingIconColor = Color.Black,
                        ),
                    )
                }
            }
            item(key = "save_btn", contentType = "action") {
                TextButton(onClick = onSaveClick) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save")
                }
            }
            item(key = "reset_btn", contentType = "action") {
                TextButton(onClick = onResetStyle) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp), tint = ArtpertureColors.TextSecondary)
                    Spacer(Modifier.width(4.dp))
                    Text("Reset", color = ArtpertureColors.TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun StyleCard(
    style: StyleDescriptor,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) ArtpertureColors.AccentAmber.copy(alpha = 0.16f) else ArtpertureColors.SurfaceElevated,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) ArtpertureColors.AccentAmber else ArtpertureColors.BorderSubtle,
        ),
        modifier = Modifier.width(114.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = iconForStyle(style.id),
                    contentDescription = null,
                    tint = if (selected) ArtpertureColors.AccentAmber else ArtpertureColors.TextPrimary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = style.category.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = ArtpertureColors.TextSecondary,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = style.displayName,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) ArtpertureColors.AccentAmber else ArtpertureColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun iconForStyle(styleId: String): ImageVector = when (styleId) {
    PresetCatalog.STYLE_VORTEX_SWIRL -> Icons.Default.Cyclone
    PresetCatalog.STYLE_CLOTH_WARP -> Icons.Default.Waves
    PresetCatalog.STYLE_POST_IMPRESSIONISM -> Icons.Default.Brush
    PresetCatalog.STYLE_PAPER_CUT_3D -> Icons.Default.Layers
    PresetCatalog.STYLE_BLOCKY_RELIEF -> Icons.Default.ViewModule
    PresetCatalog.STYLE_FAUVISM -> Icons.Default.ColorLens
    PresetCatalog.STYLE_SHATTERED_GLASS -> Icons.Default.BrokenImage
    PresetCatalog.STYLE_CONSTRUCTIVISM -> Icons.Default.AutoAwesome
    PresetCatalog.STYLE_LOW_POLY -> Icons.Default.GridView
    PresetCatalog.STYLE_CUBISM -> Icons.Default.GridView
    PresetCatalog.STYLE_MANGA -> Icons.Default.AutoStories
    PresetCatalog.STYLE_POINTILLISM -> Icons.Default.Grain
    PresetCatalog.STYLE_STAINED_GLASS -> Icons.Default.Window
    PresetCatalog.STYLE_SANDEVISTAN -> Icons.Default.Timeline
    PresetCatalog.STYLE_CYBERPSYCHOSIS -> Icons.Default.AutoFixHigh
    PresetCatalog.STYLE_SPATIAL_SLASH -> Icons.Default.BrokenImage
    PresetCatalog.STYLE_SINGULARITY -> Icons.Default.Cyclone
    PresetCatalog.STYLE_PORTAL_RIPPLE -> Icons.Default.Waves
    PresetCatalog.STYLE_MIRROR_DIMENSION, PresetCatalog.STYLE_MIRROR_KALEIDOSCOPE -> Icons.Default.GridView
    PresetCatalog.STYLE_IMPACT_FRAMES, PresetCatalog.STYLE_JOJO, PresetCatalog.STYLE_CEL_ANIME_90S,
    PresetCatalog.STYLE_MOB_AURA, PresetCatalog.STYLE_PHANTOM_THIEF, PresetCatalog.STYLE_CEL_COMIC,
    PresetCatalog.STYLE_SPIDERVERSE -> Icons.Default.AutoStories
    PresetCatalog.STYLE_PS1_RETRO -> Icons.Default.ViewModule
    PresetCatalog.STYLE_ARCANE -> Icons.Default.Brush
    else -> Icons.Default.Palette
}

@Composable
private fun AdjustTabContent(
    effects: List<EffectConfig>,
    hasActiveFilter: Boolean,
    selectedClothPointIndex: Int,
    callbacks: WorkspaceCallbacks,
) {
    var showAdvanced by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        if (!hasActiveFilter) {
            Text(
                text = "Filter applied. Pick another style from the Styles tab to stack on top.",
                style = MaterialTheme.typography.bodySmall,
                color = ArtpertureColors.TextSecondary,
                modifier = Modifier.padding(vertical = 12.dp),
            )
            return
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            FilterChip(
                selected = true,
                onClick = callbacks.onApplyCurrentFilter,
                leadingIcon = { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(15.dp)) },
                label = { Text("Apply & Stack Next") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ArtpertureColors.AccentAmber,
                    selectedLabelColor = Color.Black,
                    selectedLeadingIconColor = Color.Black,
                ),
            )
        }
        effects.filterIsInstance<VortexSwirlConfig>().firstOrNull()?.let { cfg ->
            LabeledSlider("Radius", "${(cfg.radiusScale * 100).roundToInt()}%", cfg.radiusScale, 0.35f..2.0f) {
                callbacks.onUpdateSwirl(it, null, null, null, null)
            }
            LabeledSlider("Twist Strength", "${(cfg.twistScale * 100).roundToInt()}%", cfg.twistScale, -2.2f..2.2f) {
                callbacks.onUpdateSwirl(null, it, null, null, null)
            }
            LabeledSlider(
                "Swirl Count",
                "${cfg.anchors.size}",
                cfg.swirlCount.toFloat(),
                0f..SwirlAnchorGenerator.MAX_SWIRLS.toFloat(),
                steps = SwirlAnchorGenerator.MAX_SWIRLS - 1,
            ) {
                callbacks.onUpdateSwirl(null, null, it.roundToInt(), null, null)
            }
            AdvancedToggle(showAdvanced) { showAdvanced = !showAdvanced }
            if (showAdvanced) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Seed: ${cfg.seed} (Tap canvas to add/remove)", style = MaterialTheme.typography.bodySmall, color = ArtpertureColors.TextSecondary)
                    IconButton(onClick = callbacks.onRandomizeSwirlSeed) {
                        Icon(Icons.Default.Casino, contentDescription = "Randomize seed", tint = ArtpertureColors.AccentAmber)
                    }
                }
                OpacitySlider(cfg.opacity) { callbacks.onUpdateSwirl(null, null, null, null, it) }
            }
        }

        effects.filterIsInstance<KuwaharaConfig>().firstOrNull()?.let { cfg ->
            LabeledSlider("Stroke Size", "${"%.1f".format(cfg.brushRadius)}", cfg.brushRadius, 2.0f..8.5f) {
                callbacks.onUpdateKuwahara(it, null, null, null, null, null)
            }
            LabeledSlider("Paint Texture", "${(cfg.paintTexture * 100).roundToInt()}%", cfg.paintTexture, 0f..1f) {
                callbacks.onUpdateKuwahara(null, null, null, null, it, null)
            }
            LabeledSlider("Flow Swirl", "${(cfg.flowSwirl * 100).roundToInt()}%", cfg.flowSwirl, 0f..1f) {
                callbacks.onUpdateKuwahara(null, null, null, it, null, null)
            }
            AdvancedToggle(showAdvanced) { showAdvanced = !showAdvanced }
            if (showAdvanced) {
                LabeledSlider("Stroke Length", "${(cfg.eccentricity * 100).roundToInt()}%", cfg.eccentricity, 0f..1f) {
                    callbacks.onUpdateKuwahara(null, it, null, null, null, null)
                }
                LabeledSlider("Edge Crispness", "${"%.1f".format(cfg.sharpness)}", cfg.sharpness, 2f..14f) {
                    callbacks.onUpdateKuwahara(null, null, it, null, null, null)
                }
                OpacitySlider(cfg.opacity) { callbacks.onUpdateKuwahara(null, null, null, null, null, it) }
            }
        }

        effects.filterIsInstance<FauvismConfig>().firstOrNull()?.let { cfg ->
            LabeledSlider("Brush Scale", "${(cfg.brushScale * 100).roundToInt()}%", cfg.brushScale, 0.1f..1f) {
                callbacks.onUpdateFauvism(it, null, null, null, null, null, null)
            }
            LabeledSlider("Form Simplification", "${(cfg.simplification * 100).roundToInt()}%", cfg.simplification, 0f..1f) {
                callbacks.onUpdateFauvism(null, it, null, null, null, null, null)
            }
            LabeledSlider("Contour Strength", "${(cfg.contourStrength * 100).roundToInt()}%", cfg.contourStrength, 0f..1f) {
                callbacks.onUpdateFauvism(null, null, it, null, null, null, null)
            }
            AdvancedToggle(showAdvanced) { showAdvanced = !showAdvanced }
            if (showAdvanced) {
                LabeledSlider("Canvas Tooth", "${(cfg.canvasTexture * 100).roundToInt()}%", cfg.canvasTexture, 0f..1f) {
                    callbacks.onUpdateFauvism(null, null, null, it, null, null, null)
                }
                OpacitySlider(cfg.opacity) { callbacks.onUpdateFauvism(null, null, null, null, null, null, it) }
            }
        }

        effects.filterIsInstance<ShatteredGlassConfig>().firstOrNull()?.let { cfg ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = cfg.mode == ShatteredGlassMode.RADIAL,
                    onClick = { callbacks.onUpdateShatteredGlass(ShatteredGlassMode.RADIAL, null, null, null, null, null, null) },
                    label = { Text("Radial Mode") },
                )
                FilterChip(
                    selected = cfg.mode == ShatteredGlassMode.FLAT,
                    onClick = { callbacks.onUpdateShatteredGlass(ShatteredGlassMode.FLAT, null, null, null, null, null, null) },
                    label = { Text("Flat Mode") },
                )
            }
            if (cfg.mode == ShatteredGlassMode.RADIAL) {
                LabeledSlider("Impact Radius", "${(cfg.impactRadius * 100).roundToInt()}%", cfg.impactRadius, 0.14f..1.25f) { v ->
                    callbacks.onUpdateActiveEffect { if (it is ShatteredGlassConfig) it.copy(impactRadius = v) else it }
                }
                LabeledSlider(
                    label = "Fragment Separation",
                    valueText = if (cfg.gapSpread <= 0.005f) "Sealed" else "${(cfg.gapSpread * 100).roundToInt()}%",
                    value = cfg.gapSpread,
                    valueRange = 0f..1f,
                ) { v ->
                    callbacks.onUpdateActiveEffect { if (it is ShatteredGlassConfig) it.copy(gapSpread = v) else it }
                }
                if (cfg.gapSpread > 0.005f) {
                    V2ColorSwatchRow("Space Behind", cfg.backdropColorArgb) { c ->
                        callbacks.onUpdateActiveEffect {
                            if (it is ShatteredGlassConfig) it.copy(backdropColorArgb = c, useBackdropImage = false) else it
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = callbacks.onPickShatterBackdrop) {
                            Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (cfg.useBackdropImage) "Change Backdrop Image" else "Use Image Behind")
                        }
                        if (cfg.useBackdropImage) {
                            TextButton(onClick = callbacks.onClearShatterBackdrop) { Text("Clear") }
                        }
                    }
                }
                Text(
                    text = "Impacts: ${cfg.impactPoints.size}/${ShatteredGlassConfig.MAX_IMPACTS} • Tap to add • Drag to move • Double-tap to remove",
                    style = MaterialTheme.typography.bodySmall,
                    color = ArtpertureColors.TextSecondary,
                )
            }
            LabeledSlider("Fracture Density", "${cfg.shardDensity.roundToInt()}", cfg.shardDensity, 4f..26f) {
                callbacks.onUpdateShatteredGlass(null, it, null, null, null, null, null)
            }
            LabeledSlider("Refraction & Shift", "${(cfg.shiftStrength * 100).roundToInt()}%", cfg.shiftStrength, 0f..1f) {
                callbacks.onUpdateShatteredGlass(null, null, it, null, null, null, null)
            }
            LabeledSlider("Fragment Depth", "${(cfg.depthRefraction * 100).roundToInt()}%", cfg.depthRefraction, 0f..1f) {
                callbacks.onUpdateShatteredGlass(null, null, null, null, null, it, null)
            }
            LabeledSlider("Edge Reflections", "${(cfg.crackHighlight * 100).roundToInt()}%", cfg.crackHighlight, 0f..1f) {
                callbacks.onUpdateShatteredGlass(null, null, null, it, null, null, null)
            }
            AdvancedToggle(showAdvanced) { showAdvanced = !showAdvanced }
            if (showAdvanced) {
                LabeledSlider("Size Variation", "${(cfg.fragmentVariation * 100).roundToInt()}%", cfg.fragmentVariation, 0f..1f) {
                    callbacks.onUpdateShatteredGlass(null, null, null, null, it, null, null)
                }
                if (cfg.mode == ShatteredGlassMode.RADIAL) {
                    LabeledSlider("Secondary Cracks", "${(cfg.secondaryFracture * 100).roundToInt()}%", cfg.secondaryFracture, 0f..1f) { v ->
                        callbacks.onUpdateActiveEffect { if (it is ShatteredGlassConfig) it.copy(secondaryFracture = v) else it }
                    }
                }
                LabeledSlider("Prism Dispersion", "${(cfg.dispersion * 100).roundToInt()}%", cfg.dispersion, 0f..1f) { v ->
                    callbacks.onUpdateActiveEffect { if (it is ShatteredGlassConfig) it.copy(dispersion = v) else it }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Pattern Seed: ${cfg.seed}", style = MaterialTheme.typography.bodySmall, color = ArtpertureColors.TextSecondary)
                    IconButton(onClick = callbacks.onRandomizeShatterSeed) {
                        Icon(Icons.Default.Casino, contentDescription = "Randomize shatter pattern", tint = ArtpertureColors.AccentAmber)
                    }
                }
                OpacitySlider(cfg.opacity) { callbacks.onUpdateShatteredGlass(null, null, null, null, null, null, it) }
            }
        }

        effects.filterIsInstance<PaperCut3DConfig>().firstOrNull()?.let { cfg ->
            LabeledSlider("Silhouette Smooth", "${(cfg.smoothness * 100).roundToInt()}%", cfg.smoothness, 0f..1f) {
                callbacks.onUpdatePaperCut3D(null, null, null, it, null, null, null, null, null, null)
            }
            LabeledSlider("Edge Simplification", "${(cfg.edgeSimplification * 100).roundToInt()}%", cfg.edgeSimplification, 0f..1f) {
                callbacks.onUpdatePaperCut3D(null, null, null, null, null, null, it, null, null, null)
            }
            LabeledSlider("Shadow Depth", "${(cfg.shadowDepth * 100).roundToInt()}%", cfg.shadowDepth, 0f..1f) {
                callbacks.onUpdatePaperCut3D(null, null, null, null, it, null, null, null, null, null)
            }
            AdvancedToggle(showAdvanced) { showAdvanced = !showAdvanced }
            if (showAdvanced) {
                LabeledSlider("Light Angle", "${cfg.lightAngleDeg.roundToInt()}°", cfg.lightAngleDeg, 0f..360f) {
                    callbacks.onUpdatePaperCut3D(null, null, null, null, null, null, null, it, null, null)
                }
                LabeledSlider("Paper Grain", "${(cfg.paperGrain * 100).roundToInt()}%", cfg.paperGrain, 0f..1f) {
                    callbacks.onUpdatePaperCut3D(null, null, null, null, null, null, null, null, it, null)
                }
                OpacitySlider(cfg.opacity) {
                    callbacks.onUpdatePaperCut3D(null, null, null, null, null, null, null, null, null, it)
                }
            }
        }

        effects.filterIsInstance<ConstructivismConfig>().firstOrNull()?.let { cfg ->
            LabeledSlider("Shape Scale", "${(cfg.shapeScale * 1000).roundToInt()}", cfg.shapeScale, 0.02f..0.14f) {
                callbacks.onUpdateConstructivism(null, it, null, null, null, null)
            }
            LabeledSlider("Beams & Focal Shapes", "${(cfg.beamIntensity * 100).roundToInt()}%", cfg.beamIntensity, 0f..1f) {
                callbacks.onUpdateConstructivism(null, null, null, it, null, null)
            }
            LabeledSlider("Diagonal Angle", "${cfg.diagonalAngleDeg.roundToInt()}°", cfg.diagonalAngleDeg, -45f..45f) {
                callbacks.onUpdateConstructivism(null, null, it, null, null, null)
            }
            AdvancedToggle(showAdvanced) { showAdvanced = !showAdvanced }
            if (showAdvanced) {
                LabeledSlider("Poster Edges & Grain", "${(cfg.posterGrain * 100).roundToInt()}%", cfg.posterGrain, 0f..1f) {
                    callbacks.onUpdateConstructivism(null, null, null, null, it, null)
                }
                OpacitySlider(cfg.opacity) { callbacks.onUpdateConstructivism(null, null, null, null, null, it) }
            }
        }

        effects.filterIsInstance<ClothWarpConfig>().firstOrNull()?.let { cfg ->
            // Mode row: Pull Swath vs Radial vs Bezier Curve
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "cw_pull") {
                    FilterChip(
                        selected = cfg.mode == ClothWarpMode.PULL_SWATH,
                        onClick = { callbacks.onUpdateClothWarp(ClothWarpMode.PULL_SWATH, null, null, null, null, null, null, null, null) },
                        label = { Text("Pull Swath") },
                    )
                }
                item(key = "cw_rad") {
                    FilterChip(
                        selected = cfg.mode == ClothWarpMode.RADIAL,
                        onClick = { callbacks.onUpdateClothWarp(ClothWarpMode.RADIAL, null, null, null, null, null, null, null, null) },
                        label = { Text("Radial") },
                    )
                }
                item(key = "cw_bez") {
                    FilterChip(
                        selected = cfg.mode == ClothWarpMode.BEZIER_CURVE,
                        onClick = { callbacks.onUpdateClothWarp(ClothWarpMode.BEZIER_CURVE, null, null, null, null, null, null, null, null) },
                        label = { Text("Bezier Curve") },
                    )
                }
            }
            // Mask layer order row: Over Subject vs Under Subject
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = cfg.layerOrder == ClothWarpLayerOrder.OVER_UNMASKED,
                    onClick = { callbacks.onUpdateClothWarp(null, ClothWarpLayerOrder.OVER_UNMASKED, null, null, null, null, null, null, null) },
                    label = { Text("Over Subject") },
                )
                FilterChip(
                    selected = cfg.layerOrder == ClothWarpLayerOrder.UNDER_UNMASKED,
                    onClick = { callbacks.onUpdateClothWarp(null, ClothWarpLayerOrder.UNDER_UNMASKED, null, null, null, null, null, null, null) },
                    label = { Text("Under Subject") },
                )
            }
            // Multi-point chips + Add / Remove controls
            val safeIdx = selectedClothPointIndex.coerceIn(0, (cfg.points.size - 1).coerceAtLeast(0))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(cfg.points.indices.toList(), key = { "cloth_pt_$it" }, contentType = { "cloth_pt" }) { idx ->
                    FilterChip(
                        selected = idx == safeIdx,
                        onClick = { callbacks.onSelectClothPoint(idx) },
                        label = { Text("Pt ${idx + 1}") },
                    )
                }
                if (cfg.points.size < ClothWarpConfig.MAX_POINTS) {
                    item(key = "add_cloth_pt", contentType = "cloth_action") {
                        TextButton(onClick = callbacks.onAddClothPoint) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Add (${cfg.points.size}/${ClothWarpConfig.MAX_POINTS})")
                        }
                    }
                }
                if (cfg.points.size > 1) {
                    item(key = "del_cloth_pt", contentType = "cloth_action") {
                        IconButton(
                            onClick = { callbacks.onRemoveClothPoint(safeIdx) },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove selected point", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            if (cfg.points.size > 1) {
                val selPt = cfg.points[safeIdx]
                LabeledSlider("Pt ${safeIdx + 1} Size", "${(selPt.radiusScale * 100).roundToInt()}%", selPt.radiusScale, 0.35f..2.0f) {
                    callbacks.onUpdateClothPointScale(safeIdx, it, null)
                }
                LabeledSlider("Pt ${safeIdx + 1} Strength", "${(selPt.strengthScale * 100).roundToInt()}%", selPt.strengthScale, 0.25f..2.0f) {
                    callbacks.onUpdateClothPointScale(safeIdx, null, it)
                }
            }

            LabeledSlider("Pull Strength", "${(cfg.pullStrength * 100).roundToInt()}%", cfg.pullStrength, 0f..1.2f) {
                callbacks.onUpdateClothWarp(null, null, it, null, null, null, null, null, null)
            }
            LabeledSlider(
                if (cfg.mode == ClothWarpMode.RADIAL) "Pinch Radius" else "Swath Size",
                "${(cfg.clothRadius * 100).roundToInt()}%",
                cfg.clothRadius,
                0.15f..0.75f,
            ) {
                callbacks.onUpdateClothWarp(null, null, null, it, null, null, null, null, null)
            }
            LabeledSlider("Fold Count", "${cfg.foldCount.roundToInt()}", cfg.foldCount, 3f..12f, steps = 8) {
                callbacks.onUpdateClothWarp(null, null, null, null, it, null, null, null, null)
            }
            if (cfg.mode == ClothWarpMode.RADIAL) {
                LabeledSlider("Radial Twist", "${(cfg.radialTwist * 100).roundToInt()}%", cfg.radialTwist, 0f..1f) {
                    callbacks.onUpdateClothWarp(null, null, null, null, null, null, null, it, null)
                }
            }
            LabeledSlider("Silk Sheen", "${(cfg.foldSheen * 100).roundToInt()}%", cfg.foldSheen, 0f..1f) {
                callbacks.onUpdateClothWarp(null, null, null, null, null, it, null, null, null)
            }
            AdvancedToggle(showAdvanced) { showAdvanced = !showAdvanced }
            if (showAdvanced) {
                LabeledSlider("Edge Refraction", "${(cfg.refraction * 100).roundToInt()}%", cfg.refraction, 0f..1f) {
                    callbacks.onUpdateClothWarp(null, null, null, null, null, null, it, null, null)
                }
                Text(
                    text = "Tap canvas to add points, drag handles to warp, double-tap a handle to remove",
                    style = MaterialTheme.typography.bodySmall,
                    color = ArtpertureColors.TextSecondary,
                )
                OpacitySlider(cfg.opacity) { callbacks.onUpdateClothWarp(null, null, null, null, null, null, null, null, it) }
            }
        }

        effects.filterIsInstance<BlockyReliefConfig>().firstOrNull()?.let { cfg ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = cfg.heightMode == BlockHeightMode.LUMINANCE_RELIEF,
                    onClick = { callbacks.onUpdateBlockyRelief(BlockHeightMode.LUMINANCE_RELIEF, null, null, null, null, null, null, null) },
                    label = { Text("Luminance Relief") },
                )
                FilterChip(
                    selected = cfg.heightMode == BlockHeightMode.RANDOM_TILES,
                    onClick = { callbacks.onUpdateBlockyRelief(BlockHeightMode.RANDOM_TILES, null, null, null, null, null, null, null) },
                    label = { Text("Random Blocks") },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val studLabel = if (cfg.gridDensity <= 18f) "LEGO Mode (4 studs / cube)" else "LEGO Mode (1 stud / cube)"
                Text(studLabel, style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.TextPrimary)
                Switch(
                    checked = cfg.legoStuds,
                    onCheckedChange = { enabled ->
                        callbacks.onUpdateActiveEffect { if (it is BlockyReliefConfig) it.copy(legoStuds = enabled) else it }
                    },
                )
            }
            LabeledSlider("Grid Density", "${cfg.gridDensity.roundToInt()}", cfg.gridDensity, 6f..38f) {
                callbacks.onUpdateBlockyRelief(null, it, null, null, null, null, null, null)
            }
            LabeledSlider("Block Elevation", "${(cfg.elevation * 100).roundToInt()}%", cfg.elevation, 0f..1f) {
                callbacks.onUpdateBlockyRelief(null, null, it, null, null, null, null, null)
            }
            LabeledSlider("Shadow Depth", "${(cfg.shadowDepth * 100).roundToInt()}%", cfg.shadowDepth, 0f..1f) {
                callbacks.onUpdateBlockyRelief(null, null, null, it, null, null, null, null)
            }
            AdvancedToggle(showAdvanced) { showAdvanced = !showAdvanced }
            if (showAdvanced) {
                LabeledSlider("Bevel Edge", "${(cfg.bevelStrength * 100).roundToInt()}%", cfg.bevelStrength, 0f..1f) {
                    callbacks.onUpdateBlockyRelief(null, null, null, null, it, null, null, null)
                }
                LabeledSlider("Height Variation", "${(cfg.heightJitter * 100).roundToInt()}%", cfg.heightJitter, 0f..1f) {
                    callbacks.onUpdateBlockyRelief(null, null, null, null, null, it, null, null)
                }
                LabeledSlider("Light Angle", "${cfg.lightAngleDeg.roundToInt()}°", cfg.lightAngleDeg, 0f..360f) {
                    callbacks.onUpdateBlockyRelief(null, null, null, null, null, null, it, null)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Pattern Seed: ${cfg.seed}", style = MaterialTheme.typography.bodySmall, color = ArtpertureColors.TextSecondary)
                    IconButton(onClick = callbacks.onRandomizeBlockySeed) {
                        Icon(Icons.Default.Casino, contentDescription = "Randomize block heights", tint = ArtpertureColors.AccentAmber)
                    }
                }
                OpacitySlider(cfg.opacity) { callbacks.onUpdateBlockyRelief(null, null, null, null, null, null, null, it) }
            }
        }

        effects.filterIsInstance<CubismConfig>().firstOrNull()?.let { cfg ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = cfg.mode == CubismMode.HARD_EDGE,
                    onClick = { callbacks.onUpdateCubism(CubismMode.HARD_EDGE, null, null, null, null, null, null, null, null) },
                    label = { Text("Hard-Edge") },
                )
                FilterChip(
                    selected = cfg.mode == CubismMode.FACETED,
                    onClick = { callbacks.onUpdateCubism(CubismMode.FACETED, null, null, null, null, null, null, null, null) },
                    label = { Text("Faceted") },
                )
            }
            LabeledSlider("Facet Size", "${(cfg.facetSize * 1000).roundToInt()}", cfg.facetSize, 0.03f..0.15f) {
                callbacks.onUpdateCubism(null, null, it, null, null, null, null, null, null)
            }
            if (cfg.mode == CubismMode.HARD_EDGE) {
                LabeledSlider("Plane Shading", "${(cfg.planeShading * 100).roundToInt()}%", cfg.planeShading, 0f..1f) {
                    callbacks.onUpdateCubism(null, null, null, null, null, null, it, null, null)
                }
            }
            LabeledSlider("Fracture Shift", "${(cfg.fractureShift * 100).roundToInt()}%", cfg.fractureShift, 0f..1f) {
                callbacks.onUpdateCubism(null, null, null, it, null, null, null, null, null)
            }
            LabeledSlider("Edge Ink", "${(cfg.edgeInk * 100).roundToInt()}%", cfg.edgeInk, 0f..1f) {
                callbacks.onUpdateCubism(null, null, null, null, null, it, null, null, null)
            }
            AdvancedToggle(showAdvanced) { showAdvanced = !showAdvanced }
            if (showAdvanced) {
                if (cfg.mode == CubismMode.HARD_EDGE) {
                    LabeledSlider("Canvas Brush", "${(cfg.brushTexture * 100).roundToInt()}%", cfg.brushTexture, 0f..1f) {
                        callbacks.onUpdateCubism(null, null, null, null, null, null, null, it, null)
                    }
                }
                LabeledSlider("Angle Jitter", "${(cfg.angleJitter * 100).roundToInt()}%", cfg.angleJitter, 0f..1f) {
                    callbacks.onUpdateCubism(null, null, null, null, it, null, null, null, null)
                }
                OpacitySlider(cfg.opacity) { callbacks.onUpdateCubism(null, null, null, null, null, null, null, null, it) }
            }
        }

        effects.filterIsInstance<MangaConfig>().firstOrNull()?.let { cfg ->
            LabeledSlider("Ink Weight", "${(cfg.inkWeight * 100).roundToInt()}%", cfg.inkWeight, 0f..1f) {
                callbacks.onUpdateManga(null, it, null, null, null, null)
            }
            LabeledSlider("Screentone", "${(cfg.screentoneDensity * 100).roundToInt()}%", cfg.screentoneDensity, 0f..1f) {
                callbacks.onUpdateManga(null, null, it, null, null, null)
            }
            LabeledSlider("Shadow Ink", "${(cfg.shadowDepth * 100).roundToInt()}%", cfg.shadowDepth, 0f..1f) {
                callbacks.onUpdateManga(null, null, null, it, null, null)
            }
            AdvancedToggle(showAdvanced) { showAdvanced = !showAdvanced }
            if (showAdvanced) {
                LabeledSlider("Action Speedlines", "${(cfg.speedLines * 100).roundToInt()}%", cfg.speedLines, 0f..1f) {
                    callbacks.onUpdateManga(null, null, null, null, it, null)
                }
                OpacitySlider(cfg.opacity) { callbacks.onUpdateManga(null, null, null, null, null, it) }
            }
        }

        effects.filterIsInstance<PointillismConfig>().firstOrNull()?.let { cfg ->
            LabeledSlider("Dot Size", "${(cfg.dotSize * 1000).roundToInt()}", cfg.dotSize, 0.005f..0.028f) {
                callbacks.onUpdatePointillism(it, null, null, null, null)
            }
            LabeledSlider("Density", "${(cfg.density * 100).roundToInt()}%", cfg.density, 0.35f..1f) {
                callbacks.onUpdatePointillism(null, it, null, null, null)
            }
            LabeledSlider("Color Separation", "${(cfg.colorSeparation * 100).roundToInt()}%", cfg.colorSeparation, 0f..1f) {
                callbacks.onUpdatePointillism(null, null, it, null, null)
            }
            AdvancedToggle(showAdvanced) { showAdvanced = !showAdvanced }
            if (showAdvanced) {
                LabeledSlider("Canvas Tooth", "${(cfg.canvasTooth * 100).roundToInt()}%", cfg.canvasTooth, 0f..1f) {
                    callbacks.onUpdatePointillism(null, null, null, it, null)
                }
                OpacitySlider(cfg.opacity) { callbacks.onUpdatePointillism(null, null, null, null, it) }
            }
        }

        effects.filterIsInstance<StainedGlassConfig>().firstOrNull()?.let { cfg ->
            LabeledSlider("Cell Size", "${(cfg.cellSize * 1000).roundToInt()}", cfg.cellSize, 0.018f..0.09f) {
                callbacks.onUpdateStainedGlass(it, null, null, null, null)
            }
            LabeledSlider("Grout Width", "${(cfg.groutWidth * 100).roundToInt()}%", cfg.groutWidth, 0.01f..0.22f) {
                callbacks.onUpdateStainedGlass(null, it, null, null, null)
            }
            LabeledSlider("Glass Glow", "${(cfg.glassLuminance * 100).roundToInt()}%", cfg.glassLuminance, 0f..1f) {
                callbacks.onUpdateStainedGlass(null, null, it, null, null)
            }
            AdvancedToggle(showAdvanced) { showAdvanced = !showAdvanced }
            if (showAdvanced) {
                LabeledSlider("Mosaic Irregularity", "${(cfg.jitter * 100).roundToInt()}%", cfg.jitter, 0f..1f) {
                    callbacks.onUpdateStainedGlass(null, null, null, it, null)
                }
                OpacitySlider(cfg.opacity) { callbacks.onUpdateStainedGlass(null, null, null, null, it) }
            }
        }

        if (effects.size == 1 && effects.first() is LutGradeConfig) {
            Text(
                text = "Color Grade intensity & .cube LUT options live in the Color tab.",
                style = MaterialTheme.typography.bodySmall,
                color = ArtpertureColors.TextSecondary,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        }
        V2EffectAdjustControls(
            effects = effects,
            onMutate = callbacks.onUpdateActiveEffect,
        )
    }
}

@Composable
private fun LayersTabContent(
    state: EditorUiState,
    callbacks: WorkspaceCallbacks,
) {
    val effects = state.effects
    val maskConfig = state.maskConfig
    val paperCfg = effects.filterIsInstance<PaperCut3DConfig>().firstOrNull()
    val hasVortex = effects.any { it is VortexSwirlConfig }

    var showAddLayerDialog by remember { mutableStateOf(false) }
    var renamingLayer by remember { mutableStateOf<PaperCutLayer?>(null) }

    if (state.maskTool != MaskTool.NONE) {
        val targetLabel = when (state.maskEditTarget) {
            MaskEditTarget.APPLIED_STAGE -> {
                val sName = state.appliedStages.firstOrNull { it.id == state.selectedAppliedStageId }?.styleName ?: "Filter"
                "Erase Filter: $sName"
            }
            MaskEditTarget.PAPER_CUT_LAYER -> {
                val lName = paperCfg?.layers?.firstOrNull { it.id == state.selectedPaperLayerId }?.name ?: "Layer"
                "Editing Layer: $lName"
            }
            MaskEditTarget.EFFECT_MASK -> "Editing Mask Selection"
        }
        MaskEditToolbarContent(
            targetLabel = targetLabel,
            state = state,
            callbacks = callbacks,
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        if (state.appliedStages.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Applied Filters (${state.appliedStages.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = ArtpertureColors.AccentAmber,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = callbacks.onUndoLastApplied) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Undo Apply")
                    }
                    TextButton(onClick = callbacks.onClearAppliedStages) {
                        Text("Clear", color = ArtpertureColors.TextSecondary)
                    }
                }
            }

            state.appliedStages.forEachIndexed { idx, stage ->
                val maskBadge = when (stage.maskConfig.mode) {
                    MaskMode.FULL_IMAGE -> "Full"
                    MaskMode.SKY_ONLY -> "Sky"
                    MaskMode.BACKGROUND_ONLY -> "Bg"
                    MaskMode.FOREGROUND_ONLY -> "Fg"
                    MaskMode.SUBJECT_ONLY -> "Subj"
                    MaskMode.CUSTOM -> "Custom"
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ArtpertureColors.SurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { callbacks.onToggleAppliedStageVisibility(stage.id) },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = if (stage.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = "Toggle filter visibility",
                                tint = if (stage.visible) ArtpertureColors.AccentAmber else ArtpertureColors.TextSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Text(
                            text = "${idx + 1}. ${stage.styleName} ($maskBadge)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (stage.visible) ArtpertureColors.TextPrimary else ArtpertureColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { callbacks.onEraseAppliedStage(stage.id) },
                            modifier = Modifier.size(26.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Brush,
                                contentDescription = "Erase or mask applied filter",
                                tint = ArtpertureColors.AccentAmber,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                        IconButton(
                            onClick = { callbacks.onMoveAppliedStage(stage.id, -1) },
                            enabled = idx > 0,
                            modifier = Modifier.size(26.dp),
                        ) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move earlier", modifier = Modifier.size(15.dp))
                        }
                        IconButton(
                            onClick = { callbacks.onMoveAppliedStage(stage.id, +1) },
                            enabled = idx < state.appliedStages.lastIndex,
                            modifier = Modifier.size(26.dp),
                        ) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move later", modifier = Modifier.size(15.dp))
                        }
                        IconButton(
                            onClick = { callbacks.onRemoveAppliedStage(stage.id) },
                            modifier = Modifier.size(26.dp),
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Remove applied filter", modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
            HorizontalDivider(color = ArtpertureColors.BorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
        }

        if (paperCfg != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "3D Paper Cut Layers (Top = Front)",
                    style = MaterialTheme.typography.labelLarge,
                    color = ArtpertureColors.TextPrimary,
                )
                TextButton(onClick = { showAddLayerDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Layer")
                }
            }
            LabeledSlider("Auto Layer Bands", "${paperCfg.layerCount}", paperCfg.layerCount.toFloat(), 3f..7f, steps = 3) {
                callbacks.onUpdatePaperCut3D(null, null, it.roundToInt(), null, null, null, null, null, null, null)
            }
            LabeledSlider("Layer Spacing", "${(paperCfg.layerSpacing * 100).roundToInt()}%", paperCfg.layerSpacing, 0f..1f) {
                callbacks.onUpdatePaperCut3D(null, null, null, null, null, it, null, null, null, null)
            }

            val orderedLayers = paperCfg.layers.sortedByDescending { it.orderIndex }
            val activeSelectedId = state.selectedPaperLayerId ?: orderedLayers.firstOrNull()?.id
            orderedLayers.forEach { layer ->
                val isSelected = layer.id == activeSelectedId
                Surface(
                    onClick = { callbacks.onSelectPaperLayer(layer.id) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) ArtpertureColors.SurfaceElevated else Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { callbacks.onTogglePaperLayerVisibility(layer.id) },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = if (layer.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = "Toggle layer visibility",
                                tint = if (layer.visible) ArtpertureColors.AccentAmber else ArtpertureColors.TextSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Text(
                            text = layer.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (layer.visible) ArtpertureColors.TextPrimary else ArtpertureColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { callbacks.onEditPaperLayerMask(layer.id) },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(Icons.Default.Brush, contentDescription = "Paint/trace layer mask", tint = ArtpertureColors.AccentAmber, modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = { renamingLayer = layer },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Rename layer", modifier = Modifier.size(15.dp))
                        }
                        IconButton(
                            onClick = { callbacks.onMovePaperLayer(layer.id, +1) },
                            modifier = Modifier.size(26.dp),
                        ) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Bring forward", modifier = Modifier.size(15.dp))
                        }
                        IconButton(
                            onClick = { callbacks.onMovePaperLayer(layer.id, -1) },
                            modifier = Modifier.size(26.dp),
                        ) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Send backward", modifier = Modifier.size(15.dp))
                        }
                        if (paperCfg.layers.size > 1 && layer.autoBandIndex == null) {
                            IconButton(
                                onClick = { callbacks.onDeletePaperLayer(layer.id) },
                                modifier = Modifier.size(26.dp),
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete custom layer", tint = ArtpertureColors.TextSecondary, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }

            orderedLayers.firstOrNull { it.id == activeSelectedId }?.let { sel ->
                LabeledSlider(
                    label = "${sel.name} Depth Offset",
                    valueText = "${(sel.depthOffset * 100).roundToInt()}%",
                    value = sel.depthOffset,
                    valueRange = -0.35f..0.35f,
                ) {
                    callbacks.onUpdatePaperLayerDepth(sel.id, it)
                }
            }

            HorizontalDivider(color = ArtpertureColors.BorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
        }

        // Selective Masking section
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Selective Masking",
                style = MaterialTheme.typography.labelLarge,
                color = ArtpertureColors.TextPrimary,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (maskConfig.mode != MaskMode.FULL_IMAGE) {
                    IconButton(onClick = callbacks.onToggleMaskOverlay, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = if (state.showMaskOverlay) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = "Toggle mask highlight",
                            tint = Color(maskConfig.overlayColor.argb),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                TextButton(onClick = { callbacks.onEnterMaskEdit(MaskTool.BRUSH) }) {
                    Icon(Icons.Default.Brush, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit Selection")
                }
            }
        }

        val presetModes = listOf(
            MaskMode.FULL_IMAGE to "Full Image",
            MaskMode.SKY_ONLY to "Sky",
            MaskMode.BACKGROUND_ONLY to "Background",
            MaskMode.FOREGROUND_ONLY to "Foreground",
            MaskMode.SUBJECT_ONLY to "Subject",
            MaskMode.CUSTOM to "Custom",
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(presetModes, key = { it.first.name }, contentType = { "mask_mode" }) { (mode, label) ->
                FilterChip(
                    selected = maskConfig.mode == mode,
                    onClick = { callbacks.onUpdateMask(mode, null, null, null) },
                    label = { Text(label) },
                )
            }
        }

        if (state.isComputingMask) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            )
        }

        if (maskConfig.mode != MaskMode.FULL_IMAGE) {
            OverlayColorSwatchRow(
                selectedColor = maskConfig.overlayColor,
                onSelect = { callbacks.onUpdateMask(null, null, null, it) },
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Invert Mask", style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.TextPrimary)
                Switch(
                    checked = maskConfig.invert,
                    onCheckedChange = { callbacks.onUpdateMask(null, null, it, null) },
                )
            }
            LabeledSlider("Edge Feather", "${(maskConfig.featherRadius * 100).roundToInt()}%", maskConfig.featherRadius, 0f..1f) {
                callbacks.onUpdateMask(null, it, null, null)
            }
            if (hasVortex) {
                OutlinedButton(
                    onClick = callbacks.onAutoPlaceSwirlsInMask,
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Auto-place Swirls in Mask")
                }
            }
        }
    }

    if (showAddLayerDialog) {
        AddPaperLayerDialog(
            onConfirm = { name, seedMode ->
                showAddLayerDialog = false
                callbacks.onAddPaperLayer(name, seedMode)
            },
            onDismiss = { showAddLayerDialog = false },
        )
    }

    renamingLayer?.let { target ->
        RenameLayerDialog(
            initialName = target.name,
            onConfirm = { newName ->
                renamingLayer = null
                callbacks.onRenamePaperLayer(target.id, newName)
            },
            onDismiss = { renamingLayer = null },
        )
    }
}

@Composable
private fun MaskEditToolbarContent(
    targetLabel: String,
    state: EditorUiState,
    callbacks: WorkspaceCallbacks,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = targetLabel,
                style = MaterialTheme.typography.labelLarge,
                color = ArtpertureColors.AccentAmber,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = callbacks.onToggleMaskOverlay,
                modifier = Modifier.size(30.dp),
            ) {
                Icon(
                    imageVector = if (state.showMaskOverlay) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    contentDescription = "Toggle overlay",
                    tint = Color(state.maskConfig.overlayColor.argb),
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(
                onClick = callbacks.onUndoMaskEdit,
                enabled = state.canUndoMask,
                modifier = Modifier.size(30.dp),
            ) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo mask stroke", modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = callbacks.onResetMaskToPreset,
                modifier = Modifier.size(30.dp),
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = "Reset mask", modifier = Modifier.size(18.dp))
            }
            TextButton(onClick = callbacks.onExitMaskEdit) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(2.dp))
                Text("Done")
            }
        }

        // Tool + Add/Subtract polarity chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = state.maskTool == MaskTool.BRUSH,
                onClick = { callbacks.onSelectMaskTool(MaskTool.BRUSH) },
                leadingIcon = { Icon(Icons.Default.Brush, contentDescription = null, modifier = Modifier.size(15.dp)) },
                label = { Text("Brush") },
            )
            FilterChip(
                selected = state.maskTool == MaskTool.POLYGON,
                onClick = { callbacks.onSelectMaskTool(MaskTool.POLYGON) },
                leadingIcon = { Icon(Icons.Default.Timeline, contentDescription = null, modifier = Modifier.size(15.dp)) },
                label = { Text("Point") },
            )
            Spacer(Modifier.weight(1f))
            val isAppliedErase = state.maskEditTarget == MaskEditTarget.APPLIED_STAGE
            FilterChip(
                selected = state.maskAddMode,
                onClick = { callbacks.onSetMaskAddMode(true) },
                label = { Text(if (isAppliedErase) "Restore +" else "Add +") },
            )
            FilterChip(
                selected = !state.maskAddMode,
                onClick = { callbacks.onSetMaskAddMode(false) },
                label = { Text(if (isAppliedErase) "Erase -" else "Sub -") },
            )
        }

        if (state.maskTool == MaskTool.BRUSH) {
            LabeledSlider("Brush Size", "${(state.brushSize * 100).roundToInt()}%", state.brushSize, 0.015f..0.28f) {
                callbacks.onUpdateBrushSize(it)
            }
            LabeledSlider("Hardness", "${(state.brushHardness * 100).roundToInt()}%", state.brushHardness, 0f..1f) {
                callbacks.onUpdateBrushHardness(it)
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Points: ${state.polygonPoints.size}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ArtpertureColors.TextSecondary,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = callbacks.onUndoPolygonPoint,
                    enabled = state.polygonPoints.isNotEmpty(),
                ) {
                    Text("Undo Pt")
                }
                OutlinedButton(
                    onClick = callbacks.onApplyPolygon,
                    enabled = state.polygonPoints.size >= 3,
                ) {
                    Text("Apply Shape")
                }
                TextButton(
                    onClick = callbacks.onCancelPolygon,
                    enabled = state.polygonPoints.isNotEmpty(),
                ) {
                    Text("Clear")
                }
            }
        }

        OverlayColorSwatchRow(
            selectedColor = state.maskConfig.overlayColor,
            onSelect = { callbacks.onUpdateMask(null, null, null, it) },
        )
    }
}

@Composable
private fun OverlayColorSwatchRow(
    selectedColor: MaskOverlayColor,
    onSelect: (MaskOverlayColor) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Overlay Tint", style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MaskOverlayColor.entries.forEach { swatch ->
                val isSelected = swatch == selectedColor
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(swatch.argb))
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) Color.White else ArtpertureColors.BorderSubtle,
                            shape = CircleShape,
                        )
                        .clickable { onSelect(swatch) },
                )
            }
        }
    }
}

@Composable
private fun AddPaperLayerDialog(
    onConfirm: (name: String, seedMode: MaskMode?) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("Custom Layer") }
    var seedMode by remember { mutableStateOf<MaskMode?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add 3D Paper Layer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Layer Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Seed Shape From", style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.TextSecondary)
                val options = listOf<Pair<MaskMode?, String>>(
                    null to "Blank (Paint)",
                    MaskMode.SKY_ONLY to "Sky",
                    MaskMode.SUBJECT_ONLY to "Subject",
                    MaskMode.FOREGROUND_ONLY to "Foreground",
                    MaskMode.BACKGROUND_ONLY to "Background",
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(options, key = { it.first?.name ?: "BLANK" }, contentType = { "seed_mode" }) { (mode, label) ->
                        FilterChip(
                            selected = seedMode == mode,
                            onClick = { seedMode = mode },
                            label = { Text(label) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name, seedMode) }) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun RenameLayerDialog(
    initialName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename Layer") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Layer Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun ColorTabContent(
    activeStyleId: String,
    effects: List<EffectConfig>,
    isColorModified: Boolean,
    callbacks: WorkspaceCallbacks,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        // Explicit color status badge + reset
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isColorModified) {
                    ArtpertureColors.AccentAmber.copy(alpha = 0.18f)
                } else {
                    Color(0xFF2D5E40).copy(alpha = 0.35f)
                },
            ) {
                Text(
                    text = if (isColorModified) "Color Modified" else "Original Colors Preserved",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isColorModified) ArtpertureColors.AccentAmber else Color(0xFF8BE0A8),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            if (isColorModified) {
                TextButton(onClick = callbacks.onResetColor) {
                    Text("Reset Colors")
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Style-specific optional color & appearance controls
        effects.filterIsInstance<FauvismConfig>().firstOrNull()?.let { cfg ->
            Text("Optional Fauvist Color Remap", style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.TextSecondary)
            LabeledSlider("Color Wildness", "${(cfg.colorWildness * 100).roundToInt()}%", cfg.colorWildness, 0f..1f) {
                callbacks.onUpdateFauvism(null, null, null, null, it, null, null)
            }
            LabeledSlider("Hue Shift", "${cfg.hueShiftDeg.roundToInt()}°", cfg.hueShiftDeg, -90f..90f) {
                callbacks.onUpdateFauvism(null, null, null, null, null, it, null)
            }
            HorizontalDivider(color = ArtpertureColors.BorderSubtle, modifier = Modifier.padding(vertical = 6.dp))
        }

        effects.filterIsInstance<PaperCut3DConfig>().firstOrNull()?.let { cfg ->
            Text("Paper Palette (Optional)", style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    PaperCutPalette.PHOTO_MATTE to "Original",
                    PaperCutPalette.MOONLIT_TEAL to "Moonlit Teal",
                    PaperCutPalette.WARM_TERRACOTTA to "Terracotta",
                ).forEach { (pal, label) ->
                    FilterChip(
                        selected = cfg.palette == pal,
                        onClick = { callbacks.onUpdatePaperCut3D(pal, null, null, null, null, null, null, null, null, null) },
                        label = { Text(label) },
                    )
                }
            }
            Text("Shadowbox Frame (Optional)", style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    PaperCutFrame.NONE to "Full Bleed",
                    PaperCutFrame.CIRCLE to "Circle Box",
                    PaperCutFrame.ROUNDED_RECT to "Mat Frame",
                ).forEach { (frm, label) ->
                    FilterChip(
                        selected = cfg.frame == frm,
                        onClick = { callbacks.onUpdatePaperCut3D(null, frm, null, null, null, null, null, null, null, null) },
                        label = { Text(label) },
                    )
                }
            }
            HorizontalDivider(color = ArtpertureColors.BorderSubtle, modifier = Modifier.padding(vertical = 6.dp))
        }

        effects.filterIsInstance<ConstructivismConfig>().firstOrNull()?.let { cfg ->
            Text("Poster Palette (Optional)", style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    ConstructivismColorMode.PHOTO_STRONGEST to "Original",
                    ConstructivismColorMode.RODCHENKO to "Rodchenko",
                    ConstructivismColorMode.INDUSTRIAL to "Industrial",
                ).forEach { (mode, label) ->
                    FilterChip(
                        selected = cfg.colorMode == mode,
                        onClick = { callbacks.onUpdateConstructivism(mode, null, null, null, null, null) },
                        label = { Text(label) },
                    )
                }
            }
            HorizontalDivider(color = ArtpertureColors.BorderSubtle, modifier = Modifier.padding(vertical = 6.dp))
        }

        effects.filterIsInstance<CubismConfig>().firstOrNull()?.let { cfg ->
            Text("Cubism Palette (Optional)", style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    CubismPalette.PHOTO_SYNTHETIC to "Original",
                    CubismPalette.ANALYTICAL_OCHRE to "Analytical Ochre",
                ).forEach { (pal, label) ->
                    FilterChip(
                        selected = cfg.palette == pal,
                        onClick = { callbacks.onUpdateCubism(null, pal, null, null, null, null, null, null, null) },
                        label = { Text(label) },
                    )
                }
            }
            HorizontalDivider(color = ArtpertureColors.BorderSubtle, modifier = Modifier.padding(vertical = 6.dp))
        }

        effects.filterIsInstance<MangaConfig>().firstOrNull()?.let { cfg ->
            Text("Manga Ink & Color Mode", style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    MangaColorMode.CLASSIC_BW to "Classic B&W",
                    MangaColorMode.COLOR_MANGA to "Color Manga",
                    MangaColorMode.WARM_PRINT to "Warm Print",
                ).forEach { (mode, label) ->
                    FilterChip(
                        selected = cfg.colorMode == mode,
                        onClick = { callbacks.onUpdateManga(mode, null, null, null, null, null) },
                        label = { Text(label) },
                    )
                }
            }
            HorizontalDivider(color = ArtpertureColors.BorderSubtle, modifier = Modifier.padding(vertical = 6.dp))
        }

        // Stackable 3D LUT Color Grade
        val lut = effects.filterIsInstance<LutGradeConfig>().firstOrNull()
        if (activeStyleId == PresetCatalog.STYLE_LUT_GRADE) {
            if (lut != null) {
                LutGradeControls(lut, callbacks.onUpdateLutGrade, callbacks.onPickCustomLut)
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("3D LUT Color Grade", style = MaterialTheme.typography.labelLarge, color = ArtpertureColors.TextPrimary)
                Switch(checked = lut != null, onCheckedChange = callbacks.onToggleStackedLut)
            }
            if (lut != null) {
                LutGradeControls(lut, callbacks.onUpdateLutGrade, callbacks.onPickCustomLut)
            }
        }
    }
}

@Composable
private fun LutGradeControls(
    config: LutGradeConfig,
    onUpdate: (lutId: String?, clearCustomUri: Boolean, intensity: Float?, opacity: Float?) -> Unit,
    onPickCustomLut: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            LutGradeConfig.BUILTIN_LUT_STARRY to "Starry Cobalt",
            LutGradeConfig.BUILTIN_LUT_SUNSET to "Warm Sunset",
            LutGradeConfig.BUILTIN_LUT_CHIAROSCURO to "Chiaroscuro",
        ).forEach { (id, label) ->
            FilterChip(
                selected = config.customLutUri == null && config.lutId == id,
                onClick = { onUpdate(id, true, null, null) },
                label = { Text(label) },
            )
        }
    }
    OutlinedButton(onClick = onPickCustomLut, modifier = Modifier.padding(vertical = 4.dp)) {
        Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(if (config.customLutUri != null) "Custom .cube Active (Replace)" else "Import .cube 3D LUT")
    }
    LabeledSlider("Grade Intensity", "${(config.intensity * 100).roundToInt()}%", config.intensity, 0f..1f) {
        onUpdate(null, false, it, null)
    }
}

@Composable
private fun AdvancedToggle(expanded: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Advanced", style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.TextSecondary)
        Icon(
            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = null,
            tint = ArtpertureColors.TextSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun OpacitySlider(opacity: Float, onChange: (Float) -> Unit) {
    LabeledSlider("Effect Opacity", "${(opacity * 100).roundToInt()}%", opacity, 0f..1f, onValueChange = onChange)
}

@Composable
private fun SavePresetDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save Custom Preset") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Preset name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.TextPrimary)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.AccentAmber)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = ArtpertureColors.AccentAmber,
                activeTrackColor = ArtpertureColors.AccentAmber,
                inactiveTrackColor = ArtpertureColors.SurfaceElevated,
            ),
        )
    }
}
