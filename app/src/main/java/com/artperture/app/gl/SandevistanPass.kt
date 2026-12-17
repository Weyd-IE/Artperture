package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.ClothWarpLayerOrder
import com.artperture.app.model.CurvePoint
import com.artperture.app.model.SandevistanConfig
import com.artperture.app.model.SandevistanGradientPreset
import kotlin.math.ceil
import kotlin.math.hypot

class SandevistanPass(context: Context) : RenderPass<SandevistanConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.sandevistan_frag),
    )
    private val curveBuffer = FloatArray(SandevistanConfig.MAX_CURVE_POINTS * 2)

    override fun requiredHaloPx(
        config: SandevistanConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (isFirstPass || !config.enabled || config.opacity <= 0.001f) return 0
        val maxDim = maxOf(fullWidth, fullHeight).toFloat()
        val pts = resolvedPoints(config)
        val span = hypot(pts.last().x - pts.first().x, pts.last().y - pts.first().y)
        return ceil(span * maxDim * 0.55f).toInt().coerceIn(16, 128)
    }

    private fun resolvedPoints(config: SandevistanConfig): List<CurvePoint> =
        if (config.curvePoints.size >= 3) {
            config.curvePoints.take(SandevistanConfig.MAX_CURVE_POINTS)
        } else {
            listOf(
                CurvePoint(config.startX, config.startY),
                CurvePoint(config.ctrlX, config.ctrlY),
                CurvePoint(config.endX, config.endY),
            )
        }

    override fun render(context: PassContext, config: SandevistanConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        val (c0, c1, c2) = when (config.gradientPreset) {
            SandevistanGradientPreset.EDGERUNNERS -> Triple(0xFF38BDF8L, 0xFFA855F7L, 0xFFEF4444L)
            SandevistanGradientPreset.CYBER_NEON -> Triple(0xFF2DD4BFL, 0xFF3B82F6L, 0xFFEC4899L)
            SandevistanGradientPreset.SOLAR_FLARE -> Triple(0xFFFACC15L, 0xFFF97316L, 0xFFDC2626L)
            SandevistanGradientPreset.CUSTOM -> Triple(config.colorStartArgb, config.colorMidArgb, config.colorEndArgb)
        }
        val pts = resolvedPoints(config)
        pts.forEachIndexed { idx, p ->
            curveBuffer[idx * 2] = p.x
            curveBuffer[idx * 2 + 1] = p.y
        }
        program.setVec2("uP0", pts.first().x, pts.first().y)
        program.setVec2("uP1", pts[pts.size / 2].x, pts[pts.size / 2].y)
        program.setVec2("uP2", pts.last().x, pts.last().y)
        program.setInt("uCurveCount", pts.size)
        program.setVec2Array("uCurvePoints", pts.size, curveBuffer)
        program.setInt("uTrailCount", config.trailCount.coerceIn(3, 14))
        program.setFloat("uFadeStrength", config.fadeStrength)
        program.setFloat("uOutlineGlow", config.outlineGlow)
        program.setInt("uLayerOrder", if (config.layerOrder == ClothWarpLayerOrder.OVER_UNMASKED) 0 else 1)
        setArgbVec3("uColorStart", c0)
        setArgbVec3("uColorMid", c1)
        setArgbVec3("uColorEnd", c2)
        context.bindTargetAndDraw()
    }

    private fun setArgbVec3(name: String, argb: Long) {
        val r = ((argb ushr 16) and 0xFFL).toFloat() / 255f
        val g = ((argb ushr 8) and 0xFFL).toFloat() / 255f
        val b = (argb and 0xFFL).toFloat() / 255f
        program.setVec3(name, r, g, b)
    }

    override fun release() {
        program.release()
    }
}
