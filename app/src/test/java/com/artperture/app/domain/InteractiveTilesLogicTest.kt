package com.artperture.app.domain

import com.artperture.app.model.InteractiveTilesConfig
import com.artperture.app.model.TileCellState
import com.artperture.app.model.TileFilterKind
import com.artperture.app.model.TileProportionMode
import com.artperture.app.model.TileTreatment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InteractiveTilesLogicTest {

    @Test
    fun squareFitComputesAspectPreservingRowsAcrossRatios() {
        val cfg = InteractiveTilesConfig(columns = 8, rows = 6, proportionMode = TileProportionMode.SQUARE_FIT)

        // 16:9 landscape -> round(8 * 9 / 16) = 5 (4.5 rounds to 5)
        assertEquals(8 to 5, InteractiveTilesLogic.effectiveGridDims(cfg, 1600, 900))
        // 9:16 portrait -> round(8 * 16 / 9) = 14
        assertEquals(8 to 14, InteractiveTilesLogic.effectiveGridDims(cfg, 900, 1600))
        // 4:3 -> round(8 * 3 / 4) = 6
        assertEquals(8 to 6, InteractiveTilesLogic.effectiveGridDims(cfg, 4000, 3000))
        // 1:1 square -> 8x8
        assertEquals(8 to 8, InteractiveTilesLogic.effectiveGridDims(cfg, 1080, 1080))
        // Invalid dimensions fall back safely
        assertEquals(8 to 6, InteractiveTilesLogic.effectiveGridDims(cfg, 0, 0))

        // Custom grid honors explicit rows & clamps to 2..16
        val custom = InteractiveTilesConfig(columns = 20, rows = 1, proportionMode = TileProportionMode.CUSTOM_GRID)
        assertEquals(16 to 2, InteractiveTilesLogic.effectiveGridDims(custom, 1600, 900))
    }

    @Test
    fun tapCyclingFollowsFixedOrderAndPreservesPerTilePreferences() {
        val base = InteractiveTilesConfig(
            defaultFlatColorArgb = 0xFFFFFFFFL,
            defaultFilterKind = TileFilterKind.COOL_MINT,
        )
        val key = InteractiveTilesLogic.tileKey(2, 1)

        // Tap 1: ORIGINAL -> FLAT_COLOR
        val s1 = InteractiveTilesLogic.tapTile(base, 2, 1)
        assertEquals(TileTreatment.FLAT_COLOR, s1.tiles[key]?.treatment)
        assertEquals(0xFFFFFFFFL, s1.tiles[key]?.flatColorArgb)

        // Customize tile color to violet
        val sCustomColor = InteractiveTilesLogic.updateTile(s1, key) { it.copy(flatColorArgb = 0xFFA855F7L) }

        // Tap 2: FLAT_COLOR -> FILTER (preserves custom color)
        val s2 = InteractiveTilesLogic.tapTile(sCustomColor, 2, 1)
        assertEquals(TileTreatment.FILTER, s2.tiles[key]?.treatment)
        assertEquals(0xFFA855F7L, s2.tiles[key]?.flatColorArgb)
        assertEquals(TileFilterKind.COOL_MINT, s2.tiles[key]?.filterKind)

        // Tap 3: FILTER -> ORIGINAL
        val s3 = InteractiveTilesLogic.tapTile(s2, 2, 1)
        assertEquals(TileTreatment.ORIGINAL, s3.tiles[key]?.treatment)

        // Tap 4: ORIGINAL -> FLAT_COLOR still remembers custom violet!
        val s4 = InteractiveTilesLogic.tapTile(s3, 2, 1)
        assertEquals(TileTreatment.FLAT_COLOR, s4.tiles[key]?.treatment)
        assertEquals(0xFFA855F7L, s4.tiles[key]?.flatColorArgb)

        // selectOnly = true does not mutate
        val unchanged = InteractiveTilesLogic.tapTile(s4, 2, 1, selectOnly = true)
        assertEquals(s4, unchanged)
    }

    @Test
    fun recentColorsDeduplicatesAndCapsAtEight() {
        var recent = emptyList<Long>()
        for (i in 1..10) {
            recent = InteractiveTilesLogic.pushRecentColor(recent, 0xFF000000L + i)
        }
        assertEquals(InteractiveTilesLogic.MAX_RECENT_COLORS, recent.size)
        assertEquals(0xFF00000AL, recent.first())

        // Re-selecting an existing color moves it to front without duplicates
        recent = InteractiveTilesLogic.pushRecentColor(recent, 0xFF000005L)
        assertEquals(InteractiveTilesLogic.MAX_RECENT_COLORS, recent.size)
        assertEquals(0xFF000005L, recent.first())
        assertEquals(1, recent.count { it == 0xFF000005L })
    }

    @Test
    fun resetTileResetAllAndFillUneditedWorkCorrectly() {
        val k0 = InteractiveTilesLogic.tileKey(0, 0)
        val k1 = InteractiveTilesLogic.tileKey(1, 0)
        val cfg = InteractiveTilesConfig(
            columns = 2,
            rows = 2,
            tiles = mapOf(
                k0 to TileCellState(treatment = TileTreatment.FLAT_COLOR, flatColorArgb = 0xFFD91E2AL),
                k1 to TileCellState(treatment = TileTreatment.FILTER, filterKind = TileFilterKind.LAVENDER_TINT),
            ),
        )

        val filled = InteractiveTilesLogic.fillUneditedTiles(
            config = cfg,
            cols = 2,
            rows = 2,
            template = TileCellState(treatment = TileTreatment.FLAT_COLOR, flatColorArgb = 0xFFFFFFFFL),
        )
        assertEquals(4, filled.tiles.size)
        // Existing non-original tiles preserved
        assertEquals(0xFFD91E2AL, filled.tiles[k0]?.flatColorArgb)
        assertEquals(TileTreatment.FILTER, filled.tiles[k1]?.treatment)
        // Previously unedited tiles filled
        assertEquals(0xFFFFFFFFL, filled.tiles[InteractiveTilesLogic.tileKey(0, 1)]?.flatColorArgb)
        assertEquals(0xFFFFFFFFL, filled.tiles[InteractiveTilesLogic.tileKey(1, 1)]?.flatColorArgb)

        val resetOne = InteractiveTilesLogic.resetTile(filled, k0)
        assertFalse(k0 in resetOne.tiles)
        assertEquals(3, resetOne.tiles.size)

        val resetAll = InteractiveTilesLogic.resetAllTiles(resetOne)
        assertTrue(resetAll.tiles.isEmpty())
    }

    @Test
    fun tier2ExternalSlotsEnforceMaxThreeActivePresets() {
        val cfg = InteractiveTilesConfig(
            tiles = mapOf(
                "0,0" to TileCellState(treatment = TileTreatment.FILTER, filterKind = TileFilterKind.MANGA_PRESET),
                "1,0" to TileCellState(treatment = TileTreatment.FILTER, filterKind = TileFilterKind.PS1_PRESET),
                "2,0" to TileCellState(treatment = TileTreatment.FILTER, filterKind = TileFilterKind.CEL_ANIME_PRESET),
                "3,0" to TileCellState(treatment = TileTreatment.FILTER, filterKind = TileFilterKind.COOL_MINT),
            ),
        )
        val slots = InteractiveTilesLogic.activeExternalFilterSlots(cfg)
        assertEquals(3, slots.size)

        // Assigning an already-active Tier-2 preset to a new tile is allowed
        assertTrue(InteractiveTilesLogic.canAssignFilterKind(cfg, "3,0", TileFilterKind.MANGA_PRESET))
        // Assigning a Tier-1 inline filter is always allowed
        assertTrue(InteractiveTilesLogic.canAssignFilterKind(cfg, "3,0", TileFilterKind.HALFTONE))
        // Assigning a 4th distinct Tier-2 preset to a different tile is blocked
        assertFalse(InteractiveTilesLogic.canAssignFilterKind(cfg, "3,0", TileFilterKind.STAINED_GLASS_PRESET))
        // Replacing the sole tile holding MANGA_PRESET with a different Tier-2 preset is allowed (still 3 slots)
        assertTrue(InteractiveTilesLogic.canAssignFilterKind(cfg, "0,0", TileFilterKind.STAINED_GLASS_PRESET))
    }

    @Test
    fun tileHistoryStackEnforcesDepth30AndClearsRedoOnNewEdit() {
        val stack = TileHistoryStack(maxDepth = 30)
        var current = InteractiveTilesConfig(columns = 4)

        for (step in 1..35) {
            stack.pushSnapshot(current)
            current = current.copy(columns = (step % 14) + 2, gutterWidth = step * 0.001f)
        }
        assertTrue(stack.canUndo)
        assertFalse(stack.canRedo)
        assertEquals(30, stack.undoSize)

        val undone = stack.undo(current)!!
        assertTrue(stack.canRedo)
        assertEquals(29, stack.undoSize)

        val redone = stack.redo(undone)!!
        assertEquals(current, redone)
        assertFalse(stack.canRedo)

        val undoneAgain = stack.undo(redone)!!
        assertTrue(stack.canRedo)
        stack.pushSnapshot(undoneAgain)
        assertFalse(stack.canRedo) // New edit clears redo stack

        stack.clear()
        assertFalse(stack.canUndo)
        assertFalse(stack.canRedo)
        assertNull(stack.undo(undoneAgain))
    }
}
