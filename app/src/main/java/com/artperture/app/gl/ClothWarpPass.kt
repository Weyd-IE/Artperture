package com.artperture.app.gl

import android.content.Context
import com.artperture.app.R
import com.artperture.app.model.ClothWarpConfig
import com.artperture.app.model.ClothWarpLayerOrder
import com.artperture.app.model.ClothWarpMode
import com.artperture.app.model.ClothWarpPoint
import kotlin.math.ceil

class ClothWarpPass(context: Context) : RenderPass<ClothWarpConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.cloth_warp_frag),
    )

    private val pointsBuffer = FloatArray(ClothWarpConfig.MAX_POINTS * 4)
    private val scalesBuffer = FloatArray(ClothWarpConfig.MAX_POINTS * 2)
    private val ctrlBuffer = FloatArray(ClothWarpConfig.MAX_POINTS * 2)
    private val ctrl2Buffer = FloatArray(ClothWarpConfig.MAX_POINTS * 2)

    override fun requiredHaloPx(
        config: ClothWarpConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (isFirstPass || !config.enabled || config.opacity <= 0.001f) return 0
        val maxDim = maxOf(fullWidth, fullHeight).toFloat()
        return ceil(config.clothRadius * config.pullStrength * maxDim * 0.35f).toInt().coerceIn(0, 64)
    }

    override fun render(context: PassContext, config: ClothWarpConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        val pts = config.points.ifEmpty { listOf(ClothWarpPoint()) }.take(ClothWarpConfig.MAX_POINTS)
        pts.forEachIndexed { idx, p ->
            pointsBuffer[idx * 4] = p.grabX
            pointsBuffer[idx * 4 + 1] = p.grabY
            pointsBuffer[idx * 4 + 2] = p.pullX
            pointsBuffer[idx * 4 + 3] = p.pullY
            scalesBuffer[idx * 2] = p.radiusScale
            scalesBuffer[idx * 2 + 1] = p.strengthScale
            ctrlBuffer[idx * 2] = p.ctrlX
            ctrlBuffer[idx * 2 + 1] = p.ctrlY
            ctrl2Buffer[idx * 2] = p.ctrl2X
            ctrl2Buffer[idx * 2 + 1] = p.ctrl2Y
        }

        val modeIdx = when (config.mode) {
            ClothWarpMode.PULL_SWATH -> 0
            ClothWarpMode.RADIAL -> 1
            ClothWarpMode.BEZIER_CURVE -> 2
        }
        val layerOrderIdx = when (config.layerOrder) {
            ClothWarpLayerOrder.OVER_UNMASKED -> 0
            ClothWarpLayerOrder.UNDER_UNMASKED -> 1
        }
        program.setInt("uMode", modeIdx)
        program.setInt("uLayerOrder", layerOrderIdx)
        program.setInt("uPointCount", pts.size)
        program.setVec4Array("uClothPoints", pts.size, pointsBuffer)
        program.setVec2Array("uClothScales", pts.size, scalesBuffer)
        program.setVec2Array("uClothCtrl", pts.size, ctrlBuffer)
        program.setVec2Array("uClothCtrl2", pts.size, ctrl2Buffer)
        program.setFloat("uPullStrength", config.pullStrength)
        program.setFloat("uClothRadius", config.clothRadius)
        program.setFloat("uFoldCount", config.foldCount)
        program.setFloat("uFoldSheen", config.foldSheen)
        program.setFloat("uRefraction", config.refraction)
        program.setFloat("uRadialTwist", config.radialTwist)
        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}

