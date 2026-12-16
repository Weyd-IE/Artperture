package com.artperture.app.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ArtPreset(
    val id: String,
    val name: String,
    val styleId: String,
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val effects: List<EffectConfig>,
    val mask: MaskConfig = MaskConfig(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

object ArtPresetCodec {
    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        classDiscriminator = "type"
        prettyPrint = true
    }

    fun encode(preset: ArtPreset): String = json.encodeToString(preset)

    fun decode(raw: String): ArtPreset = json.decodeFromString(raw)
}
