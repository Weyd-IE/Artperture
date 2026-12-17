package com.artperture.app.gl

import android.content.Context
import android.opengl.GLES30
import com.artperture.app.R
import com.artperture.app.model.ShatterImpactPoint
import com.artperture.app.model.ShatteredGlassConfig
import com.artperture.app.model.ShatteredGlassMode
import kotlin.math.ceil

class ShatteredGlassPass(context: Context) : RenderPass<ShatteredGlassConfig> {
    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.shattered_glass_frag),
    )
    private val impactBuffer = FloatArray(ShatteredGlassConfig.MAX_IMPACTS * 4)

    override fun requiredHaloPx(
        config: ShatteredGlassConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (isFirstPass || !config.enabled || config.opacity <= 0.001f) return 0
        val maxDim = maxOf(fullWidth, fullHeight).toFloat()
        val factor = if (config.mode == ShatteredGlassMode.RADIAL && config.gapSpread > 0.001f) 0.085f else 0.060f
        return ceil(factor * maxOf(config.shiftStrength, config.depthRefraction * 0.5f) * maxDim).toInt().coerceIn(0, 96)
    }

    override fun render(context: PassContext, config: ShatteredGlassConfig) {
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)
        val modeIdx = when (config.mode) {
            ShatteredGlassMode.RADIAL -> 0
            ShatteredGlassMode.FLAT -> 1
        }
        val impacts = config.impactPoints
            .ifEmpty { listOf(ShatterImpactPoint(config.impactX, config.impactY, 1f)) }
            .take(ShatteredGlassConfig.MAX_IMPACTS)
        impacts.forEachIndexed { i, pt ->
            impactBuffer[i * 4] = pt.x
            impactBuffer[i * 4 + 1] = pt.y
            impactBuffer[i * 4 + 2] = pt.radiusScale
            impactBuffer[i * 4 + 3] = 0f
        }

        val argb = config.backdropColorArgb
        val br = ((argb ushr 16) and 0xFFL).toFloat() / 255f
        val bg = ((argb ushr 8) and 0xFFL).toFloat() / 255f
        val bb = (argb and 0xFFL).toFloat() / 255f
        val hasBackdropTex = config.useBackdropImage && context.secondaryTexId != 0
        if (hasBackdropTex) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, context.secondaryTexId)
            program.setInt("uSecondaryTex", 2)
        } else {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, context.sourceTexId)
            program.setInt("uSecondaryTex", 2)
        }

        program.setInt("uMode", modeIdx)
        program.setFloat("uShardDensity", config.shardDensity)
        program.setFloat("uShiftStrength", config.shiftStrength)
        program.setFloat("uCrackHighlight", config.crackHighlight)
        program.setFloat("uFragmentVariation", config.fragmentVariation)
        program.setFloat("uDepthRefraction", config.depthRefraction)
        program.setFloat("uSecondaryFracture", config.secondaryFracture)
        program.setFloat("uDispersion", config.dispersion)
        program.setFloat("uSeed", config.seed.toFloat())
        program.setVec2("uImpactPoint", impacts.first().x, impacts.first().y)
        program.setInt("uImpactCount", impacts.size)
        program.setVec4Array("uImpactPoints", impacts.size, impactBuffer)
        program.setFloat("uImpactRadius", config.impactRadius)
        program.setFloat("uGapSpread", config.gapSpread)
        program.setVec3("uBackdropColor", br, bg, bb)
        program.setInt("uHasBackdropTex", if (hasBackdropTex) 1 else 0)
        context.bindTargetAndDraw()
    }

    override fun release() {
        program.release()
    }
}
