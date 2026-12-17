#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform float uPixelResolution; // 140 .. 480
uniform float uColorBits;       // 3 .. 6 (5 = authentic 15-bit PS1 RGB555)
uniform float uDitherStrength;  // 0 .. 1
uniform float uFogDensity;      // 0 .. 1
uniform float uDesaturation;    // 0 .. 1

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 gUv) {
    if (uUseLocalSource == 0) return clamp(gUv, 0.0, 1.0);
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.0, 1.0);
}

float luma(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

float bayer4x4(vec2 p) {
    int x = int(mod(p.x, 4.0));
    int y = int(mod(p.y, 4.0));
    int idx = y * 4 + x;
    const float m[16] = float[16](
         0.0,  8.0,  2.0, 10.0,
        12.0,  4.0, 14.0,  6.0,
         3.0, 11.0,  1.0,  9.0,
        15.0,  7.0, 13.0,  5.0
    );
    return (m[idx] + 0.5) / 16.0 - 0.5;
}

void main() {
    vec3 origColor = texture(uSourceTex, globalToSourceUv(vGlobalUv)).rgb;
    float maskVal = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
    float effectMask = maskVal * clamp(uOpacity, 0.0, 1.0);

    if (effectMask <= 0.001) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    // Authentic PS1 downscaled virtual pixel grid
    float minDim = max(min(uResolution.x, uResolution.y), 1.0);
    vec2 aspect = uResolution / minDim;
    float targetRes = clamp(uPixelResolution, 120.0, 520.0);
    vec2 gridSize = floor(aspect * targetRes);
    vec2 pixelCell = floor(vGlobalUv * gridSize);
    vec2 snappedUv = clamp((pixelCell + 0.5) / gridSize, 0.0, 1.0);

    vec3 col = texture(uSourceTex, globalToSourceUv(snappedUv)).rgb;

    // Silent Hill / Signalis low-contrast desaturated eerie fog
    float desat = clamp(uDesaturation, 0.0, 1.0);
    float lum = luma(col);
    col = mix(col, vec3(lum), desat * 0.72);
    // Compress contrast slightly for lo-fi CRT/foggy atmosphere
    col = mix(col, (col - 0.5) * 0.84 + 0.48, clamp(uFogDensity, 0.0, 1.0) * 0.75);

    float fogAmt = clamp(uFogDensity, 0.0, 1.0);
    float fogFactor = clamp((0.35 + 0.65 * (1.0 - vGlobalUv.y)) * (0.45 + 0.55 * lum) * fogAmt * 0.78, 0.0, 0.85);
    vec3 fogColor = vec3(0.46, 0.49, 0.50);
    col = mix(col, fogColor, fogFactor);

    // 4x4 Bayer ordered dithering + 15-bit (RGB555) color quantization
    float bits = clamp(floor(uColorBits + 0.5), 3.0, 6.0);
    float levels = pow(2.0, bits) - 1.0;
    float dither = bayer4x4(pixelCell) * (clamp(uDitherStrength, 0.0, 1.0) / levels);
    vec3 quantized = floor(clamp(col + vec3(dither), 0.0, 1.0) * levels + 0.5) / levels;

    fragColor = vec4(mix(origColor, clamp(quantized, 0.0, 1.0), effectMask), 1.0);
}
