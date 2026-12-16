package com.artperture.app.io

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.io.StringReader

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
    private const val MAX_LUT_SIZE = 65
    private const val MAX_LUT_BYTES = 16L * 1024L * 1024L // 16 MB cap prevents OOM on arbitrary */* files
    private const val MAX_LUT_LINES = 300_000

    fun parse(inputStream: InputStream, fallbackTitle: String = "Custom LUT"): CubeLut3D =
        BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { reader ->
            parse(reader, fallbackTitle)
        }

    fun parse(content: String, fallbackTitle: String = "Custom LUT"): CubeLut3D =
        BufferedReader(StringReader(content)).use { reader ->
            parse(reader, fallbackTitle)
        }

    private fun parse(reader: BufferedReader, fallbackTitle: String): CubeLut3D {
        var title = fallbackTitle
        var lutSize = -1
        var domainMin = floatArrayOf(0f, 0f, 0f)
        var domainMax = floatArrayOf(1f, 1f, 1f)
        var data: FloatArray? = null
        var dataIdx = 0
        var totalChars = 0L
        var lineCount = 0

        while (true) {
            val rawLine = reader.readLine() ?: break
            lineCount++
            totalChars += rawLine.length + 1
            require(totalChars <= MAX_LUT_BYTES && lineCount <= MAX_LUT_LINES) {
                ".cube file exceeds maximum supported size"
            }

            val line = rawLine.substringBefore('#').trim()
            if (line.isEmpty()) continue

            when {
                line.startsWith("TITLE") -> {
                    title = line.removePrefix("TITLE").trim().trim('"').ifEmpty { fallbackTitle }
                }
                line.startsWith("LUT_3D_SIZE") -> {
                    val value = line.removePrefix("LUT_3D_SIZE").trim().toIntOrNull()
                        ?: throw IllegalArgumentException("Invalid LUT_3D_SIZE line: $line")
                    require(value in 2..MAX_LUT_SIZE) { "LUT_3D_SIZE must be in 2..$MAX_LUT_SIZE, got $value" }
                    lutSize = value
                    data = FloatArray(value * value * value * 3)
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
                    val target = data
                        ?: throw IllegalArgumentException("LUT_3D_SIZE header must appear before RGB entries")
                    val parts = line.split(WHITESPACE)
                    require(parts.size == 3) { "Expected 3 RGB floats per entry, got: $line" }
                    require(dataIdx + 3 <= target.size) {
                        "Too many LUT entries for size $lutSize"
                    }
                    for (c in 0..2) {
                        val raw = parts[c].toFloatOrNull()
                        require(raw != null && raw.isFinite()) {
                            "Invalid float '${parts[c]}' in .cube entry"
                        }
                        val span = domainMax[c] - domainMin[c]
                        require(span.isFinite() && span > 1e-6f) {
                            "Invalid DOMAIN_MIN/DOMAIN_MAX range on channel $c"
                        }
                        target[dataIdx++] = ((raw - domainMin[c]) / span).coerceIn(0f, 1f)
                    }
                }
            }
        }

        require(lutSize in 2..MAX_LUT_SIZE && data != null) { "Missing LUT_3D_SIZE header in .cube file" }
        val expectedFloats = lutSize * lutSize * lutSize * 3
        require(dataIdx == expectedFloats) {
            "Expected ${expectedFloats / 3} LUT entries for size $lutSize, found ${dataIdx / 3}"
        }
        return CubeLut3D(title = title, size = lutSize, rgbData = data)
    }

    private fun parseTriplet(text: String): FloatArray {
        val parts = text.split(WHITESPACE)
        require(parts.size == 3) { "Expected 3 floats in domain triplet: $text" }
        return FloatArray(3) { idx ->
            val v = parts[idx].toFloatOrNull()
            require(v != null && v.isFinite()) { "Invalid float in domain: $text" }
            v
        }
    }
}
