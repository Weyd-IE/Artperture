package com.artperture.app.model

import kotlinx.serialization.Serializable

@Serializable
enum class MaskMode {
    FULL_IMAGE,
    SKY_ONLY,
    BACKGROUND_ONLY,
}

@Serializable
data class MaskConfig(
    val mode: MaskMode = MaskMode.FULL_IMAGE,
    val featherRadius: Float = 0.15f,
    val invert: Boolean = false,
)
