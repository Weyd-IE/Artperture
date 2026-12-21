package com.artperture.app.gl

import android.content.Context
import android.opengl.GLES30
import com.artperture.app.R
import com.artperture.app.model.FrozenWindowConfig
import kotlin.math.ceil

class FrozenWindowPass(context: Context) : RenderPass<FrozenWindowConfig> {
    private val vert = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert)
    private val blurProgram = ShaderProgram(vert, GlTextureUtils.readRawShader(context, R.raw.glass_blur_frag))
    private val mainProgram = ShaderProgram(vert, GlTextureUtils.readRawShader(context, R.raw.frozen_window_frag))

    override fun requiredHaloPx(
        config: FrozenWindowConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (!config.enabled || config.opacity <= 0.001f) return 0
        val resScale = maxOf(minOf(fullWidth, fullHeight) / 900f, 0.65f)
        return ceil(config.glassBlur * 48f * resScale + config.iceRefraction * 20f).toInt().coerceIn(12, 96)
    }

    override fun render(context: PassContext, config: FrozenWindowConfig) {
        val useBlur = config.enabled && config.opacity > 0.001f && config.glassBlur > 0.01f
        var blurredTexId = context.sourceTexId

        if (useBlur) {
            val halfW = (context.viewportWidth / 2).coerceAtLeast(1)
            val halfH = (context.viewportHeight / 2).coerceAtLeast(1)
            val slotH = context.scratchPool.acquire(SLOT_BLUR_H, halfW, halfH, GLES30.GL_RGBA8)
            val slotV = context.scratchPool.acquire(SLOT_BLUR_V, halfW, halfH, GLES30.GL_RGBA8)

            val resScale = maxOf(minOf(context.fullWidth, context.fullHeight) / 900f, 0.65f)
            val blurRadius = (2.0f + config.glassBlur * 7.0f) * resScale

            val p1a = context.copy(
                targetFboId = slotH.fboId,
                viewportX = 0,
                viewportY = 0,
                viewportWidth = halfW,
                viewportHeight = halfH,
                flipY = -1f,
            )
            p1a.bindCommonUniforms(blurProgram, 1f)
            blurProgram.setVec2("uBlurDir", 1f, 0f)
            blurProgram.setFloat("uBlurRadius", blurRadius)
            p1a.bindTargetAndDraw()

            val p1b = context.copy(
                sourceTexId = slotH.textureId,
                targetFboId = slotV.fboId,
                viewportX = 0,
                viewportY = 0,
                viewportWidth = halfW,
                viewportHeight = halfH,
                isFirstPass = false,
                flipY = -1f,
            )
            p1b.bindCommonUniforms(blurProgram, 1f)
            blurProgram.setVec2("uBlurDir", 0f, 1f)
            blurProgram.setFloat("uBlurRadius", blurRadius)
            p1b.bindTargetAndDraw()

            blurredTexId = slotV.textureId
        }

        context.bindCommonUniforms(mainProgram, if (config.enabled) config.opacity else 0f)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, blurredTexId)
        mainProgram.setInt("uBlurredTex", 2)
        mainProgram.setInt("uHasBlur", if (useBlur) 1 else 0)
        mainProgram.setFloat("uFrostDensity", config.frostDensity.coerceIn(0.15f, 1f))
        mainProgram.setFloat("uCrystalScale", config.crystalScale.coerceIn(0.20f, 1f))
        mainProgram.setFloat("uEdgeCreep", config.edgeCreep.coerceIn(0f, 1f))
        mainProgram.setFloat("uGlassBlur", config.glassBlur.coerceIn(0f, 1f))
        mainProgram.setFloat("uIceRefraction", config.iceRefraction.coerceIn(0f, 1f))
        mainProgram.setFloat("uCrystalSparkle", config.crystalSparkle.coerceIn(0f, 1f))
        mainProgram.setFloat("uIceTint", config.iceTint.coerceIn(0f, 1f))
        mainProgram.setFloat("uSeed", config.seed.toFloat())
        context.bindTargetAndDraw()
    }

    override fun release() {
        blurProgram.release()
        mainProgram.release()
    }

    companion object {
        private const val SLOT_BLUR_H = 6
        private const val SLOT_BLUR_V = 7
    }
}
