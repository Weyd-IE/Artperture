package com.artperture.app.domain

import com.artperture.app.io.CubeLut3D
import com.artperture.app.model.LutGradeConfig
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.pow

object BuiltInLuts {
    const val LUT_SIZE = 17

    private val cache = ConcurrentHashMap<String, CubeLut3D>()

    fun get(lutId: String): CubeLut3D = cache.computeIfAbsent(lutId) {
        when (it) {
            LutGradeConfig.BUILTIN_LUT_SUNSET -> buildWarmSunset()
            LutGradeConfig.BUILTIN_LUT_CHIAROSCURO -> buildChiaroscuro()
            else -> buildStarryCobaltGold()
        }
    }

    private fun buildStarryCobaltGold(): CubeLut3D =
        buildTable("Starry Cobalt & Gold") { r, g, b ->
            val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
            val shadowMix = (1f - smoothstep(0.05f, 0.52f, lum))
            val highlightMix = smoothstep(0.48f, 0.96f, lum)

            // Deep ultramarine/cobalt shadows + luminous cadmium gold highlights
            var outR = r * 0.90f - 0.06f * shadowMix + 0.22f * highlightMix
            var outG = g * 0.95f - 0.02f * shadowMix + 0.14f * highlightMix
            var outB = b * 1.05f + 0.24f * shadowMix - 0.16f * highlightMix

            // Contrast S-curve
            outR = sCurve(outR, 0.22f)
            outG = sCurve(outG, 0.22f)
            outB = sCurve(outB, 0.22f)
            Triple(outR, outG, outB)
        }

    private fun buildWarmSunset(): CubeLut3D =
        buildTable("Warm Sunset") { r, g, b ->
            val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
            val mid = (4f * lum * (1f - lum)).coerceIn(0f, 1f)
            val shadow = (1f - smoothstep(0f, 0.4f, lum))

            val outR = sCurve(r + 0.12f * mid + 0.04f * shadow, 0.15f)
            val outG = sCurve(g + 0.04f * mid - 0.02f * shadow, 0.15f)
            val outB = sCurve(b * 0.90f - 0.08f * mid + 0.05f * shadow, 0.15f)
            Triple(outR, outG, outB)
        }

    private fun buildChiaroscuro(): CubeLut3D =
        buildTable("Chiaroscuro") { r, g, b ->
            val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
            // Slightly desaturated painterly midtones, cool shadows, warm ivory highlights
            val satR = mix(lum, r, 0.84f)
            val satG = mix(lum, g, 0.84f)
            val satB = mix(lum, b, 0.84f)
            val shadow = 1f - smoothstep(0.02f, 0.38f, lum)
            val high = smoothstep(0.55f, 0.98f, lum)

            val outR = sCurve((satR - 0.03f * shadow + 0.08f * high).coerceIn(0f, 1f).pow(1.04f), 0.34f)
            val outG = sCurve((satG - 0.02f * shadow + 0.05f * high).coerceIn(0f, 1f).pow(1.04f), 0.34f)
            val outB = sCurve((satB + 0.03f * shadow - 0.05f * high).coerceIn(0f, 1f).pow(1.04f), 0.34f)
            Triple(outR, outG, outB)
        }

    private inline fun buildTable(
        title: String,
        transform: (r: Float, g: Float, b: Float) -> Triple<Float, Float, Float>,
    ): CubeLut3D {
        val n = LUT_SIZE
        val data = FloatArray(n * n * n * 3)
        val denom = (n - 1).toFloat()
        var idx = 0
        for (bi in 0 until n) {
            val b = bi / denom
            for (gi in 0 until n) {
                val g = gi / denom
                for (ri in 0 until n) {
                    val r = ri / denom
                    val (or, og, ob) = transform(r, g, b)
                    data[idx++] = or.coerceIn(0f, 1f)
                    data[idx++] = og.coerceIn(0f, 1f)
                    data[idx++] = ob.coerceIn(0f, 1f)
                }
            }
        }
        return CubeLut3D(title = title, size = n, rgbData = data)
    }

    private fun sCurve(x: Float, strength: Float): Float {
        val c = x.coerceIn(0f, 1f)
        val s = c * c * (3f - 2f * c)
        return mix(c, s, strength)
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
