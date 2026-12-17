package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.JoJoPalette
import com.artperture.app.model.JoJoStyleConfig

class JoJoStylePass(context: Context) : RenderPass<JoJoStyleConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.jojo_style_frag),
    )

    override fun requiredHaloPx(
        config: JoJoStyleConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int = if (isFirstPass || !config.enabled || config.opacity <= 0.001f) 0 else 8

    override fun render(context: PassContext, config: JoJoStyleConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        val paletteIdx = when (config.palette) {
            JoJoPalette.ORIGINAL -> 0
            JoJoPalette.MORIOH_POP -> 1
            JoJoPalette.STARDUST_CRIMSON -> 2
            JoJoPalette.GOLDEN_WIND -> 3
        }
        program.setInt("uPalette", paletteIdx)
        program.setFloat("uInkWeight", config.inkWeight)
        program.setFloat("uHatchDensity", config.hatchDensity)
        program.setFloat("uContrastBoost", config.contrastBoost)
        program.setFloat("uColorBands", config.colorBands)
        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}
