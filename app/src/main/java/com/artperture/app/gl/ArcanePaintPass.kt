package com.artperture.app.gl

import android.content.Context
import android.opengl.GLES30
import com.artperture.app.R
import com.artperture.app.model.ArcanePaintConfig
import kotlin.math.ceil

class ArcanePaintPass(context: Context) : RenderPass<ArcanePaintConfig> {
    private val vert = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert)
    private val tensorProgram = ShaderProgram(vert, GlTextureUtils.readRawShader(context, R.raw.kuwahara_tensor_frag))
    private val blurProgram = ShaderProgram(vert, GlTextureUtils.readRawShader(context, R.raw.kuwahara_blur_frag))
    private val filterProgram = ShaderProgram(vert, GlTextureUtils.readRawShader(context, R.raw.arcane_paint_frag))

    override fun requiredHaloPx(
        config: ArcanePaintConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (!config.enabled || config.opacity <= 0.001f) return 0
        val resScale = maxOf(minOf(fullWidth, fullHeight) / 900f, 0.65f)
        return ceil(config.brushRadius * resScale * 2.2f + 12f).toInt().coerceIn(14, 128)
    }

    override fun render(context: PassContext, config: ArcanePaintConfig) {
        val w = context.viewportWidth.coerceAtLeast(1)
        val h = context.viewportHeight.coerceAtLeast(1)
        val tw = (w / 2).coerceAtLeast(1)
        val th = (h / 2).coerceAtLeast(1)

        val tensorA = context.scratchPool.acquire(SLOT_TENSOR_RAW, tw, th, GLES30.GL_RGBA16F)
        val tensorB = context.scratchPool.acquire(SLOT_TENSOR_BLUR, tw, th, GLES30.GL_RGBA16F)

        val p1 = context.copy(
            targetFboId = tensorA.fboId,
            viewportX = 0,
            viewportY = 0,
            viewportWidth = tw,
            viewportHeight = th,
            flipY = -1f,
        )
        p1.bindCommonUniforms(tensorProgram, 1f)
        p1.bindTargetAndDraw()

        val resScale = maxOf(minOf(context.fullWidth, context.fullHeight) / 900f, 0.65f)
        val blurStride = 1.25f * resScale

        val p2h = context.copy(
            sourceTexId = tensorA.textureId,
            targetFboId = tensorB.fboId,
            viewportX = 0,
            viewportY = 0,
            viewportWidth = tw,
            viewportHeight = th,
            isFirstPass = false,
            flipY = -1f,
        )
        p2h.bindCommonUniforms(blurProgram, 1f)
        blurProgram.setVec2("uLocalTexelSize", blurStride / tw.toFloat(), 0f)
        p2h.bindTargetAndDraw()

        val p2v = p2h.copy(
            sourceTexId = tensorB.textureId,
            targetFboId = tensorA.fboId,
        )
        p2v.bindCommonUniforms(blurProgram, 1f)
        blurProgram.setVec2("uLocalTexelSize", 0f, blurStride / th.toFloat())
        p2v.bindTargetAndDraw()

        context.bindCommonUniforms(filterProgram, if (config.enabled) config.opacity else 0f)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tensorA.textureId)
        filterProgram.setInt("uTensorTex", 2)
        filterProgram.setFloat("uBrushRadius", config.brushRadius)
        filterProgram.setFloat("uEdgeCrispness", config.edgeCrispness)
        filterProgram.setFloat("uCanvasGrain", config.canvasGrain)
        filterProgram.setFloat("uRimLight", config.rimLight)
        filterProgram.setFloat("uTealOrangeGrade", config.tealOrangeGrade)
        context.bindTargetAndDraw()
    }

    override fun release() {
        tensorProgram.release()
        blurProgram.release()
        filterProgram.release()
    }

    companion object {
        private const val SLOT_TENSOR_RAW = 2
        private const val SLOT_TENSOR_BLUR = 3
    }
}
