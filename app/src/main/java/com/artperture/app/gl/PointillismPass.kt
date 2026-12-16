package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.PointillismConfig
import kotlin.math.ceil

class PointillismPass(context: Context) : RenderPass<PointillismConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.pointillism_frag),
    )

    override fun requiredHaloPx(
        config: PointillismConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (isFirstPass || !config.enabled || config.opacity <= 0.001f) return 0
        val minDim = minOf(fullWidth, fullHeight).toFloat()
        return ceil(config.dotSize * minDim).toInt().coerceIn(0, 24)
    }

    override fun render(context: PassContext, config: PointillismConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        program.setFloat("uDotSize", config.dotSize)
        program.setFloat("uDensity", config.density)
        program.setFloat("uColorSeparation", config.colorSeparation)
        program.setFloat("uCanvasTooth", config.canvasTooth)
        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}
