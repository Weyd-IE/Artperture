package com.artperture.app.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonPrimitive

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

    fun decode(raw: String): ArtPreset {
        val root = json.parseToJsonElement(raw)
        if (root !is JsonObject) return json.decodeFromString(raw)
        val effectsElem = root["effects"]
        if (effectsElem !is JsonArray) return json.decodeFromJsonElement(root)

        var migrated = false
        val nextEffects = buildJsonArray {
            for (el in effectsElem) {
                if (el is JsonObject &&
                    el["type"]?.jsonPrimitive?.content == "cloth_warp" &&
                    "points" !in el &&
                    ("grabX" in el || "grabY" in el || "pullX" in el || "pullY" in el)
                ) {
                    migrated = true
                    val legacyPoint = buildJsonObject {
                        el["grabX"]?.let { put("grabX", it) }
                        el["grabY"]?.let { put("grabY", it) }
                        el["pullX"]?.let { put("pullX", it) }
                        el["pullY"]?.let { put("pullY", it) }
                    }
                    add(
                        buildJsonObject {
                            el.forEach { (k, v) -> put(k, v) }
                            put("points", buildJsonArray { add(legacyPoint) })
                        }
                    )
                } else if (el is JsonObject &&
                    el["type"]?.jsonPrimitive?.content == "shattered_glass" &&
                    "impactPoints" !in el &&
                    ("impactX" in el || "impactY" in el)
                ) {
                    migrated = true
                    val legacyImpact = buildJsonObject {
                        el["impactX"]?.let { put("x", it) }
                        el["impactY"]?.let { put("y", it) }
                    }
                    add(
                        buildJsonObject {
                            el.forEach { (k, v) -> put(k, v) }
                            put("impactPoints", buildJsonArray { add(legacyImpact) })
                        }
                    )
                } else {
                    add(el)
                }
            }
        }
        val finalRoot = if (migrated) {
            buildJsonObject {
                root.forEach { (k, v) -> put(k, if (k == "effects") nextEffects else v) }
            }
        } else {
            root
        }
        return json.decodeFromJsonElement(finalRoot)
    }
}
