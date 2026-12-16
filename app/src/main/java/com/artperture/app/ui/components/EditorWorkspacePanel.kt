package com.artperture.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Cyclone
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artperture.app.domain.PresetCatalog
import com.artperture.app.domain.StyleCategory
import com.artperture.app.domain.StyleDescriptor
import com.artperture.app.domain.SwirlAnchorGenerator
import com.artperture.app.model.ArtPreset
import com.artperture.app.model.ConstructivismColorMode
import com.artperture.app.model.ConstructivismConfig
import com.artperture.app.model.CubismConfig
import com.artperture.app.model.CubismPalette
import com.artperture.app.model.EffectConfig
import com.artperture.app.model.FauvismConfig
import com.artperture.app.model.KuwaharaConfig
import com.artperture.app.model.LutGradeConfig
import com.artperture.app.model.MaskConfig
import com.artperture.app.model.MaskMode
import com.artperture.app.model.PaperCut3DConfig
import com.artperture.app.model.PaperCutFrame
import com.artperture.app.model.PaperCutPalette
import com.artperture.app.model.PointillismConfig
import com.artperture.app.model.ShatteredGlassConfig
import com.artperture.app.model.ShatteredGlassMode
import com.artperture.app.model.StainedGlassConfig
import com.artperture.app.model.VortexSwirlConfig
import com.artperture.app.ui.EditorTab
import com.artperture.app.ui.EditorUiState
import com.artperture.app.ui.theme.ArtpertureColors
import kotlin.math.roundToInt

data class WorkspaceCallbacks(
    val onSelectTab: (EditorTab) -> Unit,
    val onToggleExpanded: () -> Unit,
    val onSelectCategory: (StyleCategory?) -> Unit,
    val onSelectStyle: (String) -> Unit,
    val onSelectPreset: (ArtPreset) -> Unit,
    val onResetStyle: () -> Unit,
    val onResetColor: () -> Unit,
    val onSavePreset: (String) -> Unit,
    val onDeleteUserPreset: (String) -> Unit,
    val onPickCustomLut: () -> Unit,
    val onRandomizeSwirlSeed: () -> Unit,
    val onRandomizeShatterSeed: () -> Unit,
    val onUpdateSwirl: (radiusScale: Float?, twistScale: Float?, swirlCount: Int?, seed: Int?, opacity: Float?) -> Unit,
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
    val onTogglePaperLayerVisibility: (Int) -> Unit,
    val onMovePaperLayer: (Int, Int) -> Unit,
    val onUpdatePaperLayerDepth: (Int, Float) -> Unit,
    val onUpdateCubism: (palette: CubismPalette?, facetSize: Float?, fractureShift: Float?, angleJitter: Float?, edgeInk: Float?, opacity: Float?) -> Unit,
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
    val onUpdateMask: (mode: MaskMode?, featherRadius: Float?, invert: Boolean?) -> Unit,
    val onAutoPlaceSwirlsInMask: () -> Unit,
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
                    .height(192.dp)
                    .padding(top = 8.dp),
            ) {
                when (state.activeTab) {
                    EditorTab.STYLES -> StylesTabContent(
                        activeStyleId = state.activeStyleId,
                        activePresetId = state.activePresetId,
                        selectedCategory = state.selectedStyleCategory,
                        userPresets = state.userPresets,
                        onSelectCategory = callbacks.onSelectCategory,
                        onSelectStyle = callbacks.onSelectStyle,
                        onSelectPreset = callbacks.onSelectPreset,
                        onSaveClick = { showSaveDialog = true },
                        onDeleteUserPreset = callbacks.onDeleteUserPreset,
                        onResetStyle = callbacks.onResetStyle,
                    )
                    EditorTab.ADJUST -> AdjustTabContent(
                        effects = state.effects,
                        callbacks = callbacks,
                    )
                    EditorTab.LAYERS -> LayersTabContent(
                        effects = state.effects,
                        maskConfig = state.maskConfig,
                        isComputingMask = state.isComputingMask,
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
                Triple(EditorTab.LAYERS, Icons.Default.Layers, state.maskConfig.mode != MaskMode.FULL_IMAGE),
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
    selectedCategory: StyleCategory?,
    userPresets: List<ArtPreset>,
    onSelectCategory: (StyleCategory?) -> Unit,
    onSelectStyle: (String) -> Unit,
    onSelectPreset: (ArtPreset) -> Unit,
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
                    selected = style.id == activeStyleId,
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
    PresetCatalog.STYLE_POST_IMPRESSIONISM -> Icons.Default.Brush
    PresetCatalog.STYLE_PAPER_CUT_3D -> Icons.Default.Layers
    PresetCatalog.STYLE_FAUVISM -> Icons.Default.ColorLens
    PresetCatalog.STYLE_SHATTERED_GLASS -> Icons.Default.BrokenImage
    PresetCatalog.STYLE_CONSTRUCTIVISM -> Icons.Default.AutoAwesome
    PresetCatalog.STYLE_LOW_POLY -> Icons.Default.GridView
    PresetCatalog.STYLE_CUBISM -> Icons.Default.GridView
    PresetCatalog.STYLE_POINTILLISM -> Icons.Default.Grain
    PresetCatalog.STYLE_STAINED_GLASS -> Icons.Default.Window
    else -> Icons.Default.Palette
}

@Composable
private fun AdjustTabContent(
    effects: List<EffectConfig>,
    callbacks: WorkspaceCallbacks,
) {
    var showAdvanced by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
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
            LabeledSlider("Shard Density", "${cfg.shardDensity.roundToInt()}", cfg.shardDensity, 4f..26f) {
                callbacks.onUpdateShatteredGlass(null, it, null, null, null, null, null)
            }
            LabeledSlider("Refraction Shift", "${(cfg.shiftStrength * 100).roundToInt()}%", cfg.shiftStrength, 0f..1f) {
                callbacks.onUpdateShatteredGlass(null, null, it, null, null, null, null)
            }
            LabeledSlider("Crack Highlight", "${(cfg.crackHighlight * 100).roundToInt()}%", cfg.crackHighlight, 0f..1f) {
                callbacks.onUpdateShatteredGlass(null, null, null, it, null, null, null)
            }
            AdvancedToggle(showAdvanced) { showAdvanced = !showAdvanced }
            if (showAdvanced) {
                LabeledSlider("Fragment Variation", "${(cfg.fragmentVariation * 100).roundToInt()}%", cfg.fragmentVariation, 0f..1f) {
                    callbacks.onUpdateShatteredGlass(null, null, null, null, it, null, null)
                }
                LabeledSlider("Depth & Bevel", "${(cfg.depthRefraction * 100).roundToInt()}%", cfg.depthRefraction, 0f..1f) {
                    callbacks.onUpdateShatteredGlass(null, null, null, null, null, it, null)
                }
                if (cfg.mode == ShatteredGlassMode.FLAT) {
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
                } else {
                    Text(
                        text = "Drag crimson crosshair on preview to move impact center",
                        style = MaterialTheme.typography.bodySmall,
                        color = ArtpertureColors.TextSecondary,
                    )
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

        effects.filterIsInstance<CubismConfig>().firstOrNull()?.let { cfg ->
            LabeledSlider("Facet Size", "${(cfg.facetSize * 1000).roundToInt()}", cfg.facetSize, 0.03f..0.15f) {
                callbacks.onUpdateCubism(null, it, null, null, null, null)
            }
            LabeledSlider("Fracture Shift", "${(cfg.fractureShift * 100).roundToInt()}%", cfg.fractureShift, 0f..1f) {
                callbacks.onUpdateCubism(null, null, it, null, null, null)
            }
            LabeledSlider("Edge Ink", "${(cfg.edgeInk * 100).roundToInt()}%", cfg.edgeInk, 0f..1f) {
                callbacks.onUpdateCubism(null, null, null, null, it, null)
            }
            AdvancedToggle(showAdvanced) { showAdvanced = !showAdvanced }
            if (showAdvanced) {
                LabeledSlider("Angle Jitter", "${(cfg.angleJitter * 100).roundToInt()}%", cfg.angleJitter, 0f..1f) {
                    callbacks.onUpdateCubism(null, null, null, it, null, null)
                }
                OpacitySlider(cfg.opacity) { callbacks.onUpdateCubism(null, null, null, null, null, it) }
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
    }
}

@Composable
private fun LayersTabContent(
    effects: List<EffectConfig>,
    maskConfig: MaskConfig,
    isComputingMask: Boolean,
    callbacks: WorkspaceCallbacks,
) {
    val paperCfg = effects.filterIsInstance<PaperCut3DConfig>().firstOrNull()
    val hasVortex = effects.any { it is VortexSwirlConfig }
    var selectedLayerId by remember(paperCfg?.layerCount) { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        if (paperCfg != null) {
            Text(
                text = "3D Paper Cut Layer Stack (Top = Front)",
                style = MaterialTheme.typography.labelLarge,
                color = ArtpertureColors.TextPrimary,
            )
            LabeledSlider("Layer Count", "${paperCfg.layerCount}", paperCfg.layerCount.toFloat(), 3f..7f, steps = 3) {
                callbacks.onUpdatePaperCut3D(null, null, it.roundToInt(), null, null, null, null, null, null, null)
            }
            LabeledSlider("Layer Spacing", "${(paperCfg.layerSpacing * 100).roundToInt()}%", paperCfg.layerSpacing, 0f..1f) {
                callbacks.onUpdatePaperCut3D(null, null, null, null, null, it, null, null, null, null)
            }

            val orderedLayers = paperCfg.layers.sortedByDescending { it.orderIndex }
            orderedLayers.forEach { layer ->
                val isSelected = layer.id == selectedLayerId
                Surface(
                    onClick = { selectedLayerId = layer.id },
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) ArtpertureColors.SurfaceElevated else Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { callbacks.onTogglePaperLayerVisibility(layer.id) },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                imageVector = if (layer.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = "Toggle layer visibility",
                                tint = if (layer.visible) ArtpertureColors.AccentAmber else ArtpertureColors.TextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Text(
                            text = layer.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (layer.visible) ArtpertureColors.TextPrimary else ArtpertureColors.TextSecondary,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { callbacks.onMovePaperLayer(layer.id, +1) },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Bring forward", modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = { callbacks.onMovePaperLayer(layer.id, -1) },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Send backward", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            orderedLayers.firstOrNull { it.id == selectedLayerId }?.let { sel ->
                LabeledSlider(
                    label = "${sel.label} Depth Offset",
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
        Text(
            text = "Selective Subject / Sky Mask",
            style = MaterialTheme.typography.labelLarge,
            color = ArtpertureColors.TextPrimary,
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                MaskMode.FULL_IMAGE to "Full Image",
                MaskMode.SKY_ONLY to "Sky Only",
                MaskMode.BACKGROUND_ONLY to "Background",
            ).forEach { (mode, label) ->
                FilterChip(
                    selected = maskConfig.mode == mode,
                    onClick = { callbacks.onUpdateMask(mode, null, null) },
                    label = { Text(label) },
                )
            }
        }

        if (isComputingMask) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            )
        }

        if (maskConfig.mode != MaskMode.FULL_IMAGE) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Invert Mask", style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.TextPrimary)
                Switch(
                    checked = maskConfig.invert,
                    onCheckedChange = { callbacks.onUpdateMask(null, null, it) },
                )
            }
            LabeledSlider("Edge Feather", "${(maskConfig.featherRadius * 100).roundToInt()}%", maskConfig.featherRadius, 0f..1f) {
                callbacks.onUpdateMask(null, it, null)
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
                        onClick = { callbacks.onUpdateCubism(pal, null, null, null, null, null) },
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
