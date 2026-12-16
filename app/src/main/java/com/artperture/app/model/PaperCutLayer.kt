package com.artperture.app.model

import kotlinx.serialization.Serializable

@Serializable
data class PaperCutLayer(
    val id: Int,
    val label: String,
    val visible: Boolean = true,
    val depthOffset: Float = 0f,
    val orderIndex: Int = id,
) {
    companion object {
        fun defaultLayers(count: Int): List<PaperCutLayer> {
            val n = count.coerceIn(3, 7)
            val labels = when (n) {
                3 -> listOf("Far Sky", "Midground", "Foreground")
                4 -> listOf("Far Sky", "Horizon", "Midground", "Subject")
                5 -> listOf("Far Sky", "Horizon", "Midground", "Foreground", "Subject")
                6 -> listOf("Far Sky", "Upper Sky", "Horizon", "Midground", "Foreground", "Subject")
                else -> listOf("Far Sky", "Upper Sky", "Clouds", "Horizon", "Midground", "Foreground", "Subject")
            }
            return List(n) { idx ->
                PaperCutLayer(
                    id = idx,
                    label = labels[idx],
                    visible = true,
                    depthOffset = 0f,
                    orderIndex = idx,
                )
            }
        }
    }
}
