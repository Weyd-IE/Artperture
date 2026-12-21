#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform sampler2D uGlyphAtlasTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform int uGlyphCount;
uniform float uGridCols;
uniform float uCharSpacing;
uniform float uContrast;
uniform float uBrightnessBias;
uniform float uVariation;
uniform int uInvertRamp;
uniform int uColorMode;      // 0 = ORIGINAL_COLOR, 1 = MONO_GREEN, 2 = PAPER_INK, 3 = CUSTOM_TINT
uniform vec3 uGlyphColor;
uniform vec3 uBgColor;
uniform float uBgPhotoMix;

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 gUv) {
    if (uUseLocalSource == 0) return clamp(gUv, 0.001, 0.999);
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.001, 0.999);
}

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

void main() {
    vec3 origColor = texture(uSourceTex, globalToSourceUv(vGlobalUv)).rgb;
    float maskVal = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
    float effectMask = maskVal * clamp(uOpacity, 0.0, 1.0);

    if (effectMask <= 0.001) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    // Aspect-corrected monospace grid (characters are taller than wide: ~0.62 aspect)
    float cols = clamp(uGridCols, 16.0, 160.0);
    float rows = max(floor(cols * (uResolution.y / max(uResolution.x, 1.0)) * 0.62 + 0.5), 4.0);
    vec2 gridDims = vec2(cols, rows);

    vec2 cellPos = vGlobalUv * gridDims;
    vec2 cellIdx = floor(cellPos);
    vec2 cellUv = fract(cellPos);

    // 4-tap sub-cell average to eliminate moire and preserve clean facial/edge structure
    vec2 cellSizeUv = 1.0 / gridDims;
    vec2 cellOrigin = cellIdx * cellSizeUv;
    vec3 c0 = texture(uSourceTex, globalToSourceUv(cellOrigin + cellSizeUv * vec2(0.25, 0.25))).rgb;
    vec3 c1 = texture(uSourceTex, globalToSourceUv(cellOrigin + cellSizeUv * vec2(0.75, 0.25))).rgb;
    vec3 c2 = texture(uSourceTex, globalToSourceUv(cellOrigin + cellSizeUv * vec2(0.25, 0.75))).rgb;
    vec3 c3 = texture(uSourceTex, globalToSourceUv(cellOrigin + cellSizeUv * vec2(0.75, 0.75))).rgb;
    vec3 cellColor = (c0 + c1 + c2 + c3) * 0.25;

    float luma = dot(cellColor, vec3(0.299, 0.587, 0.114));
    float mapped = clamp((luma - 0.5) * clamp(uContrast, 0.4, 2.5) + 0.5 + uBrightnessBias, 0.0, 1.0);

    // Paper Ink mode auto-inverts brightness ramp so dark image areas get dense dark ink
    bool invert = (uInvertRamp == 1) != (uColorMode == 2);
    if (invert) {
        mapped = 1.0 - mapped;
    }

    // Optional subtle adjacent-glyph variation
    if (uVariation > 0.001) {
        float jitter = (hash12(cellIdx) - 0.5) * clamp(uVariation, 0.0, 0.5);
        mapped = clamp(mapped + jitter, 0.0, 1.0);
    }

    int count = max(uGlyphCount, 2);
    int gIdx = int(floor(mapped * float(count - 1) + 0.5));
    gIdx = clamp(gIdx, 0, count - 1);

    // Scale glyph inside cell via uCharSpacing without bleeding across 8x8 atlas borders
    float spacing = clamp(uCharSpacing, 0.45, 1.25);
    vec2 innerUv = (cellUv - 0.5) / spacing + 0.5;
    float glyphAlpha = 0.0;
    if (innerUv.x >= 0.0 && innerUv.x <= 1.0 && innerUv.y >= 0.0 && innerUv.y <= 1.0) {
        float col = float(gIdx % 8);
        float row = float(gIdx / 8);
        vec2 paddedInner = mix(vec2(0.03), vec2(0.97), innerUv);
        vec2 atlasUv = (vec2(col, row) + paddedInner) / 8.0;
        glyphAlpha = texture(uGlyphAtlasTex, atlasUv).r;
    }

    vec3 fgCol;
    vec3 bgCol;
    float bgMix = clamp(uBgPhotoMix, 0.0, 0.75);

    if (uColorMode == 0) {
        // ORIGINAL_COLOR: preserve original photo colors on glyphs over dark / subtle photo-tinted bg
        fgCol = clamp(cellColor * 1.12, 0.0, 1.0);
        bgCol = mix(uBgColor, cellColor * 0.45, max(bgMix, 0.08));
    } else if (uColorMode == 1) {
        // MONO_GREEN: classic Matrix phosphor green
        vec3 matrixGreen = vec3(0.13, 0.92, 0.36);
        fgCol = matrixGreen * (0.45 + 0.70 * mapped);
        bgCol = mix(vec3(0.02, 0.04, 0.03), cellColor * 0.25, bgMix);
    } else if (uColorMode == 2) {
        // PAPER_INK: dark ink characters on warm paper
        fgCol = vec3(0.08, 0.08, 0.10);
        bgCol = mix(vec3(0.95, 0.94, 0.90), cellColor, bgMix * 0.5);
    } else {
        // CUSTOM_TINT: user-chosen glyph + background colors
        fgCol = uGlyphColor * (0.40 + 0.75 * luma);
        bgCol = mix(uBgColor, cellColor * 0.35, bgMix);
    }

    vec3 asciiCol = mix(bgCol, fgCol, clamp(glyphAlpha, 0.0, 1.0));
    fragColor = vec4(mix(origColor, clamp(asciiCol, 0.0, 1.0), effectMask), 1.0);
}
