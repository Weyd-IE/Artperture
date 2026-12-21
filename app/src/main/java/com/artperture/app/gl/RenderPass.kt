package com.artperture.app.gl

import android.opengl.GLES30
import com.artperture.app.model.EffectConfig

data class TileUvRect(
    val uOffset: Float = 0f,
    val vOffset: Float = 0f,
    val uScale: Float = 1f,
    val vScale: Float = 1f,
) {
    companion object {
        val FULL = TileUvRect()
    }
}

data class PassContext(
    val sourceTexId: Int,
    val maskTexId: Int,
    val depthTexId: Int,
    val secondaryTexId: Int = 0,
    val fullWidth: Int,
    val fullHeight: Int,
    val targetFboId: Int,
    val viewportX: Int,
    val viewportY: Int,
    val viewportWidth: Int,
    val viewportHeight: Int,
    val tileUvRect: TileUvRect,
    val isFirstPass: Boolean,
    val flipY: Float,
    val quad: GlTextureUtils.FullscreenQuad,
    val scratchPool: FboScratchPool,
    val animTimeSec: Float = 0f,
) {
    fun bindCommonUniforms(program: ShaderProgram, opacity: Float) {
        program.use()

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sourceTexId)
        program.setInt("uSourceTex", 0)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, maskTexId)
        program.setInt("uMaskTex", 1)

        program.setVec2("uResolution", fullWidth.toFloat(), fullHeight.toFloat())
        program.setVec4(
            "uTileUvRect",
            tileUvRect.uOffset,
            tileUvRect.vOffset,
            tileUvRect.uScale,
            tileUvRect.vScale,
        )
        program.setFloat("uFlipY", flipY)
        program.setFloat("uOpacity", opacity.coerceIn(0f, 1f))
        program.setInt("uUseLocalSource", if (isFirstPass) 0 else 1)
    }

    fun bindTargetAndDraw() {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, targetFboId)
        GLES30.glViewport(viewportX, viewportY, viewportWidth, viewportHeight)
        quad.draw()
    }
}

interface RenderPass<T : EffectConfig> {
    fun requiredHaloPx(config: T, fullWidth: Int, fullHeight: Int, isFirstPass: Boolean): Int
    fun render(context: PassContext, config: T)
    fun release()
}
