package com.artperture.app.model

import kotlinx.serialization.Serializable

@Serializable
enum class MaskMode {
    FULL_IMAGE,
    SKY_ONLY,
    BACKGROUND_ONLY,
    FOREGROUND_ONLY,
    SUBJECT_ONLY,
    CUSTOM,
}

@Serializable
enum class MaskOverlayColor(val label: String, val argb: Long) {
    RED("Red", 0xFFE53935),
    CYAN("Cyan", 0xFF00BCD4),
    LIME("Lime", 0xFF4CAF50),
    AMBER("Amber", 0xFFFFC107),
    MAGENTA("Magenta", 0xFFE040FB),
    BLUE("Blue", 0xFF2979FF),
}

@Serializable
data class MaskConfig(
    val mode: MaskMode = MaskMode.FULL_IMAGE,
    val featherRadius: Float = 0.15f,
    val invert: Boolean = false,
    val overlayColor: MaskOverlayColor = MaskOverlayColor.RED,
)
