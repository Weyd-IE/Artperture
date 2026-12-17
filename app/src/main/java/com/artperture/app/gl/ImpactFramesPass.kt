package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.ImpactFrameStyle
import com.artperture.app.model.ImpactFramesConfig

class ImpactFramesPass(context: Context) : RenderPass<ImpactFramesConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.impact_frames_frag),
    )

    override fun requiredHaloPx(
        config: ImpactFramesConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int = if (isFirstPass || !config.enabled || config.opacity <= 0.001f) 0 else 12

    override fun render(context: PassContext, config: ImpactFramesConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        val styleIdx = when (config.style) {
            ImpactFrameStyle.VERTICAL_SLASH -> 0
            ImpactFrameStyle.CROSS_BURST -> 1
        }
        program.setInt("uStyle", styleIdx)
        program.setFloat("uThreshold", config.threshold)
        program.setFloat("uInvertHighlights", config.invertHighlights)
        program.setFloat("uSpeedLines", config.speedLines)
        program.setFloat("uLineDensity", config.lineDensity)
        program.setVec2("uFocusPoint", config.focusX, config.focusY)
        setArgb("uInkColor", config.inkColorArgb)
        setArgb("uPaperColor", config.paperColorArgb)
        setArgb("uAccentColor", config.accentColorArgb)
        context.bindTargetAndDraw()
    }

    private fun setArgb(name: String, argb: Long) {
        program.setVec3(
            name,
            ((argb ushr 16) and 0xFFL).toFloat() / 255f,
            ((argb ushr 8) and 0xFFL).toFloat() / 255f,
            (argb and 0xFFL).toFloat() / 255f,
        )
    }

    override fun release() {
        program.release()
    }
}
