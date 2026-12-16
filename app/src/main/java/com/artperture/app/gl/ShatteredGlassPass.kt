package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.ShatteredGlassConfig
import com.artperture.app.model.ShatteredGlassMode
import kotlin.math.ceil

class ShatteredGlassPass(context: Context) : RenderPass<ShatteredGlassConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.shattered_glass_frag),
    )

    override fun requiredHaloPx(
        config: ShatteredGlassConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (isFirstPass || !config.enabled || config.opacity <= 0.001f) return 0
        val maxDim = maxOf(fullWidth, fullHeight).toFloat()
        return ceil(0.025f * config.shiftStrength * maxDim).toInt().coerceIn(0, 40)
    }

    override fun render(context: PassContext, config: ShatteredGlassConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        val modeIdx = when (config.mode) {
            ShatteredGlassMode.RADIAL -> 0
            ShatteredGlassMode.FLAT -> 1
        }
        program.setInt("uMode", modeIdx)
        program.setFloat("uShardDensity", config.shardDensity)
        program.setFloat("uShiftStrength", config.shiftStrength)
        program.setFloat("uCrackHighlight", config.crackHighlight)
        program.setFloat("uFragmentVariation", config.fragmentVariation)
        program.setFloat("uDepthRefraction", config.depthRefraction)
        program.setFloat("uSeed", config.seed.toFloat())
        program.setVec2("uImpactPoint", config.impactX, config.impactY)
        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}
