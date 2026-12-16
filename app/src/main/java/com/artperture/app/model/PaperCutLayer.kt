package com.artperture.app.model

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class PaperCutLayer(
    val id: String,
    @JsonNames("label") val name: String,
    val visible: Boolean = true,
    val depthOffset: Float = 0f,
    val orderIndex: Int = 0,
    val autoBandIndex: Int? = null,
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
                    id = "auto_$idx",
                    name = labels[idx],
                    visible = true,
                    depthOffset = 0f,
                    orderIndex = idx,
                    autoBandIndex = idx,
                )
            }
        }
    }
}
