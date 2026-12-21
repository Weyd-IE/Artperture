package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.SlitScanConfig
import com.artperture.app.model.SlitScanDirection
import kotlin.math.ceil

class SlitScanPass(context: Context) : RenderPass<SlitScanConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.slit_scan_frag),
    )

    override fun requiredHaloPx(
        config: SlitScanConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (isFirstPass || !config.enabled || config.opacity <= 0.001f) return 0
        val maxDim = maxOf(fullWidth, fullHeight).toFloat()
        return ceil(maxDim * 0.25f).toInt().coerceIn(16, 96)
    }

    override fun render(context: PassContext, config: SlitScanConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        val effectiveAngleDeg = when (config.direction) {
            SlitScanDirection.VERTICAL -> 0f
            SlitScanDirection.HORIZONTAL -> 90f
            SlitScanDirection.CUSTOM -> config.angleDeg
        }
        program.setInt("uMode", config.mode.ordinal)
        program.setFloat("uAngleRad", Math.toRadians(effectiveAngleDeg.toDouble()).toFloat())
        program.setFloat("uScanOffset", config.scanOffset.coerceIn(0.05f, 0.95f))
        program.setFloat("uSlitWidth", config.slitWidth.coerceIn(0.02f, 0.75f))
        program.setFloat("uDistortion", config.distortion.coerceIn(0f, 1f))
        program.setFloat("uSliceCount", config.sliceCount.coerceIn(4, 64).toFloat())
        program.setInt("uExtrudeSide", config.extrudeSide.ordinal)
        program.setFloat("uEdgeSoftness", config.edgeSoftness.coerceIn(0f, 1f))
        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}
