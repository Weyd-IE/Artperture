package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.ConstructivismColorMode
import com.artperture.app.model.ConstructivismConfig
import com.artperture.app.model.ConstructivismMode
import kotlin.math.ceil

class ConstructivismPass(context: Context) : RenderPass<ConstructivismConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.constructivism_frag),
    )

    override fun requiredHaloPx(
        config: ConstructivismConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (isFirstPass || !config.enabled || config.opacity <= 0.001f) {
            return 0
        }
        val minDim = minOf(fullWidth, fullHeight).toFloat()
        return ceil(config.shapeScale * minDim * 0.5f).toInt().coerceIn(0, 64)
    }

    override fun render(context: PassContext, config: ConstructivismConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)

        val modeIndex = when (config.mode) {
            ConstructivismMode.POSTER -> 0
            ConstructivismMode.LOW_POLY -> 1
        }
        val colorModeIndex = when (config.colorMode) {
            ConstructivismColorMode.PHOTO_STRONGEST -> 0
            ConstructivismColorMode.RODCHENKO -> 1
            ConstructivismColorMode.INDUSTRIAL -> 2
        }
        program.setInt("uMode", modeIndex)
        program.setInt("uColorMode", colorModeIndex)
        program.setFloat("uShapeScale", config.shapeScale)
        program.setFloat("uAngleRad", Math.toRadians(config.diagonalAngleDeg.toDouble()).toFloat())
        program.setFloat("uBeamIntensity", config.beamIntensity)
        program.setFloat("uPosterGrain", config.posterGrain)
        program.setVec2("uFocalPoint", config.focalX, config.focalY)

        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}
