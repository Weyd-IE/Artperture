package com.artperture.app.domain

import com.artperture.app.model.AppliedFilterStage
import com.artperture.app.model.ArcanePaintConfig
import com.artperture.app.model.AsciiMatrixConfig
import com.artperture.app.model.BlockyReliefConfig
import com.artperture.app.model.ClothWarpConfig
import com.artperture.app.model.ConstructivismConfig
import com.artperture.app.model.CubismConfig
import com.artperture.app.model.CyberpsychosisConfig
import com.artperture.app.model.EffectConfig
import com.artperture.app.model.FrozenWindowConfig
import com.artperture.app.model.InteractiveTilesConfig
import com.artperture.app.model.MaskConfig
import com.artperture.app.model.MaskData
import com.artperture.app.model.MirrorDimensionConfig
import com.artperture.app.model.PointillismConfig
import com.artperture.app.model.PortalRippleConfig
import com.artperture.app.model.RainWindowConfig
import com.artperture.app.model.SandevistanConfig
import com.artperture.app.model.ShatteredGlassConfig
import com.artperture.app.model.SingularityConfig
import com.artperture.app.model.SlitScanConfig
import com.artperture.app.model.SpatialSlashConfig
import com.artperture.app.model.SpiderVerseConfig
import com.artperture.app.model.StainedGlassConfig
import com.artperture.app.model.VortexSwirlConfig

/**
 * Pure-Kotlin helper for non-destructive multi-filter stack ordering and seam-safe tiled export chunking.
 */
object AppliedFilterStackPlanner {

    fun buildRenderableStages(
        appliedStages: List<AppliedFilterStage>,
        activeEffects: List<EffectConfig>,
        activeMaskData: MaskData?,
        activeLayerMapData: MaskData?,
    ): List<AppliedFilterStage> {
        val visibleApplied = appliedStages.filter { stage ->
            stage.visible && stage.effects.any { it.enabled && it.opacity > 0.001f }
        }
        val hasActive = activeEffects.any { it.enabled && it.opacity > 0.001f }
        return if (hasActive) {
            visibleApplied + AppliedFilterStage(
                id = "__working__",
                styleId = "working",
                styleName = "Active",
                effects = activeEffects,
                maskConfig = MaskConfig(),
                maskData = activeMaskData,
                layerMapData = activeLayerMapData,
                visible = true,
            )
        } else {
            visibleApplied
        }
    }

    /**
     * Splits stacked stages into export chunks so any large-displacement spatial warp
     * (Cloth Warp / Vortex Swirl) stacked after another filter starts from a full-resolution
     * source texture with zero tile-boundary seams.
     */
    fun splitIntoExportChunks(stages: List<AppliedFilterStage>): List<List<AppliedFilterStage>> {
        if (stages.isEmpty()) return emptyList()
        val chunks = mutableListOf<MutableList<AppliedFilterStage>>()
        var current = mutableListOf<AppliedFilterStage>()

        for (stage in stages) {
            val requiresFullSource = stage.effects.any { eff ->
                eff.enabled && eff.opacity > 0.001f && (
                    eff is VortexSwirlConfig ||
                        eff is ClothWarpConfig ||
                        eff is BlockyReliefConfig ||
                        eff is ConstructivismConfig ||
                        eff is CubismConfig ||
                        eff is ShatteredGlassConfig ||
                        eff is StainedGlassConfig ||
                        eff is PointillismConfig ||
                        eff is SandevistanConfig ||
                        eff is CyberpsychosisConfig ||
                        eff is SpatialSlashConfig ||
                        eff is SingularityConfig ||
                        eff is PortalRippleConfig ||
                        eff is MirrorDimensionConfig ||
                        eff is ArcanePaintConfig ||
                        eff is SpiderVerseConfig ||
                        eff is SlitScanConfig ||
                        eff is RainWindowConfig ||
                        eff is FrozenWindowConfig ||
                        eff is AsciiMatrixConfig ||
                        eff is InteractiveTilesConfig
                    )
            }
            if (current.isNotEmpty() && requiresFullSource) {
                chunks.add(current)
                current = mutableListOf()
            }
            current.add(stage)
        }
        if (current.isNotEmpty()) {
            chunks.add(current)
        }
        return chunks
    }

    fun moveStage(stages: List<AppliedFilterStage>, stageId: String, delta: Int): List<AppliedFilterStage> {
        val idx = stages.indexOfFirst { it.id == stageId }
        if (idx < 0) return stages
        val target = (idx + delta).coerceIn(0, stages.lastIndex)
        if (idx == target) return stages
        val mutable = stages.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(target, item)
        return mutable
    }
}
