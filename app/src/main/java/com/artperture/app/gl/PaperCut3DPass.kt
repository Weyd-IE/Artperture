package com.artperture.app.gl

import android.content.Context
import android.opengl.GLES30
import com.artperture.app.R
import com.artperture.app.model.PaperCut3DConfig
import com.artperture.app.model.PaperCutFrame
import com.artperture.app.model.PaperCutPalette
import kotlin.math.ceil

class PaperCut3DPass(context: Context) : RenderPass<PaperCut3DConfig> {
    private val vert = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert)
    private val smoothProgram = ShaderProgram(vert, GlTextureUtils.readRawShader(context, R.raw.papercut_smooth_frag))
    private val shadowboxProgram = ShaderProgram(vert, GlTextureUtils.readRawShader(context, R.raw.papercut_shadowbox_frag))

    override fun requiredHaloPx(
        config: PaperCut3DConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (!config.enabled || config.opacity <= 0.001f) return 0
        val minDim = minOf(fullWidth, fullHeight).toFloat()
        return ceil(minDim * 0.045f + 16f).toInt().coerceIn(16, 160)
    }

    override fun render(context: PassContext, config: PaperCut3DConfig) {
        val w = context.viewportWidth.coerceAtLeast(1)
        val h = context.viewportHeight.coerceAtLeast(1)
        val smoothTarget = context.scratchPool.acquire(SLOT_SMOOTH, w, h, GLES30.GL_RGBA8)

        // Pass 1: Edge-preserving smooth for crisp cardstock silhouettes
        val p1 = context.copy(
            targetFboId = smoothTarget.fboId,
            viewportX = 0,
            viewportY = 0,
            viewportWidth = w,
            viewportHeight = h,
            flipY = -1f,
        )
        p1.bindCommonUniforms(smoothProgram, 1f)
        smoothProgram.setFloat("uSmoothness", config.smoothness)
        p1.bindTargetAndDraw()

        // Pass 2: Quantized layers + cast drop shadows + bevel + optional shadowbox frame
        context.bindCommonUniforms(shadowboxProgram, if (config.enabled) config.opacity else 0f)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, smoothTarget.textureId)
        shadowboxProgram.setInt("uSmoothTex", 2)

        val hasLayerMap = context.depthTexId != 0
        if (hasLayerMap) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE3)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, context.depthTexId)
            shadowboxProgram.setInt("uLayerMapTex", 3)
        }
        shadowboxProgram.setInt("uHasLayerMap", if (hasLayerMap) 1 else 0)

        val paletteIndex = when (config.palette) {
            PaperCutPalette.PHOTO_MATTE -> 0
            PaperCutPalette.MOONLIT_TEAL -> 1
            PaperCutPalette.WARM_TERRACOTTA -> 2
        }
        val frameIndex = when (config.frame) {
            PaperCutFrame.NONE -> 0
            PaperCutFrame.CIRCLE -> 1
            PaperCutFrame.ROUNDED_RECT -> 2
        }
        shadowboxProgram.setInt("uPalette", paletteIndex)
        shadowboxProgram.setInt("uFrameMode", frameIndex)
        shadowboxProgram.setInt("uLayerCount", config.layerCount)
        shadowboxProgram.setFloat("uShadowDepth", config.shadowDepth)
        shadowboxProgram.setFloat("uLayerSpacing", config.layerSpacing)
        shadowboxProgram.setFloat("uLightAngleRad", Math.toRadians(config.lightAngleDeg.toDouble()).toFloat())
        shadowboxProgram.setFloat("uPaperGrain", config.paperGrain)
        context.bindTargetAndDraw()
    }

    override fun release() {
        smoothProgram.release()
        shadowboxProgram.release()
    }

    companion object {
        private const val SLOT_SMOOTH = 2
    }
}
