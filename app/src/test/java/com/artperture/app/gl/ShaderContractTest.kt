package com.artperture.app.gl

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ShaderContractTest {

    private fun rawDir(): File {
        val candidates = listOf(File("src/main/res/raw"), File("app/src/main/res/raw"))
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate res/raw from ${File(".").absolutePath}")
    }

    private fun readShader(fileName: String): String = File(rawDir(), fileName).readText()

    @Test
    fun vertexShaderDeclaresEs300AndTileVaryings() {
        val vert = readShader("fullscreen_quad_vert.glsl")
        assertTrue(vert.contains("#version 300 es"))
        assertTrue(vert.contains("uniform vec4 uTileUvRect"))
        assertTrue(vert.contains("uniform float uFlipY"))
        assertTrue(vert.contains("out vec2 vGlobalUv"))
        assertTrue(vert.contains("out vec2 vLocalUv"))
    }

    @Test
    fun allFragmentShadersDeclareCommonUniformContract() {
        val fragFiles = rawDir()
            .listFiles { f -> f.isFile && f.name.endsWith("_frag.glsl") }
            ?.map { it.name }
            .orEmpty()
        assertEquals(19, fragFiles.size)

        val requiredTokens = listOf(
            "#version 300 es",
            "uniform sampler2D uSourceTex",
            "uniform sampler2D uMaskTex",
            "uniform vec2 uResolution",
            "uniform vec4 uTileUvRect",
            "uniform float uOpacity",
            "uniform int uUseLocalSource",
            "in vec2 vGlobalUv",
            "in vec2 vLocalUv",
            "out vec4 fragColor",
        )
        for (file in fragFiles) {
            val src = readShader(file)
            for (token in requiredTokens) {
                assertTrue("$file missing contract token: $token", src.contains(token))
            }
        }
    }

    @Test
    fun vortexSwirlShaderDeclaresSwirlUniforms() {
        val swirl = readShader("vortex_swirl_frag.glsl")
        listOf(
            "uniform int uSwirlCount",
            "uniform vec4 uSwirls[MAX_SWIRLS]",
            "uniform float uRadiusScale",
            "uniform float uTwistScale",
        ).forEach { token ->
            assertTrue("vortex_swirl_frag.glsl missing: $token", swirl.contains(token))
        }
    }

    @Test
    fun constructivismAndCatalogShadersDeclareSpecificUniforms() {
        val checks = mapOf(
            "constructivism_frag.glsl" to listOf("uMode", "uColorMode", "uShapeScale", "uAngleRad", "uBeamIntensity", "uPosterGrain", "uFocalPoint"),
            "kuwahara_blur_frag.glsl" to listOf("uLocalTexelSize"),
            "kuwahara_filter_frag.glsl" to listOf("uTensorTex", "uBrushRadius", "uEccentricity", "uSharpness", "uFlowSwirl", "uPaintTexture"),
            "papercut_smooth_frag.glsl" to listOf("uSmoothness"),
            "papercut_shadowbox_frag.glsl" to listOf("uSmoothTex", "uLayerMapTex", "uHasLayerMap", "uPalette", "uFrameMode", "uLayerCount", "uShadowDepth", "uLayerSpacing", "uLightAngleRad", "uPaperGrain"),
            "cubism_frag.glsl" to listOf("uMode", "uPalette", "uFacetSize", "uFractureShift", "uAngleJitter", "uEdgeInk", "uPlaneShading", "uBrushTexture"),
            "cloth_warp_frag.glsl" to listOf("uMode", "uLayerOrder", "uPointCount", "uClothPoints", "uClothScales", "uPullStrength", "uClothRadius", "uFoldCount", "uFoldSheen", "uRefraction", "uRadialTwist"),
            "blocky_relief_frag.glsl" to listOf("uHeightMode", "uGridDensity", "uElevation", "uShadowDepth", "uBevelStrength", "uHeightJitter", "uLightAngleRad", "uSeed"),
            "manga_frag.glsl" to listOf("uColorMode", "uInkWeight", "uScreentoneDensity", "uShadowDepth", "uSpeedLines", "uFocusPoint"),
            "mask_overlay_frag.glsl" to listOf("uOverlayColor", "uOverlayAlpha"),
            "fauvism_planes_frag.glsl" to listOf("uSimplification", "uBrushScale"),
            "fauvism_frag.glsl" to listOf("uPlanesTex", "uBrushScale", "uContourStrength", "uCanvasTexture", "uColorWildness", "uHueShiftRad"),
            "pointillism_frag.glsl" to listOf("uDotSize", "uDensity", "uColorSeparation", "uCanvasTooth"),
            "shattered_glass_frag.glsl" to listOf("uMode", "uShardDensity", "uShiftStrength", "uCrackHighlight", "uFragmentVariation", "uDepthRefraction", "uSeed", "uImpactPoint"),
            "stained_glass_frag.glsl" to listOf("uCellSize", "uGroutWidth", "uGlassLuminance", "uJitter"),
            "lut_grade_frag.glsl" to listOf("sampler3D uLutTex", "uLutSize", "uIntensity"),
        )
        checks.forEach { (file, uniforms) ->
            val src = readShader(file)
            uniforms.forEach { u ->
                assertTrue("$file missing uniform $u", src.contains(u))
            }
        }
    }
}
