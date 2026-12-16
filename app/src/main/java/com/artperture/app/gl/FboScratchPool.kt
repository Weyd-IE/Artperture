package com.artperture.app.gl

import android.opengl.GLES30

/**
 * Reusable pool of tile/viewport FBO render targets so multi-pass or stacked filters
 * avoid allocating/deleting GPU textures on every frame or export tile.
 */
class FboScratchPool {
    data class FboTarget(
        val fboId: Int,
        val textureId: Int,
        val width: Int,
        val height: Int,
        val internalFormat: Int,
        val requestedFormat: Int = internalFormat,
    )

    private val targets = mutableListOf<FboTarget>()

    fun acquire(
        slotIndex: Int,
        width: Int,
        height: Int,
        internalFormat: Int = GLES30.GL_RGBA8,
    ): FboTarget {
        val existing = targets.getOrNull(slotIndex)
        if (existing != null &&
            existing.width == width &&
            existing.height == height &&
            existing.requestedFormat == internalFormat
        ) {
            return existing
        }

        if (existing != null) {
            deleteTarget(existing)
        }

        val created = createTargetWithFallback(width, height, internalFormat)
        if (slotIndex < targets.size) {
            targets[slotIndex] = created
        } else {
            while (targets.size < slotIndex) {
                targets.add(createTarget(1, 1, internalFormat))
            }
            targets.add(created)
        }
        return created
    }

    fun release() {
        targets.forEach(::deleteTarget)
        targets.clear()
    }

    private fun createTargetWithFallback(width: Int, height: Int, requestedFormat: Int): FboTarget {
        val primary = tryCreateTarget(width, height, requestedFormat, requestedFormat)
        if (primary != null) return primary

        if (requestedFormat == GLES30.GL_RGBA16F) {
            val fallback = tryCreateTarget(width, height, GLES30.GL_RGBA8, requestedFormat)
            if (fallback != null) return fallback
        }
        error("Incomplete FBO ($width x $height) for format 0x${requestedFormat.toString(16)}")
    }

    private fun tryCreateTarget(
        width: Int,
        height: Int,
        internalFormat: Int,
        requestedFormat: Int,
    ): FboTarget? {
        val texIds = IntArray(1)
        val fboIds = IntArray(1)
        GLES30.glGenTextures(1, texIds, 0)
        GLES30.glGenFramebuffers(1, fboIds, 0)

        val texId = texIds[0]
        val fboId = fboIds[0]
        val type = if (internalFormat == GLES30.GL_RGBA16F) GLES30.GL_HALF_FLOAT else GLES30.GL_UNSIGNED_BYTE

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D,
            0,
            internalFormat,
            width,
            height,
            0,
            GLES30.GL_RGBA,
            type,
            null,
        )

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
        GLES30.glFramebufferTexture2D(
            GLES30.GL_FRAMEBUFFER,
            GLES30.GL_COLOR_ATTACHMENT0,
            GLES30.GL_TEXTURE_2D,
            texId,
            0,
        )
        val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)

        val target = FboTarget(fboId, texId, width, height, internalFormat, requestedFormat)
        if (status != GLES30.GL_FRAMEBUFFER_COMPLETE) {
            deleteTarget(target)
            return null
        }
        return target
    }

    private fun createTarget(width: Int, height: Int, internalFormat: Int): FboTarget =
        createTargetWithFallback(width, height, internalFormat)

    private fun deleteTarget(target: FboTarget) {
        if (target.fboId != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(target.fboId), 0)
        if (target.textureId != 0) GLES30.glDeleteTextures(1, intArrayOf(target.textureId), 0)
    }
}
