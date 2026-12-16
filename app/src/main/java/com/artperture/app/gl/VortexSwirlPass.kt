package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.domain.SwirlAnchorGenerator
import com.artperture.app.model.VortexSwirlConfig

class VortexSwirlPass(context: Context) : RenderPass<VortexSwirlConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.vortex_swirl_frag),
    )
    private val packedSwirls = FloatArray(SwirlAnchorGenerator.MAX_SWIRLS * 4)

    override fun requiredHaloPx(
        config: VortexSwirlConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (isFirstPass || !config.enabled || config.opacity <= 0.001f || config.anchors.isEmpty()) {
            return 0
        }
        val minDim = minOf(fullWidth, fullHeight).toFloat()
        val maxRadius = config.anchors.maxOf { it.radius * config.radiusScale }
        return (maxRadius * minDim * 0.5f).toInt().coerceIn(0, 64)
    }

    override fun render(context: PassContext, config: VortexSwirlConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)

        val count = config.anchors.size.coerceAtMost(SwirlAnchorGenerator.MAX_SWIRLS)
        for (i in 0 until count) {
            val a = config.anchors[i]
            val base = i * 4
            packedSwirls[base] = a.cx
            packedSwirls[base + 1] = a.cy
            packedSwirls[base + 2] = a.radius
            packedSwirls[base + 3] = a.strength
        }

        program.setInt("uSwirlCount", count)
        if (count > 0) {
            program.setVec4Array("uSwirls", count, packedSwirls)
        }
        program.setFloat("uRadiusScale", config.radiusScale)
        program.setFloat("uTwistScale", config.twistScale)

        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}
