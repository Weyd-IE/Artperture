package com.artperture.app.gl

import android.content.Context
import android.opengl.GLES30
import com.artperture.app.R
import com.artperture.app.domain.InteractiveTilesLogic
import com.artperture.app.model.CelAnime90sConfig
import com.artperture.app.model.EffectConfig
import com.artperture.app.model.InteractiveTilesConfig
import com.artperture.app.model.MangaColorMode
import com.artperture.app.model.MangaConfig
import com.artperture.app.model.Ps1RetroConfig
import com.artperture.app.model.SpiderVerseConfig
import com.artperture.app.model.StainedGlassConfig
import com.artperture.app.model.TileCellState
import com.artperture.app.model.TileFilterKind
import com.artperture.app.model.TileTreatment
import java.nio.ByteBuffer
import java.nio.ByteOrder

class InteractiveTilesPass(
    context: Context,
    private val registry: EffectRegistry,
) : RenderPass<InteractiveTilesConfig> {

    private val program = ShaderProgram(
        vertexSource = GlTextureUtils.readRawShader(context, R.raw.fullscreen_quad_vert),
        fragmentSource = GlTextureUtils.readRawShader(context, R.raw.interactive_tiles_frag),
    )

    private var metaTexId: Int = 0
    private var colorTexId: Int = 0
    private var whiteMaskTexId: Int = 0
    private var cachedCols: Int = 0
    private var cachedRows: Int = 0
    private var cachedTilesRef: Map<String, TileCellState>? = null
    private var cachedSlotList: List<TileFilterKind> = emptyList()

    override fun requiredHaloPx(
        config: InteractiveTilesConfig,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int {
        if (!config.enabled || config.opacity <= 0.001f) return 0
        val slots = InteractiveTilesLogic.activeExternalFilterSlots(config)
        var maxHalo = 8
        for (kind in slots) {
            val presetCfg = externalConfigFor(kind) ?: continue
            val h = requiredHaloForExternal(presetCfg, fullWidth, fullHeight, isFirstPass)
            if (h > maxHalo) maxHalo = h
        }
        return maxHalo.coerceIn(0, 96)
    }

    override fun render(context: PassContext, config: InteractiveTilesConfig) {
        val (cols, rows) = InteractiveTilesLogic.effectiveGridDims(config, context.fullWidth, context.fullHeight)
        val activeSlots = InteractiveTilesLogic.activeExternalFilterSlots(config)

        if (cols != cachedCols ||
            rows != cachedRows ||
            config.tiles !== cachedTilesRef ||
            activeSlots != cachedSlotList ||
            metaTexId == 0 ||
            colorTexId == 0
        ) {
            uploadTileGridTextures(cols, rows, config.tiles, activeSlots)
            cachedCols = cols
            cachedRows = rows
            cachedTilesRef = config.tiles
            cachedSlotList = activeSlots
        }

        // Render up to 3 active Tier-2 Artperture filters once into FboScratchPool slots 6..8
        val slotTexIds = intArrayOf(context.sourceTexId, context.sourceTexId, context.sourceTexId)
        if (config.enabled && config.opacity > 0.001f && activeSlots.isNotEmpty()) {
            if (whiteMaskTexId == 0) {
                whiteMaskTexId = GlTextureUtils.createWhiteFallbackTexture()
            }
            val w = context.viewportWidth.coerceAtLeast(1)
            val h = context.viewportHeight.coerceAtLeast(1)
            activeSlots.forEachIndexed { idx, kind ->
                if (idx >= InteractiveTilesLogic.MAX_EXTERNAL_SLOTS) return@forEachIndexed
                val presetCfg = externalConfigFor(kind) ?: return@forEachIndexed
                val fboTarget = context.scratchPool.acquire(SLOT_EXT_BASE + idx, w, h, GLES30.GL_RGBA8)
                val slotCtx = context.copy(
                    maskTexId = whiteMaskTexId,
                    targetFboId = fboTarget.fboId,
                    viewportX = 0,
                    viewportY = 0,
                    viewportWidth = w,
                    viewportHeight = h,
                    flipY = -1f,
                )
                renderExternal(slotCtx, presetCfg)
                slotTexIds[idx] = fboTarget.textureId
            }
        }

        // Final single-pass compositor
        context.bindCommonUniforms(program, if (config.enabled) config.opacity else 0f)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, metaTexId)
        program.setInt("uTileMetaTex", 2)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE3)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, colorTexId)
        program.setInt("uTileColorTex", 3)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE4)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, slotTexIds[0])
        program.setInt("uSlotTex0", 4)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE5)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, slotTexIds[1])
        program.setInt("uSlotTex1", 5)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE6)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, slotTexIds[2])
        program.setInt("uSlotTex2", 6)

        program.setVec2("uGridDims", cols.toFloat(), rows.toFloat())
        program.setFloat("uGutterWidth", config.gutterWidth.coerceIn(0f, 0.08f))
        program.setInt("uShowBorders", if (config.showBorders) 1 else 0)
        val bc = config.borderColorArgb
        program.setVec3(
            "uBorderColor",
            ((bc ushr 16) and 0xFFL).toFloat() / 255f,
            ((bc ushr 8) and 0xFFL).toFloat() / 255f,
            (bc and 0xFFL).toFloat() / 255f,
        )
        context.bindTargetAndDraw()
    }

    private fun uploadTileGridTextures(
        cols: Int,
        rows: Int,
        tiles: Map<String, TileCellState>,
        activeSlots: List<TileFilterKind>,
    ) {
        val count = cols * rows
        val metaBytes = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder())
        val colorBytes = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder())

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val cell = tiles[InteractiveTilesLogic.tileKey(c, r)]
                if (cell == null || cell.treatment == TileTreatment.ORIGINAL) {
                    metaBytes.put(0)
                    metaBytes.put(0)
                    metaBytes.put(255.toByte())
                    metaBytes.put(0)
                    colorBytes.put(255.toByte())
                    colorBytes.put(255.toByte())
                    colorBytes.put(255.toByte())
                    colorBytes.put(255.toByte())
                } else {
                    val treatByte = when (cell.treatment) {
                        TileTreatment.ORIGINAL -> 0
                        TileTreatment.FLAT_COLOR -> 85
                        TileTreatment.FILTER -> 170
                    }
                    val extSlotIdx = if (cell.treatment == TileTreatment.FILTER && cell.filterKind.isExternalTier2) {
                        val idx = activeSlots.indexOf(cell.filterKind)
                        if (idx >= 0) idx + 1 else 0
                    } else {
                        0
                    }
                    val strengthByte = (cell.filterStrength.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)
                    metaBytes.put(treatByte.toByte())
                    metaBytes.put(cell.filterKind.ordinal.coerceIn(0, 255).toByte())
                    metaBytes.put(strengthByte.toByte())
                    metaBytes.put(extSlotIdx.toByte())

                    val argb = cell.flatColorArgb
                    colorBytes.put(((argb ushr 16) and 0xFFL).toByte())
                    colorBytes.put(((argb ushr 8) and 0xFFL).toByte())
                    colorBytes.put((argb and 0xFFL).toByte())
                    colorBytes.put(255.toByte())
                }
            }
        }
        metaBytes.position(0)
        colorBytes.position(0)

        metaTexId = uploadRgbaNearestTexture(metaTexId, cols, rows, metaBytes)
        colorTexId = uploadRgbaNearestTexture(colorTexId, cols, rows, colorBytes)
    }

    private fun uploadRgbaNearestTexture(existingId: Int, width: Int, height: Int, data: ByteBuffer): Int {
        val texId = if (existingId != 0) {
            existingId
        } else {
            val ids = IntArray(1)
            GLES30.glGenTextures(1, ids, 0)
            ids[0]
        }
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 1)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D,
            0,
            GLES30.GL_RGBA8,
            width,
            height,
            0,
            GLES30.GL_RGBA,
            GLES30.GL_UNSIGNED_BYTE,
            data,
        )
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        return texId
    }

    private fun externalConfigFor(kind: TileFilterKind): EffectConfig? = when (kind) {
        TileFilterKind.MANGA_PRESET -> MangaConfig(colorMode = MangaColorMode.CLASSIC_BW, inkWeight = 0.65f, screentoneDensity = 0.55f)
        TileFilterKind.PS1_PRESET -> Ps1RetroConfig(pixelResolution = 220f, ditherStrength = 0.75f, fogDensity = 0.35f)
        TileFilterKind.CEL_ANIME_PRESET -> CelAnime90sConfig(celBands = 5f, halationGlow = 0.55f)
        TileFilterKind.SPIDERVERSE_PRESET -> SpiderVerseConfig(cmykOffset = 0.55f, benDayScale = 0.60f)
        TileFilterKind.STAINED_GLASS_PRESET -> StainedGlassConfig(cellSize = 0.045f, groutWidth = 0.08f)
        else -> null
    }

    private fun <T : EffectConfig> renderExternal(ctx: PassContext, config: T) {
        registry.passFor(config).render(ctx, config)
    }

    private fun <T : EffectConfig> requiredHaloForExternal(
        config: T,
        fullWidth: Int,
        fullHeight: Int,
        isFirstPass: Boolean,
    ): Int = registry.passFor(config).requiredHaloPx(config, fullWidth, fullHeight, isFirstPass)

    override fun release() {
        GlTextureUtils.deleteTexture(metaTexId)
        metaTexId = 0
        GlTextureUtils.deleteTexture(colorTexId)
        colorTexId = 0
        GlTextureUtils.deleteTexture(whiteMaskTexId)
        whiteMaskTexId = 0
        cachedTilesRef = null
        cachedSlotList = emptyList()
        program.release()
    }

    companion object {
        private const val SLOT_EXT_BASE = 6
    }
}
