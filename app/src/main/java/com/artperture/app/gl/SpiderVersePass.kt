package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.SpiderVerseConfig
import kotlin.math.ceil

class SpiderVersePass(context: Context) : RenderPass<SpiderVerseConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.spiderverse_frag),
    )

    override fun requiredHaloPx(
        config: SpiderVerseConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (isFirstPass || !config.enabled || config.opacity <= 0.001f) return 0
        val maxDim = maxOf(fullWidth, fullHeight).toFloat()
        return ceil(config.cmykOffset * maxDim * 0.012f).toInt().coerceIn(8, 32)
    }

    override fun render(context: PassContext, config: SpiderVerseConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        program.setFloat("uCmykOffset", config.cmykOffset)
        program.setFloat("uBenDayScale", config.benDayScale)
        program.setFloat("uShadowHatch", config.shadowHatch)
        program.setFloat("uInkOutline", config.inkOutline)
        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}
