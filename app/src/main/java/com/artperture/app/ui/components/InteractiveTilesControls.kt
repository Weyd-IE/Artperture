package com.artperture.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.artperture.app.domain.InteractiveTilesLogic
import com.artperture.app.model.InteractiveTilesConfig
import com.artperture.app.model.TileFilterKind
import com.artperture.app.model.TileProportionMode
import com.artperture.app.model.TileTreatment
import com.artperture.app.ui.theme.ArtpertureColors
import kotlin.math.roundToInt

data class InteractiveTilesCallbacks(
    val onToggleSelectOnly: () -> Unit,
    val onUndoTile: () -> Unit,
    val onRedoTile: () -> Unit,
    val onSetTileTreatment: (TileTreatment) -> Unit,
    val onSetTileFlatColor: (Long) -> Unit,
    val onSetTileFilterKind: (TileFilterKind) -> Unit,
    val onSetTileFilterStrength: (Float) -> Unit,
    val onResetSelectedTile: () -> Unit,
    val onFillUneditedTiles: () -> Unit,
    val onResetAllTiles: () -> Unit,
    val onUpdateGrid: (
        columns: Int?,
        rows: Int?,
        proportionMode: TileProportionMode?,
        showBorders: Boolean?,
        gutterWidth: Float?,
        borderColorArgb: Long?,
        opacity: Float?,
    ) -> Unit,
)

@Composable
fun InteractiveTilesControls(
    config: InteractiveTilesConfig,
    selectedTileKey: String?,
    tapSelectOnly: Boolean,
    canUndoTile: Boolean,
    canRedoTile: Boolean,
    imageWidth: Int,
    imageHeight: Int,
    callbacks: InteractiveTilesCallbacks,
) {
    // 0 = Tile contextual editor, 1 = Grid settings
    var subtab by remember { mutableIntStateOf(0) }

    // Auto-focus Tile tab whenever user taps a tile on canvas
    LaunchedEffect(selectedTileKey) {
        if (selectedTileKey != null) subtab = 0
    }

    val (effCols, effRows) = InteractiveTilesLogic.effectiveGridDims(config, imageWidth, imageHeight)
    val parsedKey = selectedTileKey?.let { InteractiveTilesLogic.parseTileKey(it) }
    val selectedCell = selectedTileKey?.let { InteractiveTilesLogic.cellStateFor(config, it) }
    val activeTier2Slots = remember(config.tiles) { InteractiveTilesLogic.activeExternalFilterSlots(config) }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Compact header: Tile / Grid subtab + Undo/Redo + Cycle/Select mode toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = subtab == 0,
                    onClick = { subtab = 0 },
                    label = {
                        Text(
                            if (parsedKey != null) "Tile (${parsedKey.first + 1},${parsedKey.second + 1})" else "Tile"
                        )
                    },
                )
                FilterChip(
                    selected = subtab == 1,
                    onClick = { subtab = 1 },
                    label = { Text("Grid ${effCols}×${effRows}") },
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = callbacks.onUndoTile,
                    enabled = canUndoTile,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Undo tile edit",
                        tint = if (canUndoTile) ArtpertureColors.TextPrimary else ArtpertureColors.TextSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = callbacks.onRedoTile,
                    enabled = canRedoTile,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Redo tile edit",
                        tint = if (canRedoTile) ArtpertureColors.TextPrimary else ArtpertureColors.TextSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        if (subtab == 0) {
            // Tap mode toggle + Reset Tile
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = !tapSelectOnly,
                    onClick = callbacks.onToggleSelectOnly,
                    label = { Text(if (tapSelectOnly) "Tap: Select" else "Tap: Cycle") },
                )
                if (selectedTileKey != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (selectedCell != null && selectedCell.treatment != TileTreatment.ORIGINAL) {
                            TextButton(onClick = callbacks.onFillUneditedTiles) {
                                Icon(Icons.Default.FormatColorFill, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("Fill Unedited")
                            }
                        }
                        IconButton(
                            onClick = callbacks.onResetSelectedTile,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.RestartAlt,
                                contentDescription = "Reset selected tile",
                                tint = ArtpertureColors.TextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            if (selectedTileKey == null || selectedCell == null) {
                Text(
                    text = "Tap any tile on the photo to cycle Original → Flat Color → Filter.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ArtpertureColors.TextSecondary,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                // Direct treatment pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TileTreatment.entries.forEach { treatment ->
                        FilterChip(
                            selected = selectedCell.treatment == treatment,
                            onClick = { callbacks.onSetTileTreatment(treatment) },
                            label = {
                                Text(
                                    when (treatment) {
                                        TileTreatment.ORIGINAL -> "Original"
                                        TileTreatment.FLAT_COLOR -> "Flat Color"
                                        TileTreatment.FILTER -> "Filter"
                                    }
                                )
                            },
                        )
                    }
                }

                when (selectedCell.treatment) {
                    TileTreatment.ORIGINAL -> {
                        Text(
                            text = "Unmodified photo tile. Tap again or pick Flat Color / Filter above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ArtpertureColors.TextSecondary,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                    TileTreatment.FLAT_COLOR -> {
                        ArtColorPickerRow(
                            label = "Tile Color",
                            selectedArgb = selectedCell.flatColorArgb,
                            recentColors = config.recentColorsArgb,
                            onSelect = callbacks.onSetTileFlatColor,
                        )
                    }
                    TileTreatment.FILTER -> {
                        if (activeTier2Slots.isNotEmpty()) {
                            Text(
                                text = "Artperture Preset Slots: ${activeTier2Slots.size}/${InteractiveTilesLogic.MAX_EXTERNAL_SLOTS}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ArtpertureColors.AccentAmber,
                                modifier = Modifier.padding(bottom = 2.dp),
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(TileFilterKind.entries, key = { it.name }) { kind ->
                                FilterChip(
                                    selected = selectedCell.filterKind == kind,
                                    onClick = { callbacks.onSetTileFilterKind(kind) },
                                    label = { Text(kind.label) },
                                )
                            }
                        }
                        TileSlider(
                            label = "Filter Strength",
                            valueText = "${(selectedCell.filterStrength * 100).roundToInt()}%",
                            value = selectedCell.filterStrength,
                            range = 0f..1f,
                            onChange = callbacks.onSetTileFilterStrength,
                        )
                    }
                }
            }
        } else {
            // Grid customization subtab
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = config.proportionMode == TileProportionMode.SQUARE_FIT,
                    onClick = { callbacks.onUpdateGrid(null, null, TileProportionMode.SQUARE_FIT, null, null, null, null) },
                    label = { Text("Square Auto") },
                )
                FilterChip(
                    selected = config.proportionMode == TileProportionMode.CUSTOM_GRID,
                    onClick = { callbacks.onUpdateGrid(null, null, TileProportionMode.CUSTOM_GRID, null, null, null, null) },
                    label = { Text("Custom Grid") },
                )
            }
            TileSlider(
                label = "Columns",
                valueText = "${config.columns}",
                value = config.columns.toFloat(),
                range = InteractiveTilesLogic.MIN_GRID.toFloat()..InteractiveTilesLogic.MAX_GRID.toFloat(),
                onChange = { callbacks.onUpdateGrid(it.roundToInt(), null, null, null, null, null, null) },
            )
            if (config.proportionMode == TileProportionMode.CUSTOM_GRID) {
                TileSlider(
                    label = "Rows",
                    valueText = "${config.rows}",
                    value = config.rows.toFloat(),
                    range = InteractiveTilesLogic.MIN_GRID.toFloat()..InteractiveTilesLogic.MAX_GRID.toFloat(),
                    onChange = { callbacks.onUpdateGrid(null, it.roundToInt(), null, null, null, null, null) },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Show Borders", style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.TextPrimary)
                Switch(
                    checked = config.showBorders,
                    onCheckedChange = { callbacks.onUpdateGrid(null, null, null, it, null, null, null) },
                )
            }
            if (config.showBorders) {
                TileSlider(
                    label = "Grid Spacing",
                    valueText = "${(config.gutterWidth * 100f).roundToInt()}%",
                    value = config.gutterWidth,
                    range = 0f..0.08f,
                    onChange = { callbacks.onUpdateGrid(null, null, null, null, it, null, null) },
                )
                ArtColorPickerRow(
                    label = "Border Color",
                    selectedArgb = config.borderColorArgb,
                    onSelect = { callbacks.onUpdateGrid(null, null, null, null, null, it, null) },
                )
            }
            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = callbacks.onResetAllTiles,
                enabled = config.tiles.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Reset All Tiles (${config.tiles.size} edited)")
            }
            TileSlider(
                label = "Effect Opacity",
                valueText = "${(config.opacity * 100).roundToInt()}%",
                value = config.opacity,
                range = 0f..1f,
                onChange = { callbacks.onUpdateGrid(null, null, null, null, null, null, it) },
            )
        }
    }
}

@Composable
private fun TileSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.TextPrimary)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.AccentAmber)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = ArtpertureColors.AccentAmber,
                activeTrackColor = ArtpertureColors.AccentAmber,
                inactiveTrackColor = ArtpertureColors.SurfaceElevated,
            ),
        )
    }
}
