package com.artperture.app.model

/**
 * Immutable snapshot of an applied filter stage in the non-destructive multi-filter stack.
 */
data class AppliedFilterStage(
    val id: String,
    val styleId: String,
    val styleName: String,
    val effects: List<EffectConfig>,
    val maskConfig: MaskConfig = MaskConfig(),
    val maskData: MaskData? = null,
    val layerMapData: MaskData? = null,
    val visible: Boolean = true,
)
