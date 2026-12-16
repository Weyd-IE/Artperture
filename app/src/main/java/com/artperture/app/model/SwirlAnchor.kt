package com.artperture.app.model

import kotlinx.serialization.Serializable

/**
 * Normalized swirl center and polar warp parameters in full-image [0, 1] UV coordinates.
 * [radius] is expressed as a fraction of the image's short edge; [strength] is signed twist in radians.
 */
@Serializable
data class SwirlAnchor(
    val cx: Float,
    val cy: Float,
    val radius: Float = 0.22f,
    val strength: Float = 2.4f,
)
