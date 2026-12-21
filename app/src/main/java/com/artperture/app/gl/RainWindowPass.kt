package com.artperture.app.gl

import android.content.Context
import android.opengl.GLES30
import com.artperture.app.R
import com.artperture.app.model.RainWindowConfig
import kotlin.math.ceil

class RainWindowPass(context: Context) : RenderPass<RainWindowConfig> {
    private val vert = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert)
    private val blurProgram = ShaderProgram(vert, GlTextureUtils.readRawShader(context, R.raw.glass_blur_frag))
    private val mainProgram = ShaderProgram(vert, GlTextureUtils.readRawShader(context, R.raw.rain_window_frag))

    override fun requiredHaloPx(
        config: RainWindowConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (!config.enabled || config.opacity <= 0.001f) return 0
        val resScale = maxOf(minOf(fullWidth, fullHeight) / 900f, 0.65f)
        return ceil(config.glassFog * 48f * resScale + config.refraction * 24f).toInt().coerceIn(12, 96)
    }

    override fun render(context: PassContext, config: RainWindowConfig) {
        val useBlur = config.enabled && config.opacity > 0.001f && config.glassFog > 0.01f
        var blurredTexId = context.sourceTexId

        if (useBlur) {
            val halfW = (context.viewportWidth / 2).coerceAtLeast(1)
            val halfH = (context.viewportHeight / 2).coerceAtLeast(1)
            val slotH = context.scratchPool.acquire(SLOT_BLUR_H, halfW, halfH, GLES30.GL_RGBA8)
            val slotV = context.scratchPool.acquire(SLOT_BLUR_V, halfW, halfH, GLES30.GL_RGBA8)

            val resScale = maxOf(minOf(context.fullWidth, context.fullHeight) / 900f, 0.65f)
            val blurRadius = (2.5f + config.glassFog * 7.5f) * resScale

            // Pass 1a: Horizontal separable Gaussian blur into half-res slot 6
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

            // Pass 1b: Vertical separable Gaussian blur from slot 6 into half-res slot 7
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

        // Pass 2: Rain droplets, gravity wakes, optical refraction & specular glints
        context.bindCommonUniforms(mainProgram, if (config.enabled) config.opacity else 0f)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, blurredTexId)
        mainProgram.setInt("uBlurredTex", 2)
        mainProgram.setInt("uHasBlur", if (useBlur) 1 else 0)
        mainProgram.setFloat("uDensity", config.density.coerceIn(0.15f, 1f))
        mainProgram.setFloat("uDropletSize", config.dropletSize.coerceIn(0.25f, 1f))
        mainProgram.setFloat("uStreakLength", config.streakLength.coerceIn(0f, 1f))
        mainProgram.setFloat("uGlassFog", config.glassFog.coerceIn(0f, 1f))
        mainProgram.setFloat("uRefraction", config.refraction.coerceIn(0f, 1f))
        mainProgram.setFloat("uHighlightIntensity", config.highlightIntensity.coerceIn(0f, 1f))
        mainProgram.setFloat("uVariation", config.variation.coerceIn(0f, 1f))
        val effectivePhase = config.flowPhase + if (config.animatePreview) context.animTimeSec else 0f
        mainProgram.setFloat("uFlowPhase", effectivePhase)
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
