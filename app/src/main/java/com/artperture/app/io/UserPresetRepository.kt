package com.artperture.app.io

import android.content.Context
import com.artperture.app.model.ArtPreset
import com.artperture.app.model.ArtPresetCodec
import java.io.File

class UserPresetRepository(private val presetsDir: File) {

    constructor(context: Context) : this(File(context.filesDir, "presets"))

    fun listPresets(): List<ArtPreset> {
        if (!presetsDir.exists() || !presetsDir.isDirectory) return emptyList()
        return presetsDir.listFiles { file -> file.isFile && file.extension == "json" }
            ?.sortedByDescending { it.lastModified() }
            ?.mapNotNull { file -> runCatching { ArtPresetCodec.decode(file.readText()) }.getOrNull() }
            ?: emptyList()
    }

    fun savePreset(preset: ArtPreset): ArtPreset {
        if (!presetsDir.exists()) {
            presetsDir.mkdirs()
        }
        val target = File(presetsDir, presetFileName(preset.id))
        val tmp = File(presetsDir, "${target.name}.tmp")
        try {
            tmp.writeText(ArtPresetCodec.encode(preset))
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        } catch (t: Throwable) {
            tmp.delete()
            throw t
        }
        return preset
    }

    fun deletePreset(id: String): Boolean {
        val target = File(presetsDir, presetFileName(id))
        return target.exists() && target.delete()
    }

    companion object {
        private val SAFE_ID_CHARS = Regex("[^a-zA-Z0-9_-]")

        fun presetFileName(id: String): String {
            val cleaned = id.replace(SAFE_ID_CHARS, "_").trim('_').take(55).ifEmpty { "preset" }
            val needsHash = cleaned != id
            val name = if (needsHash) {
                val hash = Integer.toHexString(id.hashCode()).padStart(8, '0')
                "${cleaned}_$hash"
            } else {
                cleaned
            }
            return "$name.json"
        }
    }
}
