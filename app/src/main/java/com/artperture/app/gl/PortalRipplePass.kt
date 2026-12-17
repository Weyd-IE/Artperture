package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.PortalRippleConfig
import com.artperture.app.model.PortalRippleMode
import com.artperture.app.model.PortalShapeMode
import kotlin.math.ceil

class PortalRipplePass(context: Context) : RenderPass<PortalRippleConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.portal_ripple_frag),
    )

    override fun requiredHaloPx(
        config: PortalRippleConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (isFirstPass || !config.enabled || config.opacity <= 0.001f) return 0
        val maxDim = maxOf(fullWidth, fullHeight).toFloat()
        return ceil(config.warpStrength * maxDim * 0.06f).toInt().coerceIn(8, 80)
    }

    override fun render(context: PassContext, config: PortalRippleConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        val shapeIdx = when (config.shapeMode) {
            PortalShapeMode.MASK_REGION -> 0
            PortalShapeMode.RECT_FRAME -> 1
            PortalShapeMode.CIRCLE_FRAME -> 2
        }
        val rippleIdx = when (config.rippleMode) {
            PortalRippleMode.LIQUID_RINGS -> 0
            PortalRippleMode.DOMAIN_SWIRL -> 1
        }
        program.setInt("uShapeMode", shapeIdx)
        program.setInt("uRippleMode", rippleIdx)
        program.setVec2("uCenter", config.centerX, config.centerY)
        program.setVec2("uFrameSize", config.frameWidth, config.frameHeight)
        program.setFloat("uRippleFrequency", config.rippleFrequency)
        program.setFloat("uWarpStrength", config.warpStrength)
        program.setFloat("uRefraction", config.refraction)
        program.setFloat("uEdgeRimGlow", config.edgeRimGlow)
        program.setInt("uInvertPortal", if (config.invertPortal) 1 else 0)
        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}
