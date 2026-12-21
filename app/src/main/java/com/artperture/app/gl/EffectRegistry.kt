package com.artperture.app.gl

import android.content.Context
import com.artperture.app.model.ArcanePaintConfig
import com.artperture.app.model.AsciiMatrixConfig
import com.artperture.app.model.BlockyReliefConfig
import com.artperture.app.model.CelAnime90sConfig
import com.artperture.app.model.CelComicConfig
import com.artperture.app.model.ClothWarpConfig
import com.artperture.app.model.ConstructivismConfig
import com.artperture.app.model.CubismConfig
import com.artperture.app.model.CyberpsychosisConfig
import com.artperture.app.model.EffectConfig
import com.artperture.app.model.FauvismConfig
import com.artperture.app.model.FrozenWindowConfig
import com.artperture.app.model.ImpactFramesConfig
import com.artperture.app.model.InteractiveTilesConfig
import com.artperture.app.model.JoJoStyleConfig
import com.artperture.app.model.KuwaharaConfig
import com.artperture.app.model.LutGradeConfig
import com.artperture.app.model.MangaConfig
import com.artperture.app.model.MirrorDimensionConfig
import com.artperture.app.model.MobAuraConfig
import com.artperture.app.model.PhantomThiefConfig
import com.artperture.app.model.PointillismConfig
import com.artperture.app.model.PortalRippleConfig
import com.artperture.app.model.Ps1RetroConfig
import com.artperture.app.model.RainWindowConfig
import com.artperture.app.model.SandevistanConfig
import com.artperture.app.model.ShatteredGlassConfig
import com.artperture.app.model.SingularityConfig
import com.artperture.app.model.SlitScanConfig
import com.artperture.app.model.SpatialSlashConfig
import com.artperture.app.model.SpiderVerseConfig
import com.artperture.app.model.StainedGlassConfig
import com.artperture.app.model.VortexSwirlConfig
import kotlin.reflect.KClass

/**
 * Single plug-in point mapping [EffectConfig] subtypes to lazily compiled GLSL [RenderPass] instances.
 */
class EffectRegistry(private val context: Context) {
    private val passes = HashMap<KClass<out EffectConfig>, RenderPass<out EffectConfig>>()

    @Suppress("UNCHECKED_CAST")
    fun <T : EffectConfig> passFor(config: T): RenderPass<T> {
        val pass = passes.getOrPut(config::class) {
            when (config) {
                is VortexSwirlConfig -> VortexSwirlPass(context)
                is ClothWarpConfig -> ClothWarpPass(context)
                is BlockyReliefConfig -> BlockyReliefPass(context)
                is ConstructivismConfig -> ConstructivismPass(context)
                is KuwaharaConfig -> AnisotropicKuwaharaPass(context)
                is CubismConfig -> CubismPass(context)
                is MangaConfig -> MangaPass(context)
                is FauvismConfig -> FauvismPass(context)
                is PointillismConfig -> PointillismPass(context)
                is ShatteredGlassConfig -> ShatteredGlassPass(context)
                is StainedGlassConfig -> StainedGlassPass(context)
                is LutGradeConfig -> LutGradePass(context)
                is SandevistanConfig -> SandevistanPass(context)
                is CyberpsychosisConfig -> CyberpsychosisPass(context)
                is SpatialSlashConfig -> SpatialSlashPass(context)
                is SingularityConfig -> SingularityPass(context)
                is PortalRippleConfig -> PortalRipplePass(context)
                is MirrorDimensionConfig -> MirrorDimensionPass(context)
                is ImpactFramesConfig -> ImpactFramesPass(context)
                is JoJoStyleConfig -> JoJoStylePass(context)
                is CelAnime90sConfig -> CelAnime90sPass(context)
                is MobAuraConfig -> MobAuraPass(context)
                is PhantomThiefConfig -> PhantomThiefPass(context)
                is Ps1RetroConfig -> Ps1RetroPass(context)
                is CelComicConfig -> CelComicPass(context)
                is SpiderVerseConfig -> SpiderVersePass(context)
                is ArcanePaintConfig -> ArcanePaintPass(context)
                is SlitScanConfig -> SlitScanPass(context)
                is RainWindowConfig -> RainWindowPass(context)
                is FrozenWindowConfig -> FrozenWindowPass(context)
                is AsciiMatrixConfig -> AsciiMatrixPass(context)
                is InteractiveTilesConfig -> InteractiveTilesPass(context, this)
            }
        }
        return pass as RenderPass<T>
    }

    fun release() {
        passes.values.forEach { it.release() }
        passes.clear()
    }
}
