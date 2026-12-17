package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.ClothWarpLayerOrder
import com.artperture.app.model.MirrorDimensionConfig
import com.artperture.app.model.MirrorDimensionMode
import kotlin.math.ceil

class MirrorDimensionPass(context: Context) : RenderPass<MirrorDimensionConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.mirror_dimension_frag),
    )

    override fun requiredHaloPx(
        config: MirrorDimensionConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (isFirstPass || !config.enabled || config.opacity <= 0.001f) return 0
        val maxDim = maxOf(fullWidth, fullHeight).toFloat()
        return ceil(config.tiltAmount * maxDim * 0.08f).toInt().coerceIn(12, 96)
    }

    override fun render(context: PassContext, config: MirrorDimensionConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        val modeIdx = when (config.mode) {
            MirrorDimensionMode.SHARD_TESSELLATION -> 0
            MirrorDimensionMode.KALEIDOSCOPE -> 1
        }
        val layerIdx = if (config.layerOrder == ClothWarpLayerOrder.OVER_UNMASKED) 0 else 1
        program.setInt("uMode", modeIdx)
        program.setInt("uLayerOrder", layerIdx)
        program.setVec2("uCenter", config.centerX, config.centerY)
        program.setFloat("uFoldCount", config.foldCount)
        program.setFloat("uCellDensity", config.cellDensity)
        program.setFloat("uTiltAmount", config.tiltAmount)
        program.setFloat("uRefraction", config.refraction)
        program.setFloat("uBevelHighlight", config.bevelHighlight)
        program.setFloat("uSeed", config.seed.toFloat())
        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}
