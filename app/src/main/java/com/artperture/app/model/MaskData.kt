package com.artperture.app.model

/**
 * Feathered grayscale alpha mask (0..255 per pixel) uploaded as GL_R8 to `uMaskTex`.
 */
data class MaskData(
    val width: Int,
    val height: Int,
    val alpha: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MaskData) return false
        return width == other.width && height == other.height && alpha.contentEquals(other.alpha)
    }

    override fun hashCode(): Int {
        var result = width
        result = 31 * result + height
        result = 31 * result + alpha.contentHashCode()
        return result
    }
}
