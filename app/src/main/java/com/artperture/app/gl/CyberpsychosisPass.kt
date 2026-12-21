package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.CyberpsychosisConfig
import com.artperture.app.model.CyberpsychosisPalette
import kotlin.math.ceil

class CyberpsychosisPass(context: Context) : RenderPass<CyberpsychosisConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.cyberpsychosis_frag),
    )

    override fun requiredHaloPx(
        config: CyberpsychosisConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (isFirstPass || !config.enabled || config.opacity <= 0.001f) return 0
        val maxDim = maxOf(fullWidth, fullHeight).toFloat()
        return ceil(config.spread * maxDim * 1.4f).toInt().coerceIn(12, 96)
    }

    override fun render(context: PassContext, config: CyberpsychosisConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        val paletteIdx = when (config.palette) {
            CyberpsychosisPalette.LUCY_NEON -> 0
            CyberpsychosisPalette.CHROME_RED -> 1
            CyberpsychosisPalette.ORIGINAL_GHOST -> 2
        }
        program.setInt("uEchoCount", config.echoCount.coerceIn(2, 6))
        program.setFloat("uSpread", config.spread)
        program.setFloat("uWarpAmount", config.warpAmount)
        program.setFloat("uNeonEdgeStrength", config.neonEdgeStrength)
        program.setFloat("uSubjectClarity", config.subjectClarity)
        program.setFloat("uGlitchIntensity", config.glitchIntensity)
        program.setInt("uPalette", paletteIdx)
        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}
