package com.artperture.app.gl

import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import com.artperture.app.model.EffectConfig
import com.artperture.app.model.MaskData
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

data class NormalizedRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val width: Float = 1f,
    val height: Float = 1f,
)

class PreviewGlRenderer(
    private val context: Context,
    private val onViewportChanged: (NormalizedRect) -> Unit = {},
) : GLSurfaceView.Renderer {

    private var pipeline: ArtPipelineRenderer? = null
    private var sourceTexId: Int = 0
    private var maskTexId: Int = 0
    private var layerMapTexId: Int = 0
    private var imageWidth: Int = 0
    private var imageHeight: Int = 0
    private var surfaceWidth: Int = 1
    private var surfaceHeight: Int = 1

    @Volatile
    private var pendingBitmap: Bitmap? = null

    @Volatile
    private var pendingMaskUpdate: Boolean = false

    @Volatile
    private var pendingMask: MaskData? = null

    @Volatile
    private var pendingLayerMapUpdate: Boolean = false

    @Volatile
    private var pendingLayerMap: MaskData? = null

    @Volatile
    private var effects: List<EffectConfig> = emptyList()

    @Volatile
    private var bypassEffects: Boolean = false

    fun setBitmap(bitmap: Bitmap?) {
        pendingBitmap = bitmap
    }

    fun setMask(mask: MaskData?) {
        pendingMask = mask
        pendingMaskUpdate = true
    }

    fun setLayerMap(layerMap: MaskData?) {
        pendingLayerMap = layerMap
        pendingLayerMapUpdate = true
    }

    fun updateState(effects: List<EffectConfig>, bypassEffects: Boolean) {
        this.effects = effects
        this.bypassEffects = bypassEffects
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.055f, 0.055f, 0.063f, 1f) // #0E0E10 OLED dark background
        pipeline?.release()
        pipeline = ArtPipelineRenderer(context)
        sourceTexId = 0
        maskTexId = 0
        layerMapTexId = 0
        pendingMaskUpdate = true
        pendingLayerMapUpdate = true
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        notifyFittedRect()
    }

    override fun onDrawFrame(gl: GL10?) {
        val nextBitmap = pendingBitmap
        if (nextBitmap != null && !nextBitmap.isRecycled) {
            GlTextureUtils.deleteTexture(sourceTexId)
            sourceTexId = GlTextureUtils.uploadBitmapTexture(nextBitmap)
            imageWidth = nextBitmap.width
            imageHeight = nextBitmap.height
            pendingBitmap = null
            notifyFittedRect()
        }

        if (pendingMaskUpdate) {
            GlTextureUtils.deleteTexture(maskTexId)
            val nextMask = pendingMask
            maskTexId = if (nextMask != null) GlTextureUtils.uploadMaskR8Texture(nextMask) else 0
            pendingMaskUpdate = false
        }

        if (pendingLayerMapUpdate) {
            GlTextureUtils.deleteTexture(layerMapTexId)
            val nextLayerMap = pendingLayerMap
            layerMapTexId = if (nextLayerMap != null && nextLayerMap.alpha.isNotEmpty()) {
                GlTextureUtils.uploadMaskR8Texture(nextLayerMap)
            } else 0
            pendingLayerMapUpdate = false
        }

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)

        val currentPipeline = pipeline ?: return
        if (sourceTexId == 0 || imageWidth <= 0 || imageHeight <= 0) return

        val fitted = computeFittedRect(imageWidth, imageHeight, surfaceWidth, surfaceHeight)
        val vpX = (fitted.left * surfaceWidth).toInt()
        val vpW = (fitted.width * surfaceWidth).toInt().coerceAtLeast(1)
        val vpH = (fitted.height * surfaceHeight).toInt().coerceAtLeast(1)
        // OpenGL viewport Y is from bottom; top-fitted offset converts to bottom-up viewport Y.
        val topPx = (fitted.top * surfaceHeight).toInt()
        val vpY = (surfaceHeight - topPx - vpH).coerceAtLeast(0)

        currentPipeline.render(
            sourceTexId = sourceTexId,
            maskTexId = maskTexId,
            layerMapTexId = layerMapTexId,
            fullWidth = imageWidth,
            fullHeight = imageHeight,
            effects = effects,
            bypassEffects = bypassEffects,
            targetFboId = 0,
            viewportX = vpX,
            viewportY = vpY,
            viewportWidth = vpW,
            viewportHeight = vpH,
            tileUvRect = TileUvRect.FULL,
            fboWidth = vpW,
            fboHeight = vpH,
        )
    }

    fun release() {
        GlTextureUtils.deleteTexture(sourceTexId)
        sourceTexId = 0
        GlTextureUtils.deleteTexture(maskTexId)
        maskTexId = 0
        GlTextureUtils.deleteTexture(layerMapTexId)
        layerMapTexId = 0
        pipeline?.release()
        pipeline = null
    }

    private fun notifyFittedRect() {
        if (imageWidth > 0 && imageHeight > 0 && surfaceWidth > 0 && surfaceHeight > 0) {
            onViewportChanged(computeFittedRect(imageWidth, imageHeight, surfaceWidth, surfaceHeight))
        }
    }

    companion object {
        fun computeFittedRect(
            imageW: Int,
            imageH: Int,
            viewW: Int,
            viewH: Int,
        ): NormalizedRect {
            if (imageW <= 0 || imageH <= 0 || viewW <= 0 || viewH <= 0) return NormalizedRect()
            val imgAspect = imageW.toFloat() / imageH.toFloat()
            val viewAspect = viewW.toFloat() / viewH.toFloat()
            return if (imgAspect > viewAspect) {
                val normH = (viewAspect / imgAspect).coerceIn(0f, 1f)
                NormalizedRect(left = 0f, top = (1f - normH) * 0.5f, width = 1f, height = normH)
            } else {
                val normW = (imgAspect / viewAspect).coerceIn(0f, 1f)
                NormalizedRect(left = (1f - normW) * 0.5f, top = 0f, width = normW, height = 1f)
            }
        }
    }
}
