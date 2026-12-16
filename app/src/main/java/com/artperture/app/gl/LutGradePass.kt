package com.artperture.app.gl

import android.content.Context
import android.net.Uri
import android.opengl.GLES30
import com.artperture.app.R
import com.artperture.app.domain.BuiltInLuts
import com.artperture.app.io.CubeLutParser
import com.artperture.app.model.LutGradeConfig

class LutGradePass(private val context: Context) : RenderPass<LutGradeConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.lut_grade_frag),
    )

    private var cachedKey: String? = null
    private var cachedTexId: Int = 0
    private var cachedSize: Int = 0

    override fun requiredHaloPx(
        config: LutGradeConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int = 0

    override fun render(context: PassContext, config: LutGradeConfig) {
        ensureLutLoaded(config)
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, cachedTexId)
        program.setInt("uLutTex", 2)
        program.setFloat("uLutSize", cachedSize.toFloat())
        program.setFloat("uIntensity", if (cachedTexId != 0) config.intensity else 0f)

        context.bindTargetAndDraw()
    }

    private fun ensureLutLoaded(config: LutGradeConfig) {
        val customUri = config.customLutUri?.takeIf { it.isNotBlank() }
        val key = customUri ?: "builtin:${config.lutId}"
        if (key == cachedKey && cachedTexId != 0) return

        val lut = if (customUri != null) {
            runCatching {
                val uri = Uri.parse(customUri)
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    CubeLutParser.parse(stream)
                }
            }.getOrNull() ?: BuiltInLuts.get(config.lutId)
        } else {
            BuiltInLuts.get(config.lutId)
        }

        GlTextureUtils.deleteTexture(cachedTexId)
        cachedTexId = GlTextureUtils.uploadLut3DTexture(lut)
        cachedSize = lut.size
        cachedKey = key
    }

    override fun release() {
        GlTextureUtils.deleteTexture(cachedTexId)
        cachedTexId = 0
        cachedKey = null
        cachedSize = 0
        program.release()
    }
}
