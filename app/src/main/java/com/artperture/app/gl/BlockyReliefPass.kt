package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.BlockHeightMode
import com.artperture.app.model.BlockyReliefConfig
import kotlin.math.ceil

class BlockyReliefPass(context: Context) : RenderPass<BlockyReliefConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.blocky_relief_frag),
    )

    override fun requiredHaloPx(
        config: BlockyReliefConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (isFirstPass || !config.enabled || config.opacity <= 0.001f) return 0
        val minDim = minOf(fullWidth, fullHeight).toFloat()
        return ceil(minDim / config.gridDensity.coerceAtLeast(6f) * 1.2f).toInt().coerceIn(12, 64)
    }

    override fun render(context: PassContext, config: BlockyReliefConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        val heightModeIdx = when (config.heightMode) {
            BlockHeightMode.LUMINANCE_RELIEF -> 0
            BlockHeightMode.RANDOM_TILES -> 1
        }
        program.setInt("uHeightMode", heightModeIdx)
        program.setInt("uLegoStuds", if (config.legoStuds) 1 else 0)
        program.setFloat("uGridDensity", config.gridDensity)
        program.setFloat("uElevation", config.elevation)
        program.setFloat("uShadowDepth", config.shadowDepth)
        program.setFloat("uBevelStrength", config.bevelStrength)
        program.setFloat("uHeightJitter", config.heightJitter)
        program.setFloat("uLightAngleRad", Math.toRadians(config.lightAngleDeg.toDouble()).toFloat())
        program.setFloat("uSeed", config.seed.toFloat())
        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}
