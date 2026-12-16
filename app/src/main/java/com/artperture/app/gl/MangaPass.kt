package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.MangaColorMode
import com.artperture.app.model.MangaConfig

class MangaPass(context: Context) : RenderPass<MangaConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.manga_frag),
    )

    override fun requiredHaloPx(
        config: MangaConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int = if (!config.enabled || config.opacity <= 0.001f) 0 else 12

    override fun render(context: PassContext, config: MangaConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        val colorModeIdx = when (config.colorMode) {
            MangaColorMode.CLASSIC_BW -> 0
            MangaColorMode.COLOR_MANGA -> 1
            MangaColorMode.WARM_PRINT -> 2
        }
        program.setInt("uColorMode", colorModeIdx)
        program.setFloat("uInkWeight", config.inkWeight)
        program.setFloat("uScreentoneDensity", config.screentoneDensity)
        program.setFloat("uShadowDepth", config.shadowDepth)
        program.setFloat("uSpeedLines", config.speedLines)
        program.setVec2("uFocusPoint", config.focusX, config.focusY)
        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}
