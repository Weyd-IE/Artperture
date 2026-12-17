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
uniform int uPrismaticAura;      // 1 = Prismatic Crystal (Ref 1), 0 = Radiant Outline (Ref 2)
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

// Exact 60-degree equilateral triangular prism lattice (Mob Psycho diamond/crystal aura)
void equilateralPrismCell(vec2 p, out vec2 triId, out float edgeDist, out float facetShade) {
    // Skew into 60-degree rhombus coordinates
    vec2 q = vec2(p.x - p.y * 0.57735027, p.y * 1.15470054);
    vec2 cell = floor(q);
    vec2 f = fract(q);

    float upper = step(1.0, f.x + f.y);
    // Barycentric coordinates inside the equilateral triangle
    float b0 = (upper < 0.5) ? f.x : (1.0 - f.x);
    float b1 = (upper < 0.5) ? f.y : (1.0 - f.y);
    float b2 = max(1.0 - b0 - b1, 0.0);

    triId = cell * 2.0 + vec2(upper, 0.0);
    edgeDist = min(b0, min(b1, b2));
    // Smooth internal prism gradient across each triangle face for authentic glass-crystal sheen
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

    float auraRadius = mix(0.022, 0.105, clamp(uAuraThickness, 0.0, 1.0));
    float detailAmt = clamp(uAuraJitter, 0.0, 1.0);
    float intensity = mix(0.55, 1.35, clamp(uSketchDarkness, 0.0, 1.0));

    // 7-ring x 12-direction smooth continuous distance field to the masked subject silhouette
    // R8 masks are low-res (256px) and stay hot in L1 texture cache on Adreno 610
    float minHitD = 1.25;
    float minInsideD = 1.25;
    float maxMaskSeen = selfMask;
    float minMaskSeen = selfMask;
    vec2 gradAccum = vec2(0.0);

    const int RINGS = 7;
    const int DIRS = 12;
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
        maxMaskSeen = max(maxMaskSeen, ringMax);
        minMaskSeen = min(minMaskSeen, ringMin);

        // Interpolate exact crossing distance across this ring for zero stepped banding
        if (ringMax > 0.38 && minHitD > 1.1) {
            float fracInRing = clamp((0.55 - selfMask) / max(ringMax - selfMask, 0.05), 0.0, 1.0);
            float prevRf = float(ring - 1) / float(RINGS);
            minHitD = mix(prevRf, rf, fracInRing);
        }
        if (ringMin < 0.50 && minInsideD > 1.1) {
            float prevRf = float(ring - 1) / float(RINGS);
            minInsideD = mix(prevRf, rf, 0.5);
        }
    }

    bool hasSelectiveMask = (maxMaskSeen - minMaskSeen > 0.04) || (selfMask < 0.96);

    float dOut = 1.25;
    float innerEdgeWrap = 0.0;
    vec2 outNormal = (length(gradAccum) > 1e-4) ? normalize(-gradAccum) : vec2(0.0, -1.0);

    if (hasSelectiveMask) {
        if (selfMask < 0.55) {
            dOut = minHitD;
        } else {
            // Subtle colored rim-light wrap just inside the subject's boundary (like Ref Image 2)
            innerEdgeWrap = (1.0 - smoothstep(0.0, 0.22, minInsideD)) * smoothstep(0.55, 0.88, selfMask);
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
        float edge = length(vec2(-tl - 2.0 * l - bl + tr + 2.0 * r + br, -tl - 2.0 * t - tr + bl + 2.0 * b + br));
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

    // Organic psychic flame/energy wisps stretching outward along silhouette normal
    vec2 wispCoord = aspPos * mix(16.0, 32.0, detailAmt) - outNormal * 1.4;
    float wisp = fbm(wispCoord);
    float wispFine = fbm(aspPos * mix(34.0, 62.0, detailAmt) + vec2(5.2, 11.4));
    float flameMod = (wisp - 0.45) * (0.34 + 0.34 * detailAmt) + (wispFine - 0.5) * 0.16;

    float dWarped = clamp(dOut + flameMod * smoothstep(0.04, 0.45, dOut), 0.0, 1.25);

    vec3 outCol = origColor;

    if (uPrismaticAura == 1) {
        // REF 1: Mob Psycho Prismatic 60-degree Triangular Crystal Aura
        float prismScale = mix(34.0, 68.0, 1.0 - clamp(uAuraThickness, 0.0, 1.0) * 0.45);
        vec2 triId;
        float triEdge;
        float facetShade;
        equilateralPrismCell(aspPos * prismScale, triId, triEdge, facetShade);
        vec2 triRnd = hash22(triId * 3.17 + vec2(2.3, 8.9));

        // Vertical + random Mob Psycho jewel palette: violet/purple near top, electric cyan/blue lower down
        float heightMix = clamp(vGlobalUv.y * 1.35 - 0.15 + (triRnd.x - 0.5) * 0.45, 0.0, 1.0);
        vec3 deepViolet = vec3(0.38, 0.08, 0.72);
        vec3 brightViolet = vec3(0.76, 0.24, 1.0);
        vec3 hotMagenta = vec3(0.95, 0.32, 0.88);
        vec3 electricCyan = vec3(0.08, 0.78, 1.0);
        vec3 deepBlue = vec3(0.14, 0.36, 0.92);

        vec3 topCol = mix(deepViolet, mix(brightViolet, hotMagenta, triRnd.y), facetShade);
        vec3 botCol = mix(deepBlue, electricCyan, facetShade);
        vec3 facetCol = mix(topCol, botCol, heightMix);

        // Crisp dark crystal facet grooves + sparkling white diamond highlights (authentic stained-glass prism pop)
        float sparkle = pow(facetShade, 3.2) * step(0.45, triRnd.y);
        float edgeBevel = smoothstep(0.0, 0.14, triEdge);
        facetCol = facetCol * mix(0.55, 1.15, edgeBevel) + vec3(0.95, 0.97, 1.0) * sparkle * 0.78;
        facetCol = clamp(facetCol * intensity, 0.0, 1.0);

        // Smooth inner crystal belt dissolving into a wide, misty violet/cyan atmospheric halo
        float outerFade = pow(clamp(1.0 - dWarped, 0.0, 1.0), 1.65);
        float crystalBand = smoothstep(0.78, 0.12, dWarped) * (0.45 + 0.55 * edgeBevel);
        float softMist = exp(-dWarped * 2.6) * clamp(1.0 - dOut, 0.0, 1.0);
        vec3 mistCol = mix(vec3(0.58, 0.16, 0.95), vec3(0.16, 0.70, 1.0), heightMix) * intensity;

        if (dOut < 1.05) {
            // Blend rich saturated crystal facets cleanly over the background (no flat white washout)
            vec3 auraLayer = mix(mistCol, facetCol, clamp(crystalBand * 1.15, 0.0, 1.0));
            float coverAlpha = clamp(outerFade * (0.68 + 0.28 * crystalBand), 0.0, 0.94);
            vec3 blended = mix(origColor, auraLayer, coverAlpha);
            // Add luminous outer glow bloom
            blended = clamp(blended + mistCol * softMist * 0.34 + vec3(0.95, 0.97, 1.0) * sparkle * crystalBand * outerFade * 0.35, 0.0, 1.0);
            outCol = blended;
        }
        // Subtle crisp violet/cyan rim wrap on subject edge
        if (innerEdgeWrap > 0.002) {
            vec3 rimTint = mix(vec3(0.78, 0.36, 1.0), vec3(0.28, 0.88, 1.0), clamp(vGlobalUv.y * 1.2, 0.0, 1.0));
            outCol = clamp(outCol + rimTint * innerEdgeWrap * 0.28 * intensity, 0.0, 1.0);
        }
    } else {
        // REF 2: Translucent optical psychic energy aura (organic golden/emerald/crimson shifting glow + rising wisps)
        float outsideFade = 1.0 - smoothstep(0.22, 0.72, selfMask);
        if (dOut < 1.05 && outsideFade > 0.002) {
            // Upward-stretched organic psychic flame wisps
            vec2 flameUv = vec2(aspPos.x * mix(14.0, 26.0, detailAmt), aspPos.y * mix(9.0, 18.0, detailAmt));
            float flameNoise = fbm(flameUv + vec2(0.0, dOut * 1.8));
            float dFlame = clamp(dOut + (flameNoise - 0.48) * (0.42 + 0.35 * detailAmt) * smoothstep(0.05, 0.55, dOut), 0.0, 1.25);

            // Smooth exponential optical glow falloff (never an opaque hard-edged sticker band)
            float softGlow = exp(-dFlame * 2.55) * clamp(1.0 - dOut * 0.92, 0.0, 1.0) * outsideFade;
            float tightRim = exp(-dFlame * 7.5) * clamp(1.0 - dOut, 0.0, 1.0) * outsideFade;
            float outerMist = pow(clamp(1.0 - dFlame, 0.0, 1.0), 2.3) * outsideFade;

            // Organic color variation flowing around the body (emerald, warm gold, fiery crimson-violet)
            float colorFlow = fbm(aspPos * 5.5 + vec2(3.7, 1.9));
            vec3 emerald = vec3(0.32, 0.95, 0.34);
            vec3 warmGold = vec3(1.0, 0.84, 0.24);
            vec3 deepCrimson = vec3(0.92, 0.14, 0.32);

            vec3 innerEnergy = mix(emerald, warmGold, smoothstep(0.28, 0.72, colorFlow));
            vec3 energyCol = mix(deepCrimson, innerEnergy, smoothstep(0.15, 0.72, softGlow));

            // Translucent color-dodge/screen optical light blend so background stays natural underneath
            vec3 lightAdd = (energyCol * softGlow * 0.68 + warmGold * tightRim * 0.42 + deepCrimson * outerMist * 0.30) * intensity;
            vec3 opticalBloom = 1.0 - (1.0 - origColor) * (1.0 - clamp(lightAdd, 0.0, 0.92));
            // Subtle warm atmospheric tint around outer glow
            outCol = clamp(mix(opticalBloom, opticalBloom + lightAdd * 0.18, softGlow), 0.0, 1.0);
        }
        if (innerEdgeWrap > 0.002) {
            float colorFlow = fbm(aspPos * 5.5 + vec2(3.7, 1.9));
            vec3 rimCol = mix(vec3(0.95, 0.22, 0.34), vec3(1.0, 0.90, 0.42), colorFlow);
            outCol = clamp(outCol + rimCol * innerEdgeWrap * 0.26 * intensity, 0.0, 1.0);
        }
    }

    fragColor = vec4(mix(origColor, outCol, opacity), 1.0);
}
