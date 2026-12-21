package com.artperture.app.domain

import com.artperture.app.model.InteractiveTilesConfig
import com.artperture.app.model.TileCellState
import com.artperture.app.model.TileFilterKind
import com.artperture.app.model.TileProportionMode
import com.artperture.app.model.TileTreatment
import kotlin.math.roundToInt

object InteractiveTilesLogic {
    const val MIN_GRID = 2
    const val MAX_GRID = 16
    const val MAX_RECENT_COLORS = 8
    const val MAX_EXTERNAL_SLOTS = 3
    const val MAX_UNDO_STEPS = 30

    fun tileKey(col: Int, row: Int): String = "$col,$row"

    fun parseTileKey(key: String): Pair<Int, Int>? {
        val parts = key.split(',')
        if (parts.size != 2) return null
        val c = parts[0].toIntOrNull() ?: return null
        val r = parts[1].toIntOrNull() ?: return null
        return c to r
    }

    fun effectiveGridDims(
        config: InteractiveTilesConfig,
        imageWidth: Int,
        imageHeight: Int,
    ): Pair<Int, Int> {
        val cols = config.columns.coerceIn(MIN_GRID, MAX_GRID)
        val rows = when (config.proportionMode) {
            TileProportionMode.SQUARE_FIT -> {
                if (imageWidth > 0 && imageHeight > 0) {
                    (cols.toFloat() * imageHeight.toFloat() / imageWidth.toFloat())
                        .roundToInt()
                        .coerceIn(MIN_GRID, MAX_GRID)
                } else {
                    config.rows.coerceIn(MIN_GRID, MAX_GRID)
                }
            }
            TileProportionMode.CUSTOM_GRID -> config.rows.coerceIn(MIN_GRID, MAX_GRID)
        }
        return cols to rows
    }

    fun nextTreatment(current: TileTreatment): TileTreatment = when (current) {
        TileTreatment.ORIGINAL -> TileTreatment.FLAT_COLOR
        TileTreatment.FLAT_COLOR -> TileTreatment.FILTER
        TileTreatment.FILTER -> TileTreatment.ORIGINAL
    }

    fun cellStateFor(config: InteractiveTilesConfig, key: String): TileCellState =
        config.tiles[key] ?: TileCellState(
            treatment = TileTreatment.ORIGINAL,
            flatColorArgb = config.defaultFlatColorArgb,
            filterKind = config.defaultFilterKind,
            filterStrength = 1f,
        )

    fun tapTile(
        config: InteractiveTilesConfig,
        col: Int,
        row: Int,
        selectOnly: Boolean = false,
    ): InteractiveTilesConfig {
        if (selectOnly) return config
        val key = tileKey(col, row)
        val current = cellStateFor(config, key)
        val next = current.copy(treatment = nextTreatment(current.treatment))
        return config.copy(tiles = config.tiles + (key to next))
    }

    fun updateTile(
        config: InteractiveTilesConfig,
        key: String,
        transform: (TileCellState) -> TileCellState,
    ): InteractiveTilesConfig {
        val current = cellStateFor(config, key)
        val updated = transform(current)
        return config.copy(tiles = config.tiles + (key to updated))
    }

    fun pushRecentColor(recent: List<Long>, argb: Long): List<Long> {
        val deduped = recent.filterNot { it == argb }
        return (listOf(argb) + deduped).take(MAX_RECENT_COLORS)
    }

    fun resetTile(config: InteractiveTilesConfig, key: String): InteractiveTilesConfig {
        if (key !in config.tiles) return config
        return config.copy(tiles = config.tiles - key)
    }

    fun resetAllTiles(config: InteractiveTilesConfig): InteractiveTilesConfig {
        if (config.tiles.isEmpty()) return config
        return config.copy(tiles = emptyMap())
    }

    fun fillUneditedTiles(
        config: InteractiveTilesConfig,
        cols: Int,
        rows: Int,
        template: TileCellState,
    ): InteractiveTilesConfig {
        if (template.treatment == TileTreatment.ORIGINAL) return config
        val nextTiles = config.tiles.toMutableMap()
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val key = tileKey(c, r)
                val existing = nextTiles[key]
                if (existing == null || existing.treatment == TileTreatment.ORIGINAL) {
                    nextTiles[key] = template
                }
            }
        }
        return config.copy(tiles = nextTiles)
    }

    fun activeExternalFilterSlots(config: InteractiveTilesConfig): List<TileFilterKind> {
        val result = ArrayList<TileFilterKind>(MAX_EXTERNAL_SLOTS)
        for (cell in config.tiles.values) {
            if (cell.treatment == TileTreatment.FILTER && cell.filterKind.isExternalTier2) {
                if (cell.filterKind !in result) {
                    result.add(cell.filterKind)
                    if (result.size >= MAX_EXTERNAL_SLOTS) break
                }
            }
        }
        return result
    }

    fun canAssignFilterKind(
        config: InteractiveTilesConfig,
        targetKey: String,
        kind: TileFilterKind,
    ): Boolean {
        if (!kind.isExternalTier2) return true
        val activeWithoutTarget = LinkedHashSet<TileFilterKind>()
        for ((k, cell) in config.tiles) {
            if (k == targetKey) continue
            if (cell.treatment == TileTreatment.FILTER && cell.filterKind.isExternalTier2) {
                activeWithoutTarget.add(cell.filterKind)
            }
        }
        return kind in activeWithoutTarget || activeWithoutTarget.size < MAX_EXTERNAL_SLOTS
    }
}

class TileHistoryStack(private val maxDepth: Int = InteractiveTilesLogic.MAX_UNDO_STEPS) {
    private val undoStack = ArrayDeque<InteractiveTilesConfig>()
    private val redoStack = ArrayDeque<InteractiveTilesConfig>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val undoSize: Int get() = undoStack.size
    val redoSize: Int get() = redoStack.size

    fun pushSnapshot(previous: InteractiveTilesConfig) {
        if (undoStack.lastOrNull() == previous) return
        if (undoStack.size >= maxDepth) {
            undoStack.removeFirst()
        }
        undoStack.addLast(previous)
        redoStack.clear()
    }

    fun undo(current: InteractiveTilesConfig): InteractiveTilesConfig? {
        if (undoStack.isEmpty()) return null
        val prev = undoStack.removeLast()
        if (redoStack.size >= maxDepth) {
            redoStack.removeFirst()
        }
        redoStack.addLast(current)
        return prev
    }

    fun redo(current: InteractiveTilesConfig): InteractiveTilesConfig? {
        if (redoStack.isEmpty()) return null
        val next = redoStack.removeLast()
        if (undoStack.size >= maxDepth) {
            undoStack.removeFirst()
        }
        undoStack.addLast(current)
        return next
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }
}
