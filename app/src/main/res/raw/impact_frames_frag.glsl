#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform int uStyle;              // 0 = VERTICAL_SLASH (Img 3), 1 = CROSS_BURST (Img 4)
uniform float uThreshold;        // 0.15 .. 0.85
uniform float uInvertHighlights; // 0 .. 1 (bloom / flare boost)
uniform float uSpeedLines;       // 0 .. 1 (streak / cross-burst intensity)
uniform float uLineDensity;      // 0 .. 1 (scratch density)
uniform vec2 uFocusPoint;
uniform vec3 uInkColor;
uniform vec3 uPaperColor;
uniform vec3 uAccentColor;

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

vec3 rainbowRing(float t) {
    return 0.55 + 0.45 * cos(6.28318 * (t + vec3(0.0, 0.33, 0.67)));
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
    vec2 texel = 1.5 / max(uResolution, vec2(1.0));

    float thresh = clamp(uThreshold, 0.15, 0.85);
    float flareAmt = clamp(uInvertHighlights, 0.0, 1.0);
    float speedAmt = clamp(uSpeedLines, 0.0, 1.0);
    float density = clamp(uLineDensity, 0.0, 1.0);

    float lumC = luma(origColor);

    if (uStyle == 0) {
        // STYLE 0 (Image 3): Vertical-Slash Electric Glow Impact Frame
        // Gather vertical-stretched highlight bloom & edge contrast
        float bloom = 0.0;
        for (int k = -4; k <= 4; ++k) {
            float fy = float(k) * texel.y * 5.0;
            float lSample = luma(texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(0.0, fy))).rgb);
            bloom += smoothstep(thresh - 0.12, thresh + 0.22, lSample);
        }
        bloom /= 9.0;

        // Dense jagged vertical scratch-ink striations carved through midtones & edges
        float colCount = mix(110.0, 290.0, density);
        float colIdx = floor(vGlobalUv.x * colCount);
        float colFrac = fract(vGlobalUv.x * colCount);
        float colRnd = hash11(colIdx * 1.37 + 3.1);
        float colRnd2 = hash11(colIdx * 2.91 + 11.7);

        // Modulate threshold per vertical column for ragged anime ink-scratch teeth
        float scratchWave = sin(vGlobalUv.y * (14.0 + colRnd * 22.0) + colRnd2 * 6.28) * 0.09;
        float scratchMask = smoothstep(0.18, 0.42, abs(colFrac - 0.5)) * step(0.18, colRnd);
        float carvedLum = lumC + (colRnd - 0.5) * 0.28 + scratchWave;

        // Core bright silhouette vs carved scratch midtones vs deep pitch-black void
        float brightCore = smoothstep(thresh + 0.06, thresh + 0.24, lumC);
        float midScratch = smoothstep(thresh - 0.16, thresh + 0.08, carvedLum) * (1.0 - scratchMask * 0.82);
        float shapeVal = max(brightCore, midScratch * 0.85);

        // Tall electric vertical speed beams in background
        float bgBeam = step(0.84, colRnd) * (1.0 - smoothstep(0.0, 0.35, abs(colFrac - 0.5)))
            * smoothstep(0.0, 0.45, 1.0 - abs(vGlobalUv.y - 0.5) * 1.6) * speedAmt * 0.65;

        // Electric cyan-white glowing silhouette + neon bloom over deep black void
        vec3 glowCol = mix(uAccentColor, uPaperColor, smoothstep(0.25, 0.85, shapeVal));
        vec3 outCol = mix(uInkColor, glowCol, shapeVal);
        outCol += uAccentColor * bloom * flareAmt * 0.58;
        outCol += uPaperColor * bgBeam;
        outCol = clamp(outCol, 0.0, 1.0);

        fragColor = vec4(mix(origColor, outCol, effectMask), 1.0);
    } else {
        // STYLE 1 (Image 4): Radiant Cross-Burst Sakuga Impact Frame
        vec2 rel = (vGlobalUv - uFocusPoint) * aspectScale;
        float r = max(length(rel), 1e-4);
        float ang = atan(rel.y, rel.x);
        vec2 radDir = rel / r;

        // Chromatic RGB dispersion radiating from impact focus
        float chromaDisp = (0.004 + 0.012 * speedAmt) * smoothstep(0.05, 0.55, r);
        vec2 cStep = (radDir * chromaDisp) / aspectScale;
        float lumR = luma(texture(uSourceTex, globalToSourceUv(vGlobalUv + cStep)).rgb);
        float lumG = lumC;
        float lumB = luma(texture(uSourceTex, globalToSourceUv(vGlobalUv - cStep)).rgb);

        // Dense jagged radial scratch hatching along silhouette contours
        float rayCount = mix(90.0, 220.0, density);
        float rayIdx = floor((ang + 3.14159265) / 6.2831853 * rayCount);
        float rayFrac = fract((ang + 3.14159265) / 6.2831853 * rayCount);
        float rayRnd = hash11(rayIdx * 1.93 + 5.7);

        float scratchLine = 1.0 - smoothstep(0.14, 0.36, abs(rayFrac - 0.5));
        float edgeGrad = abs(lumR - lumB) * 2.4;

        // Blinding white-gold highlight core + crimson/orange jagged streak midtones + dark void
        vec3 hotWhite = vec3(1.0, 0.98, 0.86);
        vec3 solarGold = vec3(1.0, 0.78, 0.18);
        vec3 crimsonInk = vec3(0.86, 0.14, 0.10);

        float coreMask = smoothstep(thresh + 0.05, thresh + 0.25, lumG);
        float streakBand = smoothstep(thresh - 0.18, thresh + 0.12, lumG + (rayRnd - 0.45) * 0.24)
            * (0.35 + 0.65 * scratchLine);

        vec3 outCol = uInkColor;
        outCol = mix(outCol, crimsonInk, clamp(streakBand + edgeGrad * 0.9, 0.0, 1.0));
        outCol = mix(outCol, solarGold, smoothstep(0.35, 0.78, streakBand * (1.0 - scratchLine * 0.45)));
        outCol = mix(outCol, hotWhite, coreMask);

        // Massive 4-point glowing cross-flare centered at uFocusPoint
        float crossH = exp(-abs(rel.y) * mix(16.0, 6.5, speedAmt)) * exp(-abs(rel.x) * 1.1);
        float crossV = exp(-abs(rel.x) * mix(16.0, 6.5, speedAmt)) * exp(-abs(rel.y) * 1.1);
        float crossCore = clamp((crossH + crossV) * speedAmt * (0.65 + 0.55 * flareAmt), 0.0, 1.0);
        outCol = clamp(outCol + mix(solarGold, hotWhite, crossCore) * crossCore * 0.92, 0.0, 1.0);

        // Prismatic rainbow shockwave ring around the blast
        float ringRadius = mix(0.28, 0.48, flareAmt);
        float ringDist = abs(r - ringRadius);
        float ringEnv = exp(-pow(ringDist / 0.032, 2.0)) * speedAmt * flareAmt;
        vec3 prismCol = rainbowRing((r - ringRadius) * 14.0 + 0.35);
        outCol = clamp(outCol + prismCol * ringEnv * 0.95, 0.0, 1.0);

        fragColor = vec4(mix(origColor, outCol, effectMask), 1.0);
    }
}
