#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform float uAuraThickness;    // 0 .. 1
uniform float uAuraJitter;       // 0 .. 1 (crystal size / psychic wisp turbulence)
uniform int uPrismaticAura;      // 1 = Prismatic Crystal, 0 = Radiant Aura (chromatic psychic flames)
uniform float uSketchDarkness;   // 0 .. 1 (aura intensity)
uniform float uContourThreshold; // 0 .. 1 (edge sensitivity when Full Image)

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
    p = fract(p * vec2(127.1, 311.7));
    p += dot(p, p + 34.5);
    return fract(p.x * p.y);
}

vec2 hash22(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xx + p3.yz) * p3.zy);
}

float valueNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash21(i), hash21(i + vec2(1.0, 0.0)), u.x),
        mix(hash21(i + vec2(0.0, 1.0)), hash21(i + vec2(1.0, 1.0)), u.x),
        u.y
    );
}

float fbm(vec2 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 3; ++i) {
        v += a * valueNoise(p);
        p = p * 2.07 + vec2(13.1, 7.7);
        a *= 0.5;
    }
    return v;
}

float ridgedFbm(vec2 p) {
    float v = 0.0;
    float a = 0.55;
    for (int i = 0; i < 3; ++i) {
        float n = 1.0 - abs(valueNoise(p) * 2.0 - 1.0);
        v += a * n * n;
        p = mat2(0.80, -0.60, 0.60, 0.80) * p * 2.12 + vec2(7.3, 4.1);
        a *= 0.48;
    }
    return v;
}

// Exact 60-degree equilateral triangular prism lattice (Mob Psycho diamond/crystal aura)
void equilateralPrismCell(vec2 p, out vec2 triId, out float edgeDist, out float facetShade) {
    vec2 q = vec2(p.x - p.y * 0.57735027, p.y * 1.15470054);
    vec2 cell = floor(q);
    vec2 f = fract(q);

    float upper = step(1.0, f.x + f.y);
    float b0 = (upper < 0.5) ? f.x : (1.0 - f.x);
    float b1 = (upper < 0.5) ? f.y : (1.0 - f.y);
    float b2 = max(1.0 - b0 - b1, 0.0);

    triId = cell * 2.0 + vec2(upper, 0.0);
    edgeDist = min(b0, min(b1, b2));
    vec2 r = hash22(triId + vec2(4.13, 9.71));
    float grad = b0 * r.x + b1 * r.y + b2 * (1.0 - 0.5 * (r.x + r.y));
    facetShade = clamp(grad, 0.0, 1.0);
}

void main() {
    vec3 origColor = texture(uSourceTex, globalToSourceUv(vGlobalUv)).rgb;
    float opacity = clamp(uOpacity, 0.0, 1.0);
    if (opacity <= 0.001) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    float minDim = max(min(uResolution.x, uResolution.y), 1.0);
    vec2 aspectScale = uResolution / minDim;
    vec2 aspPos = vGlobalUv * aspectScale;
    float selfMask = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;

    // Detect selective mask by texture dimensions (Full Image uses the 1x1 white fallback texture),
    // preventing interior subject pixels (where all local ring samples are 1.0) from triggering Full-Image Sobel edges.
    ivec2 maskSize = textureSize(uMaskTex, 0);
    bool hasSelectiveMask = (maskSize.x > 1 || maskSize.y > 1);

    float auraRadius = mix(0.026, 0.118, clamp(uAuraThickness, 0.0, 1.0));
    float detailAmt = clamp(uAuraJitter, 0.0, 1.0);
    float intensity = mix(0.55, 1.35, clamp(uSketchDarkness, 0.0, 1.0));

    float dOut = 1.25;
    float innerEdgeWrap = 0.0;
    vec2 outNormal = vec2(0.0, -1.0);

    if (hasSelectiveMask) {
        // 7-ring x 12-direction continuous distance field to the masked subject silhouette
        float minHitD = 1.25;
        float minInsideD = 1.25;
        vec2 gradAccum = vec2(0.0);

        const int RINGS = 8;
        const int DIRS = 12;
        float prevRingMax = selfMask;
        float prevRingMin = selfMask;
        for (int ring = 1; ring <= RINGS; ++ring) {
            float rf = float(ring) / float(RINGS);
            float rad = auraRadius * rf;
            float ringMax = 0.0;
            float ringMin = 1.0;
            for (int k = 0; k < DIRS; ++k) {
                float ang = float(k) * 0.52359877 + float(ring) * 0.261799;
                vec2 dir = vec2(cos(ang), sin(ang));
                float ms = texture(uMaskTex, clamp(vGlobalUv + (dir * rad) / aspectScale, 0.0, 1.0)).r;
                ringMax = max(ringMax, ms);
                ringMin = min(ringMin, ms);
                gradAccum += dir * (ms - selfMask) / max(rf, 0.15);
            }
            if (ringMax > 0.42 && minHitD > 1.1) {
                float fracInRing = clamp((0.42 - prevRingMax) / max(ringMax - prevRingMax, 0.02), 0.0, 1.0);
                float prevRf = float(ring - 1) / float(RINGS);
                minHitD = mix(prevRf, rf, fracInRing);
            }
            if (ringMin < 0.48 && minInsideD > 1.1) {
                float fracInRing = clamp((prevRingMin - 0.48) / max(prevRingMin - ringMin, 0.02), 0.0, 1.0);
                float prevRf = float(ring - 1) / float(RINGS);
                minInsideD = mix(prevRf, rf, fracInRing);
            }
            prevRingMax = ringMax;
            prevRingMin = ringMin;
        }

        if (length(gradAccum) > 1e-4) {
            outNormal = normalize(-gradAccum);
        }

        if (selfMask < 0.55) {
            dOut = minHitD;
        } else {
            // Subtle rim wrap strictly on the outer silhouette edge of the masked subject
            innerEdgeWrap = (1.0 - smoothstep(0.0, 0.18, minInsideD)) * smoothstep(0.55, 0.88, selfMask);
        }
    } else {
        // Full-Image fallback: soft high-contrast silhouette detection
        vec2 texel = (1.8 + clamp(uAuraThickness, 0.0, 1.0) * 3.0) / max(uResolution, vec2(1.0));
        float tl = luma(texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(-texel.x, -texel.y))).rgb);
        float t  = luma(texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(0.0,      -texel.y))).rgb);
        float tr = luma(texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(texel.x,  -texel.y))).rgb);
        float l  = luma(texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(-texel.x, 0.0))).rgb);
        float r  = luma(texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(texel.x,  0.0))).rgb);
        float bl = luma(texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(-texel.x, texel.y))).rgb);
        float b  = luma(texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(0.0,      texel.y))).rgb);
        float br = luma(texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(texel.x,  texel.y))).rgb);
        vec2 sobelGrad = vec2(-tl - 2.0 * l - bl + tr + 2.0 * r + br, -tl - 2.0 * t - tr + bl + 2.0 * b + br);
        float edge = length(sobelGrad);
        if (edge > 1e-4) outNormal = normalize(sobelGrad);
        float thresh = mix(0.45, 0.14, clamp(uContourThreshold, 0.0, 1.0));
        float eMask = smoothstep(thresh, thresh + 0.36, edge);
        if (eMask > 0.01) {
            dOut = 1.0 - eMask;
        }
    }

    if (dOut >= 1.05 && innerEdgeWrap <= 0.002) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    // Smooth exterior guard so feathered selective masks never bleed inward onto the subject
    float outsideFade = hasSelectiveMask ? (1.0 - smoothstep(0.28, 0.62, selfMask)) : 1.0;

    // Organic psychic flame/energy wisps stretching outward along silhouette normal
    vec2 wispCoord = aspPos * mix(16.0, 32.0, detailAmt) - outNormal * 1.4;
    float wisp = fbm(wispCoord);
    float wispFine = fbm(aspPos * mix(34.0, 62.0, detailAmt) + vec2(5.2, 11.4));
    float flameMod = (wisp - 0.45) * (0.34 + 0.34 * detailAmt) + (wispFine - 0.5) * 0.16;
    float dWarped = clamp(dOut + flameMod * smoothstep(0.04, 0.45, dOut), 0.0, 1.25);

    vec3 outCol = origColor;

    if (uPrismaticAura == 1) {
        // MODE 1: Prismatic 60-degree Triangular Crystal Aura (strictly outside masked subject)
        float prismScale = mix(34.0, 68.0, 1.0 - clamp(uAuraThickness, 0.0, 1.0) * 0.45);
        vec2 triId;
        float triEdge;
        float facetShade;
        equilateralPrismCell(aspPos * prismScale, triId, triEdge, facetShade);
        vec2 triRnd = hash22(triId * 3.17 + vec2(2.3, 8.9));

        float heightMix = clamp(vGlobalUv.y * 1.35 - 0.15 + (triRnd.x - 0.5) * 0.45, 0.0, 1.0);
        vec3 deepViolet = vec3(0.38, 0.08, 0.72);
        vec3 brightViolet = vec3(0.76, 0.24, 1.0);
        vec3 hotMagenta = vec3(0.95, 0.32, 0.88);
        vec3 electricCyan = vec3(0.08, 0.78, 1.0);
        vec3 deepBlue = vec3(0.14, 0.36, 0.92);

        vec3 topCol = mix(deepViolet, mix(brightViolet, hotMagenta, triRnd.y), facetShade);
        vec3 botCol = mix(deepBlue, electricCyan, facetShade);
        vec3 facetCol = mix(topCol, botCol, heightMix);

        float sparkle = pow(facetShade, 3.2) * step(0.45, triRnd.y);
        float edgeBevel = smoothstep(0.0, 0.14, triEdge);
        facetCol = facetCol * mix(0.55, 1.15, edgeBevel) + vec3(0.95, 0.97, 1.0) * sparkle * 0.78;
        facetCol = clamp(facetCol * intensity, 0.0, 1.0);

        float outerFade = pow(clamp(1.0 - dWarped, 0.0, 1.0), 1.65) * outsideFade;
        float crystalBand = smoothstep(0.78, 0.12, dWarped) * (0.45 + 0.55 * edgeBevel);
        float softMist = exp(-dWarped * 2.6) * clamp(1.0 - dOut, 0.0, 1.0) * outsideFade;
        vec3 mistCol = mix(vec3(0.58, 0.16, 0.95), vec3(0.16, 0.70, 1.0), heightMix) * intensity;

        if (dOut < 1.05 && outsideFade > 0.002) {
            vec3 auraLayer = mix(mistCol, facetCol, clamp(crystalBand * 1.15, 0.0, 1.0));
            float coverAlpha = clamp(outerFade * (0.68 + 0.28 * crystalBand), 0.0, 0.94);
            vec3 blended = mix(origColor, auraLayer, coverAlpha);
            blended = clamp(blended + mistCol * softMist * 0.34 + vec3(0.95, 0.97, 1.0) * sparkle * crystalBand * outerFade * 0.35, 0.0, 1.0);
            outCol = blended;
        }
        if (innerEdgeWrap > 0.002) {
            vec3 rimTint = mix(vec3(0.78, 0.36, 1.0), vec3(0.28, 0.88, 1.0), clamp(vGlobalUv.y * 1.2, 0.0, 1.0));
            outCol = clamp(outCol + rimTint * innerEdgeWrap * 0.24 * intensity, 0.0, 1.0);
        }
    } else {
        // MODE 0: Radiant Psychic Aura — billowing multi-layer energy flames + chromatic aberration
        if (dOut < 1.05 && outsideFade > 0.002) {
            // Upward-rising turbulent flame plumes + fine crackling psychic energy tendrils
            vec2 risePos = vec2(aspPos.x * mix(12.0, 24.0, detailAmt), aspPos.y * mix(7.0, 15.0, detailAmt));
            float plume = fbm(risePos - outNormal * 1.6 + vec2(0.0, dOut * 1.5));
            float tendril = ridgedFbm(risePos * 1.65 - outNormal * 2.2 + vec2(4.1, 2.7));
            float flameShape = (plume - 0.44) * (0.44 + 0.34 * detailAmt) + (tendril - 0.48) * (0.24 + 0.16 * detailAmt);

            // Chromatic-aberration split across the billowing aura field (R pushed outward, B pulled inward)
            float caDelta = (0.065 + 0.095 * clamp(uAuraThickness, 0.0, 1.0)) * (0.65 + 0.35 * detailAmt);
            float warpAmt = smoothstep(0.02, 0.48, dOut);
            float dR = clamp(dOut - caDelta + flameShape * warpAmt, 0.0, 1.25);
            float dG = clamp(dOut           + flameShape * warpAmt, 0.0, 1.25);
            float dB = clamp(dOut + caDelta + flameShape * warpAmt, 0.0, 1.25);

            // Per-channel billowing aura envelopes (visible on BOTH bright white walls and dark backgrounds!)
            vec3 auraEnv = vec3(
                pow(clamp(1.0 - dR, 0.0, 1.0), 1.55),
                pow(clamp(1.0 - dG, 0.0, 1.0), 1.55),
                pow(clamp(1.0 - dB, 0.0, 1.0), 1.55)
            ) * outsideFade;

            vec3 coreEnv = vec3(
                exp(-dR * 5.2),
                exp(-dG * 5.2),
                exp(-dB * 5.2)
            ) * outsideFade;

            float auraStrength = clamp(max(auraEnv.r, max(auraEnv.g, auraEnv.b)), 0.0, 1.0);

            // Localized optical chromatic aberration warping the background air inside the psychic aura
            float bgCaShift = (0.003 + 0.011 * clamp(uAuraThickness, 0.0, 1.0)) * auraStrength * outsideFade;
            vec2 caVec = (outNormal * bgCaShift + vec2(0.0, -bgCaShift * 0.35)) / aspectScale;
            vec3 refractedBg = vec3(
                texture(uSourceTex, globalToSourceUv(clamp(vGlobalUv + caVec, 0.001, 0.999))).r,
                texture(uSourceTex, globalToSourceUv(vGlobalUv)).g,
                texture(uSourceTex, globalToSourceUv(clamp(vGlobalUv - caVec, 0.001, 0.999))).b
            );

            // Flowing psychic energy palette (warm white-gold inner core, shifting cyan/violet/magenta flames)
            float flow = fbm(aspPos * 4.2 + vec2(2.1, 6.4));
            float heightGrad = clamp(vGlobalUv.y * 1.15 + (flow - 0.5) * 0.55, 0.0, 1.0);
            vec3 innerHot = vec3(1.0, 0.96, 0.84);
            vec3 midEnergy = mix(vec3(0.92, 0.26, 0.82), vec3(0.14, 0.82, 1.0), heightGrad);
            vec3 outerFlame = mix(vec3(0.48, 0.14, 0.95), vec3(0.08, 0.58, 0.98), heightGrad);

            vec3 baseAuraCol = mix(outerFlame, midEnergy, smoothstep(0.16, 0.66, auraEnv.g));
            baseAuraCol = mix(baseAuraCol, innerHot, clamp(coreEnv.g * 0.82, 0.0, 1.0));

            // Explicit RGB chromatic-aberration fringes (crimson-red outer edge + electric cyan-blue inner edge)
            vec3 caFringe = vec3(
                max(auraEnv.r - auraEnv.g, 0.0) * 1.85 + max(coreEnv.r - coreEnv.g, 0.0) * 1.25,
                max(auraEnv.b - auraEnv.g, 0.0) * 0.85,
                max(auraEnv.b - auraEnv.g, 0.0) * 1.95 + max(coreEnv.b - coreEnv.g, 0.0) * 1.35
            );
            vec3 auraLayer = clamp((baseAuraCol * (0.72 + 0.42 * tendril) + caFringe * 0.90) * intensity, 0.0, 1.0);

            // Alpha-composite billowing aura cleanly over refracted background (pops even on bright white walls!)
            float coverAlpha = clamp(auraStrength * (0.58 + 0.34 * tendril) + coreEnv.g * 0.35, 0.0, 0.92);
            vec3 blended = mix(refractedBg, auraLayer, coverAlpha);

            // Soft additive psychic bloom & crackling energy highlights
            float mistBloom = exp(-dG * 2.4) * clamp(1.0 - dOut, 0.0, 1.0) * outsideFade;
            blended = clamp(
                blended + (midEnergy * mistBloom * 0.28 + innerHot * coreEnv.g * tendril * 0.34 + caFringe * 0.35) * intensity,
                0.0,
                1.0
            );
            outCol = blended;
        }
        // Subtle chromatic rim-light wrap on the silhouette edge of the subject
        if (innerEdgeWrap > 0.002) {
            vec3 rimCol = mix(vec3(0.96, 0.36, 0.78), vec3(0.32, 0.86, 1.0), clamp(vGlobalUv.y * 1.15, 0.0, 1.0));
            outCol = clamp(outCol + rimCol * innerEdgeWrap * 0.24 * intensity, 0.0, 1.0);
        }
    }

    fragColor = vec4(mix(origColor, outCol, opacity), 1.0);
}
