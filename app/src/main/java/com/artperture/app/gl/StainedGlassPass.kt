package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.StainedGlassConfig
import kotlin.math.ceil

class StainedGlassPass(context: Context) : RenderPass<StainedGlassConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.stained_glass_frag),
    )

    override fun requiredHaloPx(
        config: StainedGlassConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (isFirstPass || !config.enabled || config.opacity <= 0.001f) return 0
        val minDim = minOf(fullWidth, fullHeight).toFloat()
        return ceil(config.cellSize * minDim * 0.6f).toInt().coerceIn(0, 32)
    }

    override fun render(context: PassContext, config: StainedGlassConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        program.setFloat("uCellSize", config.cellSize)
        program.setFloat("uGroutWidth", config.groutWidth)
        program.setFloat("uGlassLuminance", config.glassLuminance)
        program.setFloat("uJitter", config.jitter)
        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}
