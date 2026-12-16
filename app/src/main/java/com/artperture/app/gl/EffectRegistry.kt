package com.artperture.app.gl

import android.content.Context
import com.artperture.app.model.BlockyReliefConfig
import com.artperture.app.model.ClothWarpConfig
import com.artperture.app.model.ConstructivismConfig
import com.artperture.app.model.CubismConfig
import com.artperture.app.model.EffectConfig
import com.artperture.app.model.FauvismConfig
import com.artperture.app.model.KuwaharaConfig
import com.artperture.app.model.LutGradeConfig
import com.artperture.app.model.MangaConfig
import com.artperture.app.model.PaperCut3DConfig
import com.artperture.app.model.PointillismConfig
import com.artperture.app.model.ShatteredGlassConfig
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
                is PaperCut3DConfig -> PaperCut3DPass(context)
                is CubismConfig -> CubismPass(context)
                is MangaConfig -> MangaPass(context)
                is FauvismConfig -> FauvismPass(context)
                is PointillismConfig -> PointillismPass(context)
                is ShatteredGlassConfig -> ShatteredGlassPass(context)
                is StainedGlassConfig -> StainedGlassPass(context)
                is LutGradeConfig -> LutGradePass(context)
            }
        }
        return pass as RenderPass<T>
    }

    fun release() {
        passes.values.forEach { it.release() }
        passes.clear()
    }
}
