package com.artperture.app.io

import java.io.InputStream

data class CubeLut3D(
    val title: String,
    val size: Int,
    /** Interleaved RGB triplets in R-fastest, G-middle, B-slowest order (`size^3 * 3`). */
    val rgbData: FloatArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CubeLut3D) return false
        return title == other.title && size == other.size && rgbData.contentEquals(other.rgbData)
    }

    override fun hashCode(): Int {
        var result = title.hashCode()
        result = 31 * result + size
        result = 31 * result + rgbData.contentHashCode()
        return result
    }
}

object CubeLutParser {
    private val WHITESPACE = Regex("\\s+")

    fun parse(inputStream: InputStream, fallbackTitle: String = "Custom LUT"): CubeLut3D =
        parse(inputStream.bufferedReader().use { it.readText() }, fallbackTitle)

    fun parse(content: String, fallbackTitle: String = "Custom LUT"): CubeLut3D {
        var title = fallbackTitle
        var lutSize = -1
        var domainMin = floatArrayOf(0f, 0f, 0f)
        var domainMax = floatArrayOf(1f, 1f, 1f)
        val entries = ArrayList<Float>()

        content.lineSequence().forEach { rawLine ->
            val line = rawLine.substringBefore('#').trim()
            if (line.isEmpty()) return@forEach

            when {
                line.startsWith("TITLE") -> {
                    title = line.removePrefix("TITLE").trim().trim('"').ifEmpty { fallbackTitle }
                }
                line.startsWith("LUT_3D_SIZE") -> {
                    val value = line.removePrefix("LUT_3D_SIZE").trim().toIntOrNull()
                        ?: throw IllegalArgumentException("Invalid LUT_3D_SIZE line: $line")
                    require(value in 2..65) { "LUT_3D_SIZE must be in 2..65, got $value" }
                    lutSize = value
                    entries.ensureCapacity(value * value * value * 3)
                }
                line.startsWith("DOMAIN_MIN") -> {
                    domainMin = parseTriplet(line.removePrefix("DOMAIN_MIN").trim())
                }
                line.startsWith("DOMAIN_MAX") -> {
                    domainMax = parseTriplet(line.removePrefix("DOMAIN_MAX").trim())
                }
                line.startsWith("LUT_1D_SIZE") -> {
                    throw IllegalArgumentException("1D .cube LUTs are not supported; expected LUT_3D_SIZE")
                }
                else -> {
                    val parts = line.split(WHITESPACE)
                    require(parts.size == 3) { "Expected 3 RGB floats per entry, got: $line" }
                    for (c in 0..2) {
                        val raw = parts[c].toFloatOrNull()
                            ?: throw IllegalArgumentException("Invalid float '$parts[c]' in .cube entry")
                        val span = (domainMax[c] - domainMin[c]).takeIf { it > 1e-6f } ?: 1f
                        val normalized = ((raw - domainMin[c]) / span).coerceIn(0f, 1f)
                        entries.add(normalized)
                    }
                }
            }
        }

        require(lutSize in 2..65) { "Missing LUT_3D_SIZE header in .cube file" }
        val expectedFloats = lutSize * lutSize * lutSize * 3
        require(entries.size == expectedFloats) {
            "Expected ${expectedFloats / 3} LUT entries for size $lutSize, found ${entries.size / 3}"
        }
        return CubeLut3D(title = title, size = lutSize, rgbData = entries.toFloatArray())
    }

    private fun parseTriplet(text: String): FloatArray {
        val parts = text.split(WHITESPACE)
        require(parts.size == 3) { "Expected 3 floats in domain triplet: $text" }
        return FloatArray(3) { idx ->
            parts[idx].toFloatOrNull() ?: throw IllegalArgumentException("Invalid float in domain: $text")
        }
    }
}
