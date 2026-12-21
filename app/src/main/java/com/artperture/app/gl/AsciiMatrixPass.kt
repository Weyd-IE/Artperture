package com.artperture.app.gl

import android.content.Context
import android.opengl.GLES30
import com.artperture.app.R
import com.artperture.app.model.AsciiMatrixConfig
import kotlin.math.ceil

class AsciiMatrixPass(context: Context) : RenderPass<AsciiMatrixConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.ascii_matrix_frag),
    )

    private var cachedAtlasKey: String? = null
    private var atlasTexId: Int = 0
    private var atlasGlyphCount: Int = 16

    override fun requiredHaloPx(
        config: AsciiMatrixConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (!config.enabled || config.opacity <= 0.001f) return 0
        val cellPx = ceil(fullWidth.toFloat() / config.gridDensity.coerceIn(24, 140)).toInt()
        return cellPx.coerceIn(8, 64)
    }

    override fun render(context: PassContext, config: AsciiMatrixConfig) {
        val atlasKey = "${config.charset.name}|${config.customChars}|${config.autoSortCustom}"
        if (atlasKey != cachedAtlasKey || atlasTexId == 0) {
            GlTextureUtils.deleteTexture(atlasTexId)
            val atlas = AsciiGlyphAtlas.buildAtlas(
                charset = config.charset,
                customChars = config.customChars,
                autoSortCustom = config.autoSortCustom,
            )
            atlasTexId = GlTextureUtils.uploadR8MipmapTexture(atlas.width, atlas.height, atlas.pixels)
            atlasGlyphCount = atlas.glyphCount
            cachedAtlasKey = atlasKey
        }

        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, atlasTexId)
        program.setInt("uGlyphAtlasTex", 2)
        program.setInt("uGlyphCount", atlasGlyphCount)
        program.setFloat("uGridCols", config.gridDensity.coerceIn(24, 140).toFloat())
        program.setFloat("uCharSpacing", config.charSpacing.coerceIn(0.55f, 1.15f))
        program.setFloat("uContrast", config.contrast.coerceIn(0.5f, 2.2f))
        program.setFloat("uBrightnessBias", config.brightnessBias.coerceIn(-0.35f, 0.35f))
        program.setFloat("uVariation", config.variation.coerceIn(0f, 0.35f))
        program.setInt("uInvertRamp", if (config.invertRamp) 1 else 0)
        program.setInt("uColorMode", config.colorMode.ordinal)

        val fg = config.glyphColorArgb
        program.setVec3(
            "uGlyphColor",
            ((fg ushr 16) and 0xFFL).toFloat() / 255f,
            ((fg ushr 8) and 0xFFL).toFloat() / 255f,
            (fg and 0xFFL).toFloat() / 255f,
        )
        val bg = config.backgroundColorArgb
        program.setVec3(
            "uBgColor",
            ((bg ushr 16) and 0xFFL).toFloat() / 255f,
            ((bg ushr 8) and 0xFFL).toFloat() / 255f,
            (bg and 0xFFL).toFloat() / 255f,
        )
        program.setFloat("uBgPhotoMix", config.backgroundPhotoMix.coerceIn(0f, 0.6f))
        context.bindTargetAndDraw()
    }

    override fun release() {
        GlTextureUtils.deleteTexture(atlasTexId)
        atlasTexId = 0
        cachedAtlasKey = null
        program.release()
    }
}
