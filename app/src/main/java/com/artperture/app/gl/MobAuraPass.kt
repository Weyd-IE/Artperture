package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.MobAuraConfig

class MobAuraPass(context: Context) : RenderPass<MobAuraConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.mob_aura_frag),
    )

    override fun requiredHaloPx(
        config: MobAuraConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (isFirstPass || !config.enabled || config.opacity <= 0.001f) return 0
        val maxDim = maxOf(fullWidth, fullHeight).toFloat()
        return kotlin.math.ceil(0.03f * maxDim).toInt().coerceIn(16, 48)
    }

    override fun render(context: PassContext, config: MobAuraConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        program.setFloat("uAuraThickness", config.auraThickness)
        program.setFloat("uAuraJitter", config.auraJitter)
        program.setInt("uPrismaticAura", if (config.prismaticAura) 1 else 0)
        program.setFloat("uSketchDarkness", config.sketchDarkness)
        program.setFloat("uContourThreshold", config.contourThreshold)
        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}
