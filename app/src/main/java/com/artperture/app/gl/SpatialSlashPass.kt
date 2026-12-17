package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.SlashLine
import com.artperture.app.model.SpatialSlashConfig
import kotlin.math.ceil

class SpatialSlashPass(context: Context) : RenderPass<SpatialSlashConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.spatial_slash_frag),
    )
    private val slashBuffer = FloatArray(SpatialSlashConfig.MAX_SLASHES * 4)

    override fun requiredHaloPx(
        config: SpatialSlashConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (isFirstPass || !config.enabled || config.opacity <= 0.001f) return 0
        val maxDim = maxOf(fullWidth, fullHeight).toFloat()
        val shiftPx = maxOf(config.offsetAmount * 0.09f, config.tearOpen * 0.08f) * maxDim
        return ceil(shiftPx).toInt().coerceIn(8, 96)
    }

    override fun render(context: PassContext, config: SpatialSlashConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        val lines = config.slashes.ifEmpty { listOf(SlashLine()) }.take(SpatialSlashConfig.MAX_SLASHES)
        lines.forEachIndexed { i, line ->
            slashBuffer[i * 4] = line.x1
            slashBuffer[i * 4 + 1] = line.y1
            slashBuffer[i * 4 + 2] = line.x2
            slashBuffer[i * 4 + 3] = line.y2
        }
        program.setInt("uSlashCount", lines.size)
        program.setVec4Array("uSlashes", lines.size, slashBuffer)
        program.setFloat("uOffsetAmount", config.offsetAmount)
        program.setFloat("uTearOpen", config.tearOpen)
        program.setFloat("uSeamWidth", config.seamWidth)
        program.setFloat("uChromaticFringe", config.chromaticFringe)
        program.setFloat("uGlowIntensity", config.glowIntensity)
        program.setFloat("uEdgeIrregularity", config.edgeIrregularity)
        program.setFloat("uVoidDepth", config.voidDepth)
        val argb = config.seamColorArgb
        program.setVec3(
            "uSeamColor",
            ((argb ushr 16) and 0xFFL).toFloat() / 255f,
            ((argb ushr 8) and 0xFFL).toFloat() / 255f,
            (argb and 0xFFL).toFloat() / 255f,
        )
        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}
