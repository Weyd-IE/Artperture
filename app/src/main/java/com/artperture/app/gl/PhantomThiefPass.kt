package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.PhantomThiefConfig

class PhantomThiefPass(context: Context) : RenderPass<PhantomThiefConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.phantom_thief_frag),
    )

    override fun requiredHaloPx(
        config: PhantomThiefConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int = if (isFirstPass || !config.enabled || config.opacity <= 0.001f) 0 else 6

    override fun render(context: PassContext, config: PhantomThiefConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        val argb = config.accentColorArgb
        program.setFloat("uShadowCut", config.shadowCut)
        program.setFloat("uHighlightCut", config.highlightCut)
        program.setFloat("uHalftoneScale", config.halftoneScale)
        program.setVec3(
            "uAccentColor",
            ((argb ushr 16) and 0xFFL).toFloat() / 255f,
            ((argb ushr 8) and 0xFFL).toFloat() / 255f,
            (argb and 0xFFL).toFloat() / 255f,
        )
        program.setFloat("uInkEdge", config.inkEdge)
        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}
