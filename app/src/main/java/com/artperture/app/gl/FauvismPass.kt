package com.artperture.app.gl

import android.content.Context
import android.opengl.GLES30
import com.artperture.app.R
import com.artperture.app.model.FauvismConfig

class FauvismPass(context: Context) : RenderPass<FauvismConfig> {
    private val vert = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert)
    private val planesProgram = ShaderProgram(vert, GlTextureUtils.readRawShader(context, R.raw.fauvism_planes_frag))
    private val filterProgram = ShaderProgram(vert, GlTextureUtils.readRawShader(context, R.raw.fauvism_frag))

    override fun requiredHaloPx(
        config: FauvismConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (!config.enabled || config.opacity <= 0.001f) return 0
        val resScale = maxOf(minOf(fullWidth, fullHeight) / 900f, 0.65f)
        return (24f * resScale).toInt().coerceIn(24, 128)
    }

    override fun render(context: PassContext, config: FauvismConfig) {
        val w = context.viewportWidth.coerceAtLeast(1)
        val h = context.viewportHeight.coerceAtLeast(1)
        val planesTarget = context.scratchPool.acquire(SLOT_PLANES, w, h, GLES30.GL_RGBA8)

        // Pass 1: Broad edge-preserving form simplification
        val p1 = context.copy(
            targetFboId = planesTarget.fboId,
            viewportX = 0,
            viewportY = 0,
            viewportWidth = w,
            viewportHeight = h,
            flipY = -1f,
        )
        p1.bindCommonUniforms(planesProgram, 1f)
        planesProgram.setFloat("uSimplification", config.simplification)
        planesProgram.setFloat("uBrushScale", config.brushScale)
        p1.bindTargetAndDraw()

        // Pass 2: Chunky flat-bristle paint strokes + contours + optional color remap
        context.bindCommonUniforms(filterProgram, if (config.enabled) config.opacity else 0f)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, planesTarget.textureId)
        filterProgram.setInt("uPlanesTex", 2)
        filterProgram.setFloat("uBrushScale", config.brushScale)
        filterProgram.setFloat("uContourStrength", config.contourStrength)
        filterProgram.setFloat("uCanvasTexture", config.canvasTexture)
        filterProgram.setFloat("uColorWildness", config.colorWildness)
        filterProgram.setFloat("uHueShiftRad", Math.toRadians(config.hueShiftDeg.toDouble()).toFloat())
        context.bindTargetAndDraw()
    }

    override fun release() {
        planesProgram.release()
        filterProgram.release()
    }

    companion object {
        private const val SLOT_PLANES = 2
    }
}
