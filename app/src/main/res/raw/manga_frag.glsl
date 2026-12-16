#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform int uColorMode;          // 0 = CLASSIC_BW, 1 = COLOR_MANGA, 2 = WARM_PRINT
uniform float uInkWeight;        // 0.0 .. 1.0
uniform float uScreentoneDensity;// 0.0 .. 1.0
uniform float uShadowDepth;      // 0.0 .. 1.0
uniform float uSpeedLines;       // 0.0 .. 1.0
uniform vec2 uFocusPoint;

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

float hash11(float p) {
    p = fract(p * 0.1031);
    p *= p + 33.33;
    p *= p + p;
    return fract(p);
}

float sobelMag(vec2 gUv, vec2 stepUv) {
    float tl = luma(texture(uSourceTex, globalToSourceUv(gUv + vec2(-stepUv.x, -stepUv.y))).rgb);
    float tc = luma(texture(uSourceTex, globalToSourceUv(gUv + vec2(0.0, -stepUv.y))).rgb);
    float tr = luma(texture(uSourceTex, globalToSourceUv(gUv + vec2(stepUv.x, -stepUv.y))).rgb);
    float ml = luma(texture(uSourceTex, globalToSourceUv(gUv + vec2(-stepUv.x, 0.0))).rgb);
    float mr = luma(texture(uSourceTex, globalToSourceUv(gUv + vec2(stepUv.x, 0.0))).rgb);
    float bl = luma(texture(uSourceTex, globalToSourceUv(gUv + vec2(-stepUv.x, stepUv.y))).rgb);
    float bc = luma(texture(uSourceTex, globalToSourceUv(gUv + vec2(0.0, stepUv.y))).rgb);
    float br = luma(texture(uSourceTex, globalToSourceUv(gUv + vec2(stepUv.x, stepUv.y))).rgb);

    float gx = -tl - 2.0 * ml - bl + tr + 2.0 * mr + br;
    float gy = -tl - 2.0 * tc - tr + bl + 2.0 * bc + br;
    return length(vec2(gx, gy));
}

void main() {
    vec3 origColor = texture(uSourceTex, globalToSourceUv(vGlobalUv)).rgb;
    float maskVal = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
    float effectMask = maskVal * clamp(uOpacity, 0.0, 1.0);

    if (effectMask <= 0.001) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    float minDim = max(min(uResolution.x, uResolution.y), 1.0);
    vec2 aspectScale = uResolution / minDim;
    vec2 texel = (max(minDim / 950.0, 0.75)) / max(uResolution, vec2(1.0));

    // Multi-scale G-Pen Sobel + DoG ink contour extraction
    float gFine = sobelMag(vGlobalUv, texel);
    float gBroad = sobelMag(vGlobalUv, texel * 2.2);
    float lum = luma(origColor);

    float blurLum = (
        luma(texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(-texel.x * 2.5, 0.0))).rgb) +
        luma(texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(texel.x * 2.5, 0.0))).rgb) +
        luma(texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(0.0, -texel.y * 2.5))).rgb) +
        luma(texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(0.0, texel.y * 2.5))).rgb)
    ) * 0.25;
    float dogContour = max(0.0, blurLum - lum) * 3.8;

    float inkThreshold = mix(0.62, 0.16, clamp(uInkWeight, 0.0, 1.0));
    float rawEdge = max(gFine * 0.85, gBroad * 0.72) + dogContour * 0.55;
    float gPenInk = smoothstep(inkThreshold, inkThreshold + 0.16, rawEdge);

    // 45-degree rotated Ben-Day halftone screentone dot matrix in normalized print coords
    float toneScale = mix(85.0, 175.0, clamp(uScreentoneDensity, 0.0, 1.0));
    vec2 pTone = vGlobalUv * aspectScale * toneScale;
    float c45 = 0.70710678;
    vec2 rotTone = vec2(pTone.x * c45 - pTone.y * c45, pTone.x * c45 + pTone.y * c45);
    vec2 dotGrid = fract(rotTone) - 0.5;
    float dotDist = length(dotGrid);

    // Diagonal cross-hatching strokes for dark mid-shadow transitions
    float hatchFreq = toneScale * 1.45;
    float hatchCoord1 = (vGlobalUv.x * aspectScale.x + vGlobalUv.y * aspectScale.y) * hatchFreq;
    float hatchCoord2 = (vGlobalUv.x * aspectScale.x - vGlobalUv.y * aspectScale.y) * hatchFreq;
    float hatch1 = smoothstep(0.62, 0.88, abs(fract(hatchCoord1) - 0.5) * 2.0);
    float hatch2 = smoothstep(0.66, 0.90, abs(fract(hatchCoord2) - 0.5) * 2.0);

    // Optional radial Shonen action speedlines outside focal clear zone
    float speedInk = 0.0;
    float spdAmt = clamp(uSpeedLines, 0.0, 1.0);
    if (spdAmt > 0.001) {
        vec2 deltaF = (vGlobalUv - uFocusPoint) * aspectScale;
        float rF = length(deltaF);
        float ang = (abs(deltaF.x) + abs(deltaF.y) > 1e-6) ? atan(deltaF.y, deltaF.x) : 0.0;
        float angBins = 364.0;
        float angCoord = fract(ang / 6.2831853 + 1.0) * angBins;
        float sectorId = floor(angCoord);
        float sectorPhase = fract(angCoord) - 0.5;
        float rNoise = hash11(sectorId);
        float rNoise2 = hash11(sectorId * 1.7 + 9.2);
        float innerSafe = mix(0.42, 0.16, spdAmt) + rNoise * 0.18;
        float lineMask = 1.0 - smoothstep(0.08 + rNoise2 * 0.16, 0.36, abs(sectorPhase));
        float radialFade = smoothstep(innerSafe, innerSafe + 0.20, rF);
        speedInk = lineMask * radialFade * step(0.45 - spdAmt * 0.32, rNoise2) * spdAmt;
    }

    // Quantize tones into solid sumi ink shadow, hatched/halftone midtones, and crisp highlights
    float shadowCut = mix(0.14, 0.38, clamp(uShadowDepth, 0.0, 1.0));
    float hatchCut = shadowCut + 0.16;
    float toneCut = 0.78;

    float sumiFill = 1.0 - smoothstep(shadowCut - 0.03, shadowCut + 0.03, lum);
    float hatchBand = (1.0 - smoothstep(shadowCut, hatchCut, lum)) * (1.0 - sumiFill);
    float midtoneBand = (1.0 - smoothstep(toneCut - 0.05, toneCut + 0.04, lum));

    float dotRadius = mix(0.06, 0.44, clamp((toneCut - lum) / max(toneCut - shadowCut, 0.1), 0.0, 1.0));
    float screentoneDot = (1.0 - smoothstep(dotRadius - 0.08, dotRadius + 0.08, dotDist)) * midtoneBand;

    float toneInk = clamp(max(sumiFill, max(hatchBand * max(hatch1, hatch2 * 0.6), screentoneDot * 0.85)), 0.0, 1.0);
    float totalInk = clamp(max(max(gPenInk, speedInk), toneInk), 0.0, 1.0);

    vec3 outCol;
    if (uColorMode == 1) {
        // COLOR_MANGA: Preserve original colors under G-Pen ink lines and subtle screentone shading
        vec3 baseCol = clamp(origColor * 1.06, 0.0, 1.0);
        float colorToneShade = clamp(screentoneDot * 0.24 + hatchBand * max(hatch1, hatch2 * 0.5) * 0.32 + sumiFill * 0.42, 0.0, 0.75);
        outCol = mix(baseCol, baseCol * (1.0 - colorToneShade), 0.85);
        outCol = mix(outCol, vec3(0.06, 0.06, 0.07), clamp(max(gPenInk, speedInk), 0.0, 1.0));
    } else {
        vec3 paperCol = (uColorMode == 2) ? vec3(0.95, 0.90, 0.80) : vec3(0.96, 0.96, 0.94);
        vec3 inkCol = (uColorMode == 2) ? vec3(0.09, 0.08, 0.07) : vec3(0.05, 0.05, 0.06);
        outCol = mix(paperCol, inkCol, totalInk);
    }

    fragColor = vec4(mix(origColor, clamp(outCol, 0.0, 1.0), effectMask), 1.0);
}
