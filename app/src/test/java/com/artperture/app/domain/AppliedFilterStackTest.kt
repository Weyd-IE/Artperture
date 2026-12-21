package com.artperture.app.domain

import com.artperture.app.model.AppliedFilterStage
import com.artperture.app.model.AsciiMatrixConfig
import com.artperture.app.model.BlockyReliefConfig
import com.artperture.app.model.ClothWarpConfig
import com.artperture.app.model.FrozenWindowConfig
import com.artperture.app.model.InteractiveTilesConfig
import com.artperture.app.model.MangaConfig
import com.artperture.app.model.RainWindowConfig
import com.artperture.app.model.SlitScanConfig
import com.artperture.app.model.VortexSwirlConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class AppliedFilterStackTest {

    @Test
    fun buildRenderableStagesFiltersHiddenStagesAndAppendsActiveWorkingEffects() {
        val s1 = AppliedFilterStage(
            id = "s1",
            styleId = PresetCatalog.STYLE_CLOTH_WARP,
            styleName = "Cloth Warp",
            effects = listOf(ClothWarpConfig()),
            visible = true,
        )
        val s2 = AppliedFilterStage(
            id = "s2",
            styleId = PresetCatalog.STYLE_BLOCKY_RELIEF,
            styleName = "Blocky Relief",
            effects = listOf(BlockyReliefConfig()),
            visible = false,
        )

        val renderable = AppliedFilterStackPlanner.buildRenderableStages(
            appliedStages = listOf(s1, s2),
            activeEffects = listOf(MangaConfig()),
            activeMaskData = null,
            activeLayerMapData = null,
        )
        assertEquals(2, renderable.size)
        assertEquals("s1", renderable[0].id)
        assertEquals("__working__", renderable[1].id)
    }

    @Test
    fun splitIntoExportChunksSplitsBeforeTrailingSpatialWarpsForSeamFreeExport() {
        val blocky = AppliedFilterStage("s1", PresetCatalog.STYLE_BLOCKY_RELIEF, "Blocky", listOf(BlockyReliefConfig()))
        val cloth = AppliedFilterStage("s2", PresetCatalog.STYLE_CLOTH_WARP, "Cloth", listOf(ClothWarpConfig()))
        val manga = AppliedFilterStage("s3", PresetCatalog.STYLE_MANGA, "Manga", listOf(MangaConfig()))
        val swirl = AppliedFilterStage("s4", PresetCatalog.STYLE_VORTEX_SWIRL, "Swirl", listOf(VortexSwirlConfig()))
        val trailingBlocky = AppliedFilterStage("s5", PresetCatalog.STYLE_BLOCKY_RELIEF, "Blocky2", listOf(BlockyReliefConfig()))

        // Chunk 1: [blocky], Chunk 2: [cloth, manga], Chunk 3: [swirl], Chunk 4: [trailingBlocky]
        val chunks = AppliedFilterStackPlanner.splitIntoExportChunks(listOf(blocky, cloth, manga, swirl, trailingBlocky))
        assertEquals(4, chunks.size)
        assertEquals(listOf("s1"), chunks[0].map { it.id })
        assertEquals(listOf("s2", "s3"), chunks[1].map { it.id })
        assertEquals(listOf("s4"), chunks[2].map { it.id })
        assertEquals(listOf("s5"), chunks[3].map { it.id })
    }

    @Test
    fun moveStageReordersAndClampsSafely() {
        val stages = listOf(
            AppliedFilterStage("a", "s", "A", listOf(MangaConfig())),
            AppliedFilterStage("b", "s", "B", listOf(BlockyReliefConfig())),
            AppliedFilterStage("c", "s", "C", listOf(ClothWarpConfig())),
        )
        val movedUp = AppliedFilterStackPlanner.moveStage(stages, "c", -1)
        assertEquals(listOf("a", "c", "b"), movedUp.map { it.id })

        val clamped = AppliedFilterStackPlanner.moveStage(movedUp, "a", -5)
        assertEquals(listOf("a", "c", "b"), clamped.map { it.id })
    }

    @Test
    fun splitIntoExportChunksSplitsBeforeNewFullSourceFilters() {
        val base = AppliedFilterStage("m1", PresetCatalog.STYLE_MANGA, "Manga", listOf(MangaConfig()))
        val slit = AppliedFilterStage("slit", PresetCatalog.STYLE_SLIT_SCAN, "Slit", listOf(SlitScanConfig()))
        val rain = AppliedFilterStage("rain", PresetCatalog.STYLE_RAIN_WINDOW, "Rain", listOf(RainWindowConfig()))
        val frozen = AppliedFilterStage("frozen", PresetCatalog.STYLE_FROZEN_WINDOW, "Frozen", listOf(FrozenWindowConfig()))
        val ascii = AppliedFilterStage("ascii", PresetCatalog.STYLE_ASCII_MATRIX, "ASCII", listOf(AsciiMatrixConfig()))
        val tiles = AppliedFilterStage("tiles", PresetCatalog.STYLE_INTERACTIVE_TILES, "Tiles", listOf(InteractiveTilesConfig()))

        val chunks = AppliedFilterStackPlanner.splitIntoExportChunks(listOf(base, slit, rain, frozen, ascii, tiles))
        assertEquals(6, chunks.size)
        assertEquals(listOf("m1"), chunks[0].map { it.id })
        assertEquals(listOf("slit"), chunks[1].map { it.id })
        assertEquals(listOf("rain"), chunks[2].map { it.id })
        assertEquals(listOf("frozen"), chunks[3].map { it.id })
        assertEquals(listOf("ascii"), chunks[4].map { it.id })
        assertEquals(listOf("tiles"), chunks[5].map { it.id })
    }
}
