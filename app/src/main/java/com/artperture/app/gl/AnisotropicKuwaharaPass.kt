package com.artperture.app.gl

import android.content.Context
import android.opengl.GLES30
import com.artperture.app.R
import com.artperture.app.model.KuwaharaConfig
import kotlin.math.ceil

class AnisotropicKuwaharaPass(context: Context) : RenderPass<KuwaharaConfig> {
    private val vert = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert)
    private val tensorProgram = ShaderProgram(vert, GlTextureUtils.readRawShader(context, R.raw.kuwahara_tensor_frag))
    private val blurProgram = ShaderProgram(vert, GlTextureUtils.readRawShader(context, R.raw.kuwahara_blur_frag))
    private val filterProgram = ShaderProgram(vert, GlTextureUtils.readRawShader(context, R.raw.kuwahara_filter_frag))

    override fun requiredHaloPx(
        config: KuwaharaConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (!config.enabled || config.opacity <= 0.001f) return 0
        val resScale = maxOf(minOf(fullWidth, fullHeight) / 900f, 0.65f)
        return ceil(config.brushRadius * resScale * 2.5f + 16f).toInt().coerceIn(16, 64)
    }

    override fun render(context: PassContext, config: KuwaharaConfig) {
        val w = context.viewportWidth.coerceAtLeast(1)
        val h = context.viewportHeight.coerceAtLeast(1)

        val tensorRaw = context.scratchPool.acquire(SLOT_TENSOR_RAW, w, h, GLES30.GL_RGBA16F)
        val tensorBlur = context.scratchPool.acquire(SLOT_TENSOR_BLUR, w, h, GLES30.GL_RGBA16F)

        // Pass 1: Structure Tensor
        val p1 = context.copy(
            targetFboId = tensorRaw.fboId,
            viewportX = 0,
            viewportY = 0,
            viewportWidth = w,
            viewportHeight = h,
            flipY = -1f,
        )
        p1.bindCommonUniforms(tensorProgram, 1f)
        p1.bindTargetAndDraw()

        // Pass 2: Gaussian blur on structure tensor
        val p2 = context.copy(
            sourceTexId = tensorRaw.textureId,
            targetFboId = tensorBlur.fboId,
            viewportX = 0,
            viewportY = 0,
            viewportWidth = w,
            viewportHeight = h,
            isFirstPass = false,
            flipY = -1f,
        )
        p2.bindCommonUniforms(blurProgram, 1f)
        blurProgram.setVec2("uLocalTexelSize", 1f / w.toFloat(), 1f / h.toFloat())
        p2.bindTargetAndDraw()

        // Pass 3: Eigenvector-aligned Anisotropic Kuwahara filter
        context.bindCommonUniforms(filterProgram, if (config.enabled) config.opacity else 0f)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tensorBlur.textureId)
        filterProgram.setInt("uTensorTex", 2)
        filterProgram.setFloat("uBrushRadius", config.brushRadius)
        filterProgram.setFloat("uEccentricity", config.eccentricity)
        filterProgram.setFloat("uSharpness", config.sharpness)
        filterProgram.setFloat("uFlowSwirl", config.flowSwirl)
        filterProgram.setFloat("uPaintTexture", config.paintTexture)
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
