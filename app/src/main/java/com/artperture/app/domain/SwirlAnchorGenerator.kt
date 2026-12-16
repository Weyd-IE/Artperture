package com.artperture.app.domain

import com.artperture.app.model.SwirlAnchor
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Pluggable spatial weight provider for swirl anchor placement.
 * Milestone 1 uses [UniformWeightProvider]; Milestone 3 supplies segmentation/contrast weights.
 */
fun interface AnchorWeightProvider {
    fun weightAt(u: Float, v: Float): Float
}

object UniformWeightProvider : AnchorWeightProvider {
    override fun weightAt(u: Float, v: Float): Float = 1f
}

object SwirlAnchorGenerator {
    const val MAX_SWIRLS = 16

    fun generate(
        seed: Int,
        count: Int,
        margin: Float = 0.12f,
        baseRadius: Float = 0.22f,
        baseStrength: Float = 2.4f,
        weightProvider: AnchorWeightProvider = UniformWeightProvider,
    ): List<SwirlAnchor> {
        val clampedCount = count.coerceIn(0, MAX_SWIRLS)
        if (clampedCount == 0) return emptyList()

        val safeMargin = margin.coerceIn(0f, 0.45f)
        val span = (1f - 2f * safeMargin).coerceAtLeast(0.05f)
        val minSpacing = (0.55f / kotlin.math.sqrt(clampedCount.toFloat())).coerceIn(0.08f, 0.28f)

        val rng = Random(seed)
        val result = ArrayList<SwirlAnchor>(clampedCount)

        for (i in 0 until clampedCount) {
            var bestX = safeMargin + rng.nextFloat() * span
            var bestY = safeMargin + rng.nextFloat() * span
            var bestScore = -1f

            // Sample candidates and pick highest weight * spacing score so M3 masks guide placement cleanly.
            val candidateTrials = 24
            for (t in 0 until candidateTrials) {
                val u = safeMargin + rng.nextFloat() * span
                val v = safeMargin + rng.nextFloat() * span
                val weight = weightProvider.weightAt(u, v).coerceAtLeast(0f)
                if (weight <= 0f) continue

                val nearestDist = if (result.isEmpty()) {
                    1f
                } else {
                    result.minOf { existing -> hypot(u - existing.cx, v - existing.cy) }
                }
                val spacingScore = (nearestDist / minSpacing).coerceAtMost(1.2f)
                val jitter = 0.9f + rng.nextFloat() * 0.2f
                val score = weight * spacingScore * jitter
                if (score > bestScore) {
                    bestScore = score
                    bestX = u
                    bestY = v
                }
            }

            val radiusJitter = 0.80f + rng.nextFloat() * 0.40f
            val strengthJitter = 0.78f + rng.nextFloat() * 0.44f
            val sign = if (i % 2 == 0) 1f else -1f

            result.add(
                SwirlAnchor(
                    cx = bestX,
                    cy = bestY,
                    radius = (baseRadius * radiusJitter).coerceIn(0.06f, 0.65f),
                    strength = sign * baseStrength * strengthJitter,
                )
            )
        }
        return result
    }
}
