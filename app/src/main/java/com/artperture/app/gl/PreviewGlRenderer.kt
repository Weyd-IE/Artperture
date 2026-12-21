package com.artperture.app.gl

import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import com.artperture.app.R
import com.artperture.app.model.AppliedFilterStage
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

    private data class StageGlTextures(
        val maskData: MaskData?,
        val maskTexId: Int,
        val layerMapData: MaskData?,
        val layerMapTexId: Int,
    )

    private var pipeline: ArtPipelineRenderer? = null
    private var maskOverlayProgram: ShaderProgram? = null
    private var overlayQuad: GlTextureUtils.FullscreenQuad? = null
    private val stageTexCache = LinkedHashMap<String, StageGlTextures>()
    private var sourceTexId: Int = 0
    private var secondaryTexId: Int = 0
    private var maskTexId: Int = 0
    private var overlayMaskTexId: Int = 0
    private var layerMapTexId: Int = 0
    private var imageWidth: Int = 0
    private var imageHeight: Int = 0
    private var surfaceWidth: Int = 1
    private var surfaceHeight: Int = 1

    private val stateLock = Any()
    private var currentBitmap: Bitmap? = null
    private var pendingBitmapUpdate: Boolean = false

    private var currentSecondaryBitmap: Bitmap? = null
    private var pendingSecondaryBitmapUpdate: Boolean = false

    private var pendingMaskUpdate: Boolean = false
    private var pendingMask: MaskData? = null

    private var pendingOverlayMaskUpdate: Boolean = false
    private var pendingOverlayMask: MaskData? = null

    private var pendingLayerMapUpdate: Boolean = false
    private var pendingLayerMap: MaskData? = null

    @Volatile
    private var appliedStages: List<AppliedFilterStage> = emptyList()

    @Volatile
    private var effects: List<EffectConfig> = emptyList()

    @Volatile
    private var bypassEffects: Boolean = false

    @Volatile
    private var overlayVisible: Boolean = false

    @Volatile
    private var overlayColorR: Float = 0.90f

    @Volatile
    private var overlayColorG: Float = 0.22f

    @Volatile
    private var overlayColorB: Float = 0.21f

    @Volatile
    private var overlayAlpha: Float = 0.45f

    @Volatile
    private var zoomScale: Float = 1f

    @Volatile
    private var panNormX: Float = 0f

    @Volatile
    private var panNormY: Float = 0f

    @Volatile
    private var animTimeSec: Float = 0f

    fun setAnimTimeSec(seconds: Float) {
        animTimeSec = seconds
    }

    fun setZoomPan(scale: Float, panX: Float, panY: Float) {
        zoomScale = scale.coerceIn(1f, 5f)
        panNormX = panX
        panNormY = panY
    }

    fun setBitmap(bitmap: Bitmap?) {
        synchronized(stateLock) {
            currentBitmap = bitmap
            pendingBitmapUpdate = true
        }
    }

    fun setSecondaryBitmap(bitmap: Bitmap?) {
        synchronized(stateLock) {
            currentSecondaryBitmap = bitmap
            pendingSecondaryBitmapUpdate = true
        }
    }

    fun setMask(mask: MaskData?) {
        synchronized(stateLock) {
            pendingMask = mask
            pendingMaskUpdate = true
        }
    }

    fun setLayerMap(layerMap: MaskData?) {
        synchronized(stateLock) {
            pendingLayerMap = layerMap
            pendingLayerMapUpdate = true
        }
    }

    fun setOverlayState(
        visible: Boolean,
        colorRgb: FloatArray,
        alpha: Float,
        customOverlayMask: MaskData?,
    ) {
        overlayVisible = visible
        if (colorRgb.size >= 3) {
            overlayColorR = colorRgb[0]
            overlayColorG = colorRgb[1]
            overlayColorB = colorRgb[2]
        }
        overlayAlpha = alpha.coerceIn(0f, 0.85f)
        synchronized(stateLock) {
            if (customOverlayMask !== pendingOverlayMask) {
                pendingOverlayMask = customOverlayMask
                pendingOverlayMaskUpdate = true
            }
        }
    }

    fun updateState(
        appliedStages: List<AppliedFilterStage>,
        effects: List<EffectConfig>,
        bypassEffects: Boolean,
    ) {
        this.appliedStages = appliedStages
        this.effects = effects
        this.bypassEffects = bypassEffects
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.055f, 0.055f, 0.063f, 1f) // #0E0E10 OLED dark background
        clearStageTextures()
        pipeline?.release()
        maskOverlayProgram?.release()
        overlayQuad?.release()
        pipeline = ArtPipelineRenderer(context)
        maskOverlayProgram = ShaderProgram(
            vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
            fragmentSource = GlTextureUtils.readRawShader(context, R.raw.mask_overlay_frag),
        )
        overlayQuad = GlTextureUtils.FullscreenQuad()
        sourceTexId = 0
        secondaryTexId = 0
        maskTexId = 0
        overlayMaskTexId = 0
        layerMapTexId = 0
        synchronized(stateLock) {
            // Re-upload retained bitmap & masks after EGL context loss.
            pendingBitmapUpdate = currentBitmap != null
            pendingSecondaryBitmapUpdate = currentSecondaryBitmap != null
            pendingMaskUpdate = true
            pendingOverlayMaskUpdate = true
            pendingLayerMapUpdate = true
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        notifyFittedRect()
    }

    override fun onDrawFrame(gl: GL10?) {
        var uploadBitmap = false
        var nextBitmap: Bitmap? = null
        var uploadSecondary = false
        var nextSecondary: Bitmap? = null
        var uploadMask = false
        var nextMask: MaskData? = null
        var uploadOverlayMask = false
        var nextOverlayMask: MaskData? = null
        var uploadLayerMap = false
        var nextLayerMap: MaskData? = null

        synchronized(stateLock) {
            if (pendingBitmapUpdate) {
                uploadBitmap = true
                nextBitmap = currentBitmap
                pendingBitmapUpdate = false
            }
            if (pendingSecondaryBitmapUpdate) {
                uploadSecondary = true
                nextSecondary = currentSecondaryBitmap
                pendingSecondaryBitmapUpdate = false
            }
            if (pendingMaskUpdate) {
                uploadMask = true
                nextMask = pendingMask
                pendingMaskUpdate = false
            }
            if (pendingOverlayMaskUpdate) {
                uploadOverlayMask = true
                nextOverlayMask = pendingOverlayMask
                pendingOverlayMaskUpdate = false
            }
            if (pendingLayerMapUpdate) {
                uploadLayerMap = true
                nextLayerMap = pendingLayerMap
                pendingLayerMapUpdate = false
            }
        }

        if (uploadBitmap) {
            GlTextureUtils.deleteTexture(sourceTexId)
            val bmp = nextBitmap
            if (bmp != null && !bmp.isRecycled) {
                sourceTexId = GlTextureUtils.uploadBitmapTexture(bmp)
                imageWidth = bmp.width
                imageHeight = bmp.height
                notifyFittedRect()
            } else {
                sourceTexId = 0
                imageWidth = 0
                imageHeight = 0
            }
        }

        if (uploadSecondary) {
            GlTextureUtils.deleteTexture(secondaryTexId)
            val secBmp = nextSecondary
            secondaryTexId = if (secBmp != null && !secBmp.isRecycled) {
                GlTextureUtils.uploadBitmapTexture(secBmp)
            } else {
                0
            }
        }

        if (uploadMask) {
            GlTextureUtils.deleteTexture(maskTexId)
            val mask = nextMask
            maskTexId = if (isValidMask(mask)) GlTextureUtils.uploadMaskR8Texture(mask!!) else 0
        }

        if (uploadOverlayMask) {
            GlTextureUtils.deleteTexture(overlayMaskTexId)
            val ovMask = nextOverlayMask
            overlayMaskTexId = if (isValidMask(ovMask)) GlTextureUtils.uploadMaskR8Texture(ovMask!!) else 0
        }

        if (uploadLayerMap) {
            GlTextureUtils.deleteTexture(layerMapTexId)
            val lMap = nextLayerMap
            layerMapTexId = if (isValidMask(lMap)) GlTextureUtils.uploadMaskR8Texture(lMap!!) else 0
        }

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)

        val currentPipeline = pipeline ?: return
        if (sourceTexId == 0 || imageWidth <= 0 || imageHeight <= 0) return

        val baseFitted = computeFittedRect(imageWidth, imageHeight, surfaceWidth, surfaceHeight)
        val fitted = applyZoomPan(baseFitted, zoomScale, panNormX, panNormY)
        val vpX = (fitted.left * surfaceWidth).toInt()
        val vpW = (fitted.width * surfaceWidth).toInt().coerceAtLeast(1)
        val vpH = (fitted.height * surfaceHeight).toInt().coerceAtLeast(1)
        // OpenGL viewport Y is from bottom; top-fitted offset converts to bottom-up viewport Y.
        val topPx = (fitted.top * surfaceHeight).toInt()
        val vpY = surfaceHeight - topPx - vpH

        val currentStages = appliedStages
        syncStageTextures(currentStages)

        val renderStages = ArrayList<RenderStage>(currentStages.size + 1)
        for (stage in currentStages) {
            if (!stage.visible) continue
            val cachedTex = stageTexCache[stage.id]
            renderStages.add(
                RenderStage(
                    effects = stage.effects,
                    maskTexId = cachedTex?.maskTexId ?: 0,
                    layerMapTexId = cachedTex?.layerMapTexId ?: 0,
                    secondaryTexId = secondaryTexId,
                )
            )
        }
        if (effects.isNotEmpty()) {
            renderStages.add(
                RenderStage(
                    effects = effects,
                    maskTexId = maskTexId,
                    layerMapTexId = layerMapTexId,
                    secondaryTexId = secondaryTexId,
                )
            )
        }

        currentPipeline.renderStages(
            sourceTexId = sourceTexId,
            stages = renderStages,
            fullWidth = imageWidth,
            fullHeight = imageHeight,
            bypassEffects = bypassEffects,
            targetFboId = 0,
            viewportX = vpX,
            viewportY = vpY,
            viewportWidth = vpW,
            viewportHeight = vpH,
            tileUvRect = TileUvRect.FULL,
            fboWidth = vpW.coerceAtMost(surfaceWidth.coerceAtLeast(1)),
            fboHeight = vpH.coerceAtMost(surfaceHeight.coerceAtLeast(1)),
            animTimeSec = animTimeSec,
        )

        // Preview-only translucent mask tint overlay (never invoked by TiledEglExporter)
        val activeOverlayMaskTex = if (overlayMaskTexId != 0) overlayMaskTexId else maskTexId
        val ovProgram = maskOverlayProgram
        val ovQuad = overlayQuad
        if (overlayVisible && !bypassEffects && activeOverlayMaskTex != 0 && ovProgram != null && ovQuad != null) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glViewport(vpX, vpY, vpW, vpH)
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

            ovProgram.use()
            ovProgram.setVec4("uTileUvRect", 0f, 0f, 1f, 1f)
            ovProgram.setFloat("uFlipY", 1f)
            ovProgram.setVec2("uResolution", imageWidth.toFloat(), imageHeight.toFloat())
            ovProgram.setFloat("uOpacity", 1f)
            ovProgram.setInt("uUseLocalSource", 0)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sourceTexId)
            ovProgram.setInt("uSourceTex", 0)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, activeOverlayMaskTex)
            ovProgram.setInt("uMaskTex", 1)
            ovProgram.setVec3("uOverlayColor", overlayColorR, overlayColorG, overlayColorB)
            ovProgram.setFloat("uOverlayAlpha", overlayAlpha)
            ovQuad.draw()

            GLES30.glDisable(GLES30.GL_BLEND)
        }
    }

    fun release() {
        synchronized(stateLock) {
            currentBitmap = null
            pendingBitmapUpdate = false
            currentSecondaryBitmap = null
            pendingSecondaryBitmapUpdate = false
            pendingMask = null
            pendingMaskUpdate = false
            pendingOverlayMask = null
            pendingOverlayMaskUpdate = false
            pendingLayerMap = null
            pendingLayerMapUpdate = false
        }
        clearStageTextures()
        GlTextureUtils.deleteTexture(sourceTexId)
        sourceTexId = 0
        GlTextureUtils.deleteTexture(secondaryTexId)
        secondaryTexId = 0
        GlTextureUtils.deleteTexture(maskTexId)
        maskTexId = 0
        GlTextureUtils.deleteTexture(overlayMaskTexId)
        overlayMaskTexId = 0
        GlTextureUtils.deleteTexture(layerMapTexId)
        layerMapTexId = 0
        maskOverlayProgram?.release()
        maskOverlayProgram = null
        overlayQuad?.release()
        overlayQuad = null
        pipeline?.release()
        pipeline = null
    }

    private fun isValidMask(mask: MaskData?): Boolean =
        mask != null && mask.width > 0 && mask.height > 0 && mask.alpha.size >= mask.width * mask.height

    private fun syncStageTextures(stages: List<AppliedFilterStage>) {
        val activeIds = stages.map { it.id }.toHashSet()
        val iter = stageTexCache.entries.iterator()
        while (iter.hasNext()) {
            val entry = iter.next()
            if (entry.key !in activeIds) {
                GlTextureUtils.deleteTexture(entry.value.maskTexId)
                GlTextureUtils.deleteTexture(entry.value.layerMapTexId)
                iter.remove()
            }
        }
        for (stage in stages) {
            val existing = stageTexCache[stage.id]
            val maskMatch = existing != null && existing.maskData === stage.maskData
            val layerMatch = existing != null && existing.layerMapData === stage.layerMapData
            if (maskMatch && layerMatch) continue

            val nextMaskTex = if (maskMatch) {
                existing!!.maskTexId
            } else {
                existing?.let { GlTextureUtils.deleteTexture(it.maskTexId) }
                val md = stage.maskData
                if (md != null && md.alpha.isNotEmpty()) GlTextureUtils.uploadMaskR8Texture(md) else 0
            }
            val nextLayerTex = if (layerMatch) {
                existing!!.layerMapTexId
            } else {
                existing?.let { GlTextureUtils.deleteTexture(it.layerMapTexId) }
                val ld = stage.layerMapData
                if (ld != null && ld.alpha.isNotEmpty()) GlTextureUtils.uploadMaskR8Texture(ld) else 0
            }
            stageTexCache[stage.id] = StageGlTextures(
                maskData = stage.maskData,
                maskTexId = nextMaskTex,
                layerMapData = stage.layerMapData,
                layerMapTexId = nextLayerTex,
            )
        }
    }

    private fun clearStageTextures() {
        stageTexCache.values.forEach {
            GlTextureUtils.deleteTexture(it.maskTexId)
            GlTextureUtils.deleteTexture(it.layerMapTexId)
        }
        stageTexCache.clear()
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

        fun applyZoomPan(
            base: NormalizedRect,
            zoom: Float,
            panX: Float,
            panY: Float,
        ): NormalizedRect {
            val z = zoom.coerceIn(1f, 5f)
            return NormalizedRect(
                left = 0.5f + (base.left - 0.5f) * z + panX,
                top = 0.5f + (base.top - 0.5f) * z + panY,
                width = base.width * z,
                height = base.height * z,
            )
        }
    }
}
