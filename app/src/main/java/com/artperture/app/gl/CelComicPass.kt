package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.CelComicConfig

class CelComicPass(context: Context) : RenderPass<CelComicConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.cel_comic_frag),
    )

    override fun requiredHaloPx(
        config: CelComicConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int = if (isFirstPass || !config.enabled || config.opacity <= 0.001f) 0 else 8

    override fun render(context: PassContext, config: CelComicConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        program.setFloat("uInkWeight", config.inkWeight)
        program.setFloat("uColorBands", config.colorBands)
        program.setFloat("uHatchShadows", config.hatchShadows)
        program.setFloat("uSaturationPreserve", config.saturationPreserve)
        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}
