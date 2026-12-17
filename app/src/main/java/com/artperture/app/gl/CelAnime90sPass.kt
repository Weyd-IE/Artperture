package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.CelAnime90sConfig

class CelAnime90sPass(context: Context) : RenderPass<CelAnime90sConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.cel_anime_90s_frag),
    )

    override fun requiredHaloPx(
        config: CelAnime90sConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int = if (isFirstPass || !config.enabled || config.opacity <= 0.001f) 0 else 12

    override fun render(context: PassContext, config: CelAnime90sConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        program.setFloat("uCelBands", config.celBands)
        program.setFloat("uInkSoftness", config.inkSoftness)
        program.setFloat("uHalationGlow", config.halationGlow)
        program.setFloat("uFilmGrain", config.filmGrain)
        program.setFloat("uChromaFringe", config.chromaFringe)
        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}
