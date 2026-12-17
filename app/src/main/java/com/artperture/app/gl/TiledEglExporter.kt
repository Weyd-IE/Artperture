package com.artperture.app.gl

import android.content.Context
import android.graphics.Bitmap
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES30
import com.artperture.app.domain.AppliedFilterStackPlanner
import com.artperture.app.model.AppliedFilterStage
import com.artperture.app.model.EffectConfig
import com.artperture.app.model.MaskData
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.ceil

/**
 * Headless EGL14 Pbuffer + tiled offscreen FBO renderer for full-resolution (up to 12 MP) exports.
 * Keeps peak GPU + RAM footprint safely bounded on Adreno 610 / 4 GB RAM devices and splits
 * multi-filter stacks cleanly into seam-free chunks when a spatial warp follows another filter.
 */
class TiledEglExporter(private val context: Context) {

    fun renderFullResolution(
        sourceBitmap: Bitmap,
        effects: List<EffectConfig>,
        maskData: MaskData? = null,
        layerMapData: MaskData? = null,
        secondaryBitmap: Bitmap? = null,
        appliedStages: List<AppliedFilterStage> = emptyList(),
        onTileProgress: (tileIndex: Int, totalTiles: Int) -> Unit,
    ): Bitmap {
        val allStages = AppliedFilterStackPlanner.buildRenderableStages(
            appliedStages = appliedStages,
            activeEffects = effects,
            activeMaskData = maskData,
            activeLayerMapData = layerMapData,
        )
        val chunks = AppliedFilterStackPlanner.splitIntoExportChunks(allStages)
            .ifEmpty { listOf(emptyList()) }

        val fullWidth = sourceBitmap.width
        val fullHeight = sourceBitmap.height
        val cols = ceil(fullWidth.toDouble() / TILE_SIZE).toInt().coerceAtLeast(1)
        val rows = ceil(fullHeight.toDouble() / TILE_SIZE).toInt().coerceAtLeast(1)
        val tilesPerChunk = cols * rows
        val totalTilesAll = tilesPerChunk * chunks.size

        var currentInput = sourceBitmap
        try {
            for (chunkIndex in chunks.indices) {
                val chunk = chunks[chunkIndex]
                val offset = chunkIndex * tilesPerChunk
                currentInput = renderChunkTiled(
                    sourceBitmap = currentInput,
                    secondaryBitmap = secondaryBitmap,
                    chunkStages = chunk,
                ) { localTile ->
                    onTileProgress(offset + localTile, totalTilesAll)
                }
            }
            return currentInput
        } catch (t: Throwable) {
            if (currentInput !== sourceBitmap && !currentInput.isRecycled) {
                currentInput.recycle()
            }
            throw t
        }
    }

    private fun renderChunkTiled(
        sourceBitmap: Bitmap,
        secondaryBitmap: Bitmap?,
        chunkStages: List<AppliedFilterStage>,
        onLocalTileDone: (tileIndex: Int) -> Unit,
    ): Bitmap {
        val fullWidth = sourceBitmap.width
        val fullHeight = sourceBitmap.height

        val eglState = createHeadlessEglContext()
        var sourceTexId = 0
        var secondaryTexId = 0
        val uploadedStageTextures = mutableListOf<Int>()
        var pipeline: ArtPipelineRenderer? = null
        val outputPool = FboScratchPool()

        try {
            val maxTex = GlTextureUtils.queryMaxTextureSize()
            require(fullWidth <= maxTex && fullHeight <= maxTex) {
                "Image ($fullWidth x $fullHeight) exceeds GPU GL_MAX_TEXTURE_SIZE ($maxTex)"
            }

            sourceTexId = GlTextureUtils.uploadBitmapTexture(sourceBitmap)
            secondaryTexId = if (secondaryBitmap != null && !secondaryBitmap.isRecycled) {
                GlTextureUtils.uploadBitmapTexture(secondaryBitmap)
            } else {
                0
            }
            val renderStages = chunkStages.map { st ->
                val mTex = st.maskData?.takeIf { it.alpha.isNotEmpty() }?.let {
                    GlTextureUtils.uploadMaskR8Texture(it).also { id -> uploadedStageTextures.add(id) }
                } ?: 0
                val lTex = st.layerMapData?.takeIf { it.alpha.isNotEmpty() }?.let {
                    GlTextureUtils.uploadMaskR8Texture(it).also { id -> uploadedStageTextures.add(id) }
                } ?: 0
                RenderStage(
                    effects = st.effects,
                    maskTexId = mTex,
                    layerMapTexId = lTex,
                    secondaryTexId = secondaryTexId,
                )
            }

            // Recycle input bitmap right after GL upload so output bitmap never doubles peak heap.
            if (!sourceBitmap.isRecycled) {
                sourceBitmap.recycle()
            }

            pipeline = ArtPipelineRenderer(context)
            val halo = pipeline.requiredHaloPxForStages(renderStages, fullWidth, fullHeight)

            val cols = ceil(fullWidth.toDouble() / TILE_SIZE).toInt().coerceAtLeast(1)
            val rows = ceil(fullHeight.toDouble() / TILE_SIZE).toInt().coerceAtLeast(1)

            val outputBitmap = Bitmap.createBitmap(fullWidth, fullHeight, Bitmap.Config.ARGB_8888)
            try {
                val rgbaBuffer = ByteBuffer
                    .allocateDirect(TILE_SIZE * TILE_SIZE * 4)
                    .order(ByteOrder.nativeOrder())
                val argbPixels = IntArray(TILE_SIZE * TILE_SIZE)

                var tileCounter = 0
                for (ty in 0 until rows) {
                    val tileY = ty * TILE_SIZE
                    val copyH = minOf(TILE_SIZE, fullHeight - tileY)

                    for (tx in 0 until cols) {
                        val tileX = tx * TILE_SIZE
                        val copyW = minOf(TILE_SIZE, fullWidth - tileX)

                        val padLeft = minOf(halo, tileX)
                        val padTop = minOf(halo, tileY)
                        val padRight = minOf(halo, fullWidth - (tileX + copyW))
                        val padBottom = minOf(halo, fullHeight - (tileY + copyH))

                        val fboX = tileX - padLeft
                        val fboY = tileY - padTop
                        val fboW = copyW + padLeft + padRight
                        val fboH = copyH + padTop + padBottom

                        val tileTarget = outputPool.acquire(
                            slotIndex = 0,
                            width = fboW,
                            height = fboH,
                            internalFormat = GLES30.GL_RGBA8,
                        )

                        val tileUvRect = TileUvRect(
                            uOffset = fboX.toFloat() / fullWidth.toFloat(),
                            vOffset = fboY.toFloat() / fullHeight.toFloat(),
                            uScale = fboW.toFloat() / fullWidth.toFloat(),
                            vScale = fboH.toFloat() / fullHeight.toFloat(),
                        )

                        pipeline.renderStages(
                            sourceTexId = sourceTexId,
                            stages = renderStages,
                            fullWidth = fullWidth,
                            fullHeight = fullHeight,
                            bypassEffects = false,
                            targetFboId = tileTarget.fboId,
                            viewportX = 0,
                            viewportY = 0,
                            viewportWidth = fboW,
                            viewportHeight = fboH,
                            tileUvRect = tileUvRect,
                            fboWidth = fboW,
                            fboHeight = fboH,
                        )

                        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, tileTarget.fboId)
                        GLES30.glPixelStorei(GLES30.GL_PACK_ALIGNMENT, 1)
                        rgbaBuffer.clear()
                        GLES30.glReadPixels(
                            padLeft,
                            padTop,
                            copyW,
                            copyH,
                            GLES30.GL_RGBA,
                            GLES30.GL_UNSIGNED_BYTE,
                            rgbaBuffer,
                        )

                        val pixelCount = copyW * copyH
                        rgbaBuffer.rewind()
                        for (i in 0 until pixelCount) {
                            val r = rgbaBuffer.get().toInt() and 0xFF
                            val g = rgbaBuffer.get().toInt() and 0xFF
                            val b = rgbaBuffer.get().toInt() and 0xFF
                            val a = rgbaBuffer.get().toInt() and 0xFF
                            argbPixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
                        }
                        outputBitmap.setPixels(argbPixels, 0, copyW, tileX, tileY, copyW, copyH)

                        tileCounter++
                        onLocalTileDone(tileCounter)
                    }
                }

                return outputBitmap
            } catch (t: Throwable) {
                if (!outputBitmap.isRecycled) outputBitmap.recycle()
                throw t
            }
        } finally {
            outputPool.release()
            pipeline?.release()
            uploadedStageTextures.forEach { GlTextureUtils.deleteTexture(it) }
            GlTextureUtils.deleteTexture(sourceTexId)
            GlTextureUtils.deleteTexture(secondaryTexId)
            destroyHeadlessEglContext(eglState)
        }
    }

    private data class EglState(
        val display: EGLDisplay,
        val context: EGLContext,
        val surface: EGLSurface,
    )

    private fun createHeadlessEglContext(): EglState {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(display != EGL14.EGL_NO_DISPLAY) { "Unable to get EGL14 display" }

        val version = IntArray(2)
        check(EGL14.eglInitialize(display, version, 0, version, 1)) {
            "Unable to initialize EGL14"
        }

        var context: EGLContext = EGL14.EGL_NO_CONTEXT
        var surface: EGLSurface = EGL14.EGL_NO_SURFACE
        try {
            val configAttribs = intArrayOf(
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_NONE,
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            check(EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, numConfigs, 0) && numConfigs[0] > 0) {
                "No matching EGLConfig for offscreen export"
            }
            val eglConfig = configs[0]!!

            val contextAttribs = intArrayOf(
                EGL14.EGL_CONTEXT_CLIENT_VERSION, 3,
                EGL14.EGL_NONE,
            )
            context = EGL14.eglCreateContext(display, eglConfig, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
            check(context != EGL14.EGL_NO_CONTEXT) { "Failed to create OpenGL ES 3.0 EGLContext" }

            val surfaceAttribs = intArrayOf(
                EGL14.EGL_WIDTH, 1,
                EGL14.EGL_HEIGHT, 1,
                EGL14.EGL_NONE,
            )
            surface = EGL14.eglCreatePbufferSurface(display, eglConfig, surfaceAttribs, 0)
            check(surface != EGL14.EGL_NO_SURFACE) { "Failed to create EGL Pbuffer surface" }

            check(EGL14.eglMakeCurrent(display, surface, surface, context)) {
                "eglMakeCurrent failed"
            }
            return EglState(display, context, surface)
        } catch (t: Throwable) {
            if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
            if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
            EGL14.eglTerminate(display)
            throw t
        }
    }

    private fun destroyHeadlessEglContext(state: EglState) {
        EGL14.eglMakeCurrent(
            state.display,
            EGL14.EGL_NO_SURFACE,
            EGL14.EGL_NO_SURFACE,
            EGL14.EGL_NO_CONTEXT,
        )
        EGL14.eglDestroySurface(state.display, state.surface)
        EGL14.eglDestroyContext(state.display, state.context)
        EGL14.eglTerminate(state.display)
    }

    companion object {
        const val TILE_SIZE = 1024
    }
}
