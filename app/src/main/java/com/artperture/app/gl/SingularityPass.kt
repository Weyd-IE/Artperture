package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.SingularityAnchor
import com.artperture.app.model.SingularityConfig
import kotlin.math.ceil

class SingularityPass(context: Context) : RenderPass<SingularityConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.singularity_frag),
    )
    private val anchorBuffer = FloatArray(SingularityConfig.MAX_ANCHORS * 4)

    override fun requiredHaloPx(
        config: SingularityConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (isFirstPass || !config.enabled || config.opacity <= 0.001f) return 0
        val maxDim = maxOf(fullWidth, fullHeight).toFloat()
        val maxR = config.anchors.maxOfOrNull { it.radius } ?: 0.26f
        return ceil(maxR * maxDim * 0.55f).toInt().coerceIn(16, 128)
    }

    override fun render(context: PassContext, config: SingularityConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        val anchors = config.anchors.ifEmpty { listOf(SingularityAnchor()) }.take(SingularityConfig.MAX_ANCHORS)
        anchors.forEachIndexed { i, a ->
            anchorBuffer[i * 4] = a.x
            anchorBuffer[i * 4 + 1] = a.y
            anchorBuffer[i * 4 + 2] = a.radius
            anchorBuffer[i * 4 + 3] = a.strength
        }
        program.setInt("uAnchorCount", anchors.size)
        program.setVec4Array("uAnchors", anchors.size, anchorBuffer)
        program.setFloat("uPullStrength", config.pullStrength)
        program.setFloat("uTwistStrength", config.twistStrength)
        program.setFloat("uEventHorizon", config.eventHorizon)
        program.setFloat("uEinsteinRing", config.einsteinRing)
        program.setFloat("uChromaticFringe", config.chromaticFringe)
        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}
