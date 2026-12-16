package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.CubismConfig
import com.artperture.app.model.CubismMode
import com.artperture.app.model.CubismPalette
import kotlin.math.ceil

class CubismPass(context: Context) : RenderPass<CubismConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.cubism_frag),
    )

    override fun requiredHaloPx(
        config: CubismConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (isFirstPass || !config.enabled || config.opacity <= 0.001f) return 0
        val minDim = minOf(fullWidth, fullHeight).toFloat()
        return ceil(config.facetSize * config.fractureShift * minDim * 0.7f).toInt().coerceIn(0, 48)
    }

    override fun render(context: PassContext, config: CubismConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        val modeIdx = when (config.mode) {
            CubismMode.HARD_EDGE -> 0
            CubismMode.FACETED -> 1
        }
        val paletteIdx = when (config.palette) {
            CubismPalette.PHOTO_SYNTHETIC -> 0
            CubismPalette.ANALYTICAL_OCHRE -> 1
        }
        program.setInt("uMode", modeIdx)
        program.setInt("uPalette", paletteIdx)
        program.setFloat("uFacetSize", config.facetSize)
        program.setFloat("uFractureShift", config.fractureShift)
        program.setFloat("uAngleJitter", config.angleJitter)
        program.setFloat("uEdgeInk", config.edgeInk)
        program.setFloat("uPlaneShading", config.planeShading)
        program.setFloat("uBrushTexture", config.brushTexture)
        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}
