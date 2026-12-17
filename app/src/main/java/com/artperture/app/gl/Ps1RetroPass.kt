package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.Ps1RetroConfig

class Ps1RetroPass(context: Context) : RenderPass<Ps1RetroConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.ps1_retro_frag),
    )

    override fun requiredHaloPx(
        config: Ps1RetroConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int = 0

    override fun render(context: PassContext, config: Ps1RetroConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        program.setFloat("uPixelResolution", config.pixelResolution)
        program.setFloat("uColorBits", config.colorBits)
        program.setFloat("uDitherStrength", config.ditherStrength)
        program.setFloat("uFogDensity", config.fogDensity)
        program.setFloat("uDesaturation", config.desaturation)
        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}
