#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform float uInkWeight;         // 0 .. 1
uniform float uColorBands;        // 3 .. 8
uniform float uHatchShadows;      // 0 .. 1
uniform float uSaturationPreserve;// 0 .. 1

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

void main() {
    vec3 origColor = texture(uSourceTex, globalToSourceUv(vGlobalUv)).rgb;
    float maskVal = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
    float effectMask = maskVal * clamp(uOpacity, 0.0, 1.0);

    if (effectMask <= 0.001) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    vec2 texel = (1.0 + clamp(uInkWeight, 0.0, 1.0) * 1.4) / max(uResolution, vec2(1.0));
    vec3 tl = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(-texel.x, -texel.y))).rgb;
    vec3 t  = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(0.0,      -texel.y))).rgb;
    vec3 tr = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(texel.x,  -texel.y))).rgb;
    vec3 l  = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(-texel.x, 0.0))).rgb;
    vec3 r  = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(texel.x,  0.0))).rgb;
    vec3 bl = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(-texel.x, texel.y))).rgb;
    vec3 b  = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(0.0,      texel.y))).rgb;
    vec3 br = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(texel.x,  texel.y))).rgb;

    // Color-aware Sobel edge magnitude (catches chroma borders like Borderlands / Jet Set Radio)
    vec3 gx = -tl - 2.0 * l - bl + tr + 2.0 * r + br;
    vec3 gy = -tl - 2.0 * t - tr + bl + 2.0 * b + br;
    float edgeMag = max(length(vec2(luma(gx), luma(gy))), length(gx) * 0.45 + length(gy) * 0.45);

    // Quantized flat cel-shaded color bands
    vec3 smoothCol = (origColor * 2.0 + t + b + l + r) / 6.0;
    float lum = luma(smoothCol);
    float bands = clamp(floor(uColorBands + 0.5), 3.0, 8.0);
    float qLum = floor(lum * bands + 0.5) / bands;
    vec3 celCol = smoothCol * (qLum / max(lum, 0.03));

    // Optional crisp graphic vibrancy while keeping original hues intact
    float satBoost = mix(1.0, 1.22, clamp(uSaturationPreserve, 0.0, 1.0));
    celCol = mix(vec3(luma(celCol)), celCol, satBoost);
    celCol = clamp(celCol, 0.0, 1.0);

    // Diagonal comic cross-hatching mapped to deep shadows
    vec2 px = vGlobalUv * uResolution;
    float hatchAmt = clamp(uHatchShadows, 0.0, 1.0);
    float diagA = smoothstep(0.62, 0.88, sin((px.x + px.y) * 0.52));
    float diagB = smoothstep(0.68, 0.92, sin((px.x - px.y) * 0.52));
    float shadow1 = (1.0 - smoothstep(0.24, 0.44, lum)) * hatchAmt;
    float shadow2 = (1.0 - smoothstep(0.10, 0.24, lum)) * hatchAmt;
    float hatchMask = clamp(diagA * shadow1 * 0.85 + diagB * shadow2 * 0.92, 0.0, 1.0);

    // Crisp black ink outlines
    float inkW = clamp(uInkWeight, 0.0, 1.0);
    float inkLine = smoothstep(mix(0.45, 0.18, inkW), mix(0.68, 0.36, inkW), edgeMag);
    float totalInk = clamp(max(inkLine, hatchMask * 0.82), 0.0, 1.0);

    vec3 finalCol = mix(celCol, vec3(0.03, 0.03, 0.04), totalInk);
    fragColor = vec4(mix(origColor, clamp(finalCol, 0.0, 1.0), effectMask), 1.0);
}
