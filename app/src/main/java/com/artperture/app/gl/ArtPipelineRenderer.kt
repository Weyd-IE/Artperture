package com.artperture.app.gl

import android.content.Context
import android.opengl.GLES30
import com.artperture.app.R
import com.artperture.app.model.EffectConfig

/**
 * Executes an ordered list of [EffectConfig] passes inside any active OpenGL ES 3.0 context
 * (shared identically by live preview and tiled offscreen export).
 */
class ArtPipelineRenderer(context: Context) {
    private val registry = EffectRegistry(context)
    private val passthroughProgram = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.passthrough_frag),
    )
    private val quad = GlTextureUtils.FullscreenQuad()
    private val scratchPool = FboScratchPool()
    private var whiteFallbackTexId: Int = GlTextureUtils.createWhiteFallbackTexture()

    fun requiredHaloPx(effects: List<EffectConfig>, fullWidth: Int, fullHeight: Int): Int {
        val active = effects.filter { it.enabled && it.opacity > 0.001f }
        if (active.isEmpty()) return 0
        var total = 0
        active.forEachIndexed { index, config ->
            total += requiredHaloForConfig(config, fullWidth, fullHeight, isFirstPass = index == 0)
        }
        return total.coerceIn(0, 64)
    }

    fun render(
        sourceTexId: Int,
        maskTexId: Int = 0,
        layerMapTexId: Int = 0,
        fullWidth: Int,
        fullHeight: Int,
        effects: List<EffectConfig>,
        bypassEffects: Boolean,
        targetFboId: Int,
        viewportX: Int,
        viewportY: Int,
        viewportWidth: Int,
        viewportHeight: Int,
        tileUvRect: TileUvRect,
        fboWidth: Int,
        fboHeight: Int,
    ) {
        val active = if (bypassEffects) emptyList() else effects.filter { it.enabled && it.opacity > 0.001f }
        val flipY = if (targetFboId == 0) 1f else -1f
        val effectiveMaskTexId = if (maskTexId != 0) maskTexId else whiteFallbackTexId

        if (active.isEmpty()) {
            val ctx = PassContext(
                sourceTexId = sourceTexId,
                maskTexId = effectiveMaskTexId,
                depthTexId = layerMapTexId,
                fullWidth = fullWidth,
                fullHeight = fullHeight,
                targetFboId = targetFboId,
                viewportX = viewportX,
                viewportY = viewportY,
                viewportWidth = viewportWidth,
                viewportHeight = viewportHeight,
                tileUvRect = tileUvRect,
                isFirstPass = true,
                flipY = flipY,
                quad = quad,
                scratchPool = scratchPool,
            )
            ctx.bindCommonUniforms(passthroughProgram, 1f)
            ctx.bindTargetAndDraw()
            return
        }

        var currentTexId = sourceTexId
        for (i in active.indices) {
            val isFirst = i == 0
            val isLast = i == active.lastIndex
            val config = active[i]

            if (isLast) {
                val ctx = PassContext(
                    sourceTexId = currentTexId,
                    maskTexId = effectiveMaskTexId,
                    depthTexId = layerMapTexId,
                    fullWidth = fullWidth,
                    fullHeight = fullHeight,
                    targetFboId = targetFboId,
                    viewportX = viewportX,
                    viewportY = viewportY,
                    viewportWidth = viewportWidth,
                    viewportHeight = viewportHeight,
                    tileUvRect = tileUvRect,
                    isFirstPass = isFirst,
                    flipY = flipY,
                    quad = quad,
                    scratchPool = scratchPool,
                )
                renderConfig(ctx, config)
            } else {
                val pingPongSlot = i % 2
                val intermediate = scratchPool.acquire(
                    slotIndex = pingPongSlot,
                    width = fboWidth.coerceAtLeast(1),
                    height = fboHeight.coerceAtLeast(1),
                    internalFormat = GLES30.GL_RGBA8,
                )
                val ctx = PassContext(
                    sourceTexId = currentTexId,
                    maskTexId = effectiveMaskTexId,
                    depthTexId = layerMapTexId,
                    fullWidth = fullWidth,
                    fullHeight = fullHeight,
                    targetFboId = intermediate.fboId,
                    viewportX = 0,
                    viewportY = 0,
                    viewportWidth = intermediate.width,
                    viewportHeight = intermediate.height,
                    tileUvRect = tileUvRect,
                    isFirstPass = isFirst,
                    flipY = -1f,
                    quad = quad,
                    scratchPool = scratchPool,
                )
                renderConfig(ctx, config)
                currentTexId = intermediate.textureId
            }
        }
    }

    fun release() {
        registry.release()
        passthroughProgram.release()
        quad.release()
        scratchPool.release()
        GlTextureUtils.deleteTexture(whiteFallbackTexId)
        whiteFallbackTexId = 0
    }

    private fun <T : EffectConfig> renderConfig(context: PassContext, config: T) {
        registry.passFor(config).render(context, config)
    }

    private fun <T : EffectConfig> requiredHaloForConfig(
        config: T,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int = registry.passFor(config).requiredHaloPx(config, fullWidth, fullHeight, isFirstPass)
}
