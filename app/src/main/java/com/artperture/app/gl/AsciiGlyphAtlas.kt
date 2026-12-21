package com.artperture.app.gl

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.artperture.app.model.AsciiCharset

data class GlyphAtlasData(
    val width: Int,
    val height: Int,
    val pixels: ByteArray,
    val glyphCount: Int,
    val orderedChars: List<Char>,
)

object AsciiGlyphAtlas {
    const val GRID_DIM = 8
    const val CELL_PX = 64
    const val ATLAS_SIZE = GRID_DIM * CELL_PX // 512
    const val MAX_GLYPHS = GRID_DIM * GRID_DIM // 64

    const val CHARS_STANDARD = " .'`^\",:;Il!i><~+_-?][}{1)(|/tfjrxnuvczXYUJCLQ0OZmwqpdbkhao*#MW&8%B@$"
    // Balanced 16-level ramp for crisp readability at mobile preview sizes
    const val CHARS_STANDARD_16 = " .,:;-=+*ox#%@MW"
    const val CHARS_BLOCKS = " ░▒▓█"
    const val CHARS_NUMBERS = " 1723546908"
    const val CHARS_SYMBOLS = " .·:+x*#%@"
    const val CHARS_MATRIX = " ･ｰｦｱｳｴｵｶｷｸｹｺｻｼｽｾｿﾀﾁﾂﾃﾄﾅﾆﾇﾈﾉﾊﾋﾌﾍﾎﾏﾐﾑﾒﾓﾔﾕﾖﾗﾘﾙﾚﾛﾜﾝ"

    fun resolveCharacters(charset: AsciiCharset, customChars: String): List<Char> {
        val raw = when (charset) {
            AsciiCharset.STANDARD -> CHARS_STANDARD_16
            AsciiCharset.BLOCKS -> CHARS_BLOCKS
            AsciiCharset.NUMBERS -> CHARS_NUMBERS
            AsciiCharset.SYMBOLS -> CHARS_SYMBOLS
            AsciiCharset.MATRIX -> CHARS_MATRIX
            AsciiCharset.CUSTOM -> customChars
        }
        val cleaned = raw
            .filter { it != '\n' && it != '\r' && it != '\t' }
            .toList()
            .distinct()
            .take(MAX_GLYPHS)

        return if (cleaned.size < 2 || cleaned.all { it.isWhitespace() }) {
            CHARS_STANDARD_16.toList()
        } else {
            cleaned
        }
    }

    fun sortByInkDensity(
        chars: List<Char>,
        measureInk: (Char) -> Int,
    ): List<Char> {
        if (chars.size <= 1) return chars
        return chars.mapIndexed { idx, ch -> Triple(ch, measureInk(ch), idx) }
            .sortedWith(compareBy<Triple<Char, Int, Int>>({ it.second }, { it.third }))
            .map { it.first }
    }

    /**
     * Pure-JVM heuristic ink density estimator for unit tests and non-Android fallback.
     */
    fun estimateInkDensity(ch: Char): Int = when (ch) {
        ' ' -> 0
        '.', '\'', '`', '·', '･' -> 8
        ',', ':', ';', '-', 'ｰ' -> 18
        '_', '~', '^', '"' -> 24
        '+', '=', '!', 'i', 'l', '|', '/', '\\' -> 36
        '<', '>', '(', ')', '[', ']', '{', '}' -> 44
        '1', '7', '?', 't', 'f', 'r', 'x', 'c', 'v' -> 52
        '2', '3', '5', 'o', 's', 'z', 'u', 'n', 'a', 'e' -> 64
        '4', '6', '9', '0', '8', '*', 'k', 'h', 'p', 'd', 'b', 'q' -> 76
        '░' -> 30
        '▒' -> 58
        '▓' -> 82
        '█' -> 100
        '#', '%', '&', 'M', 'W', 'B', '@' -> 92
        else -> 50
    }

    /**
     * Returns normalized (uMin, vMin, uMax, vMax) UV rect inside the 8x8 atlas for [glyphIndex].
     */
    fun atlasUvRect(glyphIndex: Int): FloatArray {
        val clamped = glyphIndex.coerceIn(0, MAX_GLYPHS - 1)
        val col = clamped % GRID_DIM
        val row = clamped / GRID_DIM
        val step = 1f / GRID_DIM.toFloat()
        return floatArrayOf(col * step, row * step, (col + 1) * step, (row + 1) * step)
    }

    /**
     * Rasterizes up to 64 characters onto a 512x512 single-channel (R8) byte buffer.
     * When [charset] is [AsciiCharset.CUSTOM] and [autoSortCustom] is true, measures exact
     * inked pixel sums per glyph and sorts light -> dark automatically.
     */
    fun buildAtlas(
        charset: AsciiCharset,
        customChars: String,
        autoSortCustom: Boolean,
    ): GlyphAtlasData {
        val resolved = resolveCharacters(charset, customChars)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.MONOSPACE
            textSize = CELL_PX * 0.76f
            textAlign = Paint.Align.CENTER
        }
        val fm = paint.fontMetrics
        val baselineOffset = (CELL_PX - (fm.ascent + fm.descent)) * 0.5f

        val cellBitmap = Bitmap.createBitmap(CELL_PX, CELL_PX, Bitmap.Config.ALPHA_8)
        val cellCanvas = Canvas(cellBitmap)
        val cellBytes = ByteArray(CELL_PX * CELL_PX)

        fun rasterizeCell(ch: Char): Pair<ByteArray, Int> {
            cellBitmap.eraseColor(0)
            if (ch != ' ') {
                cellCanvas.drawText(ch.toString(), CELL_PX * 0.5f, baselineOffset, paint)
            }
            val buf = java.nio.ByteBuffer.wrap(cellBytes)
            buf.rewind()
            cellBitmap.copyPixelsToBuffer(buf)
            var inkSum = 0
            for (b in cellBytes) {
                inkSum += (b.toInt() and 0xFF)
            }
            return cellBytes.copyOf() to inkSum
        }

        val rasterized = resolved.map { ch ->
            val (pixels, ink) = rasterizeCell(ch)
            Triple(ch, pixels, ink)
        }

        val ordered = if (charset == AsciiCharset.CUSTOM && autoSortCustom) {
            rasterized.mapIndexed { idx, triple -> Pair(triple, idx) }
                .sortedWith(compareBy({ it.first.third }, { it.second }))
                .map { it.first }
        } else {
            rasterized
        }

        cellBitmap.recycle()

        val atlasPixels = ByteArray(ATLAS_SIZE * ATLAS_SIZE)
        ordered.forEachIndexed { idx, (_, cellPx, _) ->
            val col = idx % GRID_DIM
            val row = idx / GRID_DIM
            val baseX = col * CELL_PX
            val baseY = row * CELL_PX
            for (y in 0 until CELL_PX) {
                System.arraycopy(
                    cellPx,
                    y * CELL_PX,
                    atlasPixels,
                    (baseY + y) * ATLAS_SIZE + baseX,
                    CELL_PX,
                )
            }
        }

        return GlyphAtlasData(
            width = ATLAS_SIZE,
            height = ATLAS_SIZE,
            pixels = atlasPixels,
            glyphCount = ordered.size,
            orderedChars = ordered.map { it.first },
        )
    }
}
