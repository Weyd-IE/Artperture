#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform float uCelBands;     // 3 .. 8
uniform float uInkSoftness;  // 0 .. 1
uniform float uHalationGlow; // 0 .. 1
uniform float uFilmGrain;    // 0 .. 1
uniform float uChromaFringe; // 0 .. 1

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

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

void main() {
    vec3 origColor = texture(uSourceTex, globalToSourceUv(vGlobalUv)).rgb;
    float maskVal = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
    float effectMask = maskVal * clamp(uOpacity, 0.0, 1.0);

    if (effectMask <= 0.001) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    vec2 texel = 1.0 / max(uResolution, vec2(1.0));
    float fringe = clamp(uChromaFringe, 0.0, 1.0) * 1.8;

    // Subtle 35mm optical softness + analog chromatic edge fringing
    vec3 cR = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(texel.x * fringe, 0.0))).rgb;
    vec3 cB = texture(uSourceTex, globalToSourceUv(vGlobalUv - vec2(texel.x * fringe, 0.0))).rgb;
    vec3 baseSample = vec3(cR.r, origColor.g, cB.b);

    // Soft bilateral-like cel smoothing + 90s hand-painted cel color quantization
    vec3 cL = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(-texel.x * 2.0, 0.0))).rgb;
    vec3 cRi = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(texel.x * 2.0, 0.0))).rgb;
    vec3 cU = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(0.0, -texel.y * 2.0))).rgb;
    vec3 cD = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(0.0, texel.y * 2.0))).rgb;
    vec3 smoothCol = (baseSample * 2.0 + cL + cRi + cU + cD) / 6.0;

    float lum = luma(smoothCol);
    float bands = clamp(uCelBands, 3.0, 8.0);
    float qLum = floor(lum * bands + 0.5) / bands;
    float softCelLum = mix(lum, qLum, 0.72);
    vec3 celCol = clamp(smoothCol * (softCelLum / max(lum, 0.03)), 0.0, 1.0);

    // Warm hand-inked 90s cel linework (dark charcoal-sepia rather than harsh digital black)
    float gx = luma(cRi) - luma(cL);
    float gy = luma(cD) - luma(cU);
    float edge = length(vec2(gx, gy));
    float inkMask = smoothstep(0.14, 0.34, edge) * (0.45 + 0.50 * clamp(uInkSoftness, 0.0, 1.0));
    vec3 inkCol = vec3(0.11, 0.08, 0.09);
    celCol = mix(celCol, inkCol, inkMask);

    // 35mm film halation: warm glowing bloom bleeding from bright highlights
    float haloAmt = clamp(uHalationGlow, 0.0, 1.0);
    if (haloAmt > 0.01) {
        vec3 bloomSum = vec3(0.0);
        float r1 = 4.5;
        float r2 = 8.5;
        vec2 dirs[8];
        dirs[0] = vec2(1.0, 0.0);
        dirs[1] = vec2(-1.0, 0.0);
        dirs[2] = vec2(0.0, 1.0);
        dirs[3] = vec2(0.0, -1.0);
        dirs[4] = vec2(0.707, 0.707);
        dirs[5] = vec2(-0.707, 0.707);
        dirs[6] = vec2(0.707, -0.707);
        dirs[7] = vec2(-0.707, -0.707);
        for (int i = 0; i < 8; ++i) {
            vec3 s1 = texture(uSourceTex, globalToSourceUv(vGlobalUv + dirs[i] * texel * r1)).rgb;
            vec3 s2 = texture(uSourceTex, globalToSourceUv(vGlobalUv + dirs[i] * texel * r2)).rgb;
            bloomSum += max(s1 - vec3(0.62), vec3(0.0)) * 0.65 + max(s2 - vec3(0.65), vec3(0.0)) * 0.35;
        }
        vec3 halation = (bloomSum / 8.0) * vec3(1.15, 0.92, 0.78) * haloAmt * 1.45;
        celCol = clamp(celCol + halation, 0.0, 1.0);
    }

    // Subtle organic 35mm film grain & gentle lifted shadows
    float grainAmt = clamp(uFilmGrain, 0.0, 1.0);
    float n = (hash21(floor(vGlobalUv * uResolution * 0.75)) - 0.5) * 0.11 * grainAmt;
    celCol = clamp(celCol * 0.96 + vec3(0.025, 0.020, 0.028) + vec3(n), 0.0, 1.0);

    fragColor = vec4(mix(origColor, celCol, effectMask), 1.0);
}
