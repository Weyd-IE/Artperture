#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform int uEchoCount;          // 2..6
uniform float uSpread;           // 0.02 .. 0.18
uniform float uWarpAmount;       // 0 .. 1
uniform float uNeonEdgeStrength; // 0 .. 1
uniform int uPalette;            // 0 = LUCY_NEON, 1 = CHROME_RED, 2 = ORIGINAL_GHOST
uniform float uSubjectClarity;   // 0 .. 1 (foreground subject dominance over echoes)
uniform float uGlitchIntensity;  // 0 .. 1 (localized horizontal slice shear & chromatic split)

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

// Cheap 4-tap wide structural luminance edge (rejects fine skin/hair/cloth texture noise)
float structuralEdge4(vec2 uv, vec2 stepUv) {
    float l = luma(texture(uSourceTex, globalToSourceUv(clamp(uv - vec2(stepUv.x, 0.0), 0.0, 1.0))).rgb);
    float r = luma(texture(uSourceTex, globalToSourceUv(clamp(uv + vec2(stepUv.x, 0.0), 0.0, 1.0))).rgb);
    float u = luma(texture(uSourceTex, globalToSourceUv(clamp(uv - vec2(0.0, stepUv.y), 0.0, 1.0))).rgb);
    float d = luma(texture(uSourceTex, globalToSourceUv(clamp(uv + vec2(0.0, stepUv.y), 0.0, 1.0))).rgb);
    return length(vec2(r - l, d - u));
}

// Fast 4-tap silhouette edge directly from the L1-cached R8 mask texture
float maskSilhouetteEdge(vec2 uv, vec2 stepUv) {
    float l = texture(uMaskTex, clamp(uv - vec2(stepUv.x, 0.0), 0.0, 1.0)).r;
    float r = texture(uMaskTex, clamp(uv + vec2(stepUv.x, 0.0), 0.0, 1.0)).r;
    float u = texture(uMaskTex, clamp(uv - vec2(0.0, stepUv.y), 0.0, 1.0)).r;
    float d = texture(uMaskTex, clamp(uv + vec2(0.0, stepUv.y), 0.0, 1.0)).r;
    return clamp(length(vec2(r - l, d - u)) * 1.45, 0.0, 1.0);
}

vec3 echoTint(float normSign) {
    if (uPalette == 0) {
        // LUCY_NEON: Electric Magenta (left), Cyber Cyan (inner), Acid Lime (right)
        if (normSign < 0.0) {
            return mix(vec3(0.10, 0.88, 1.0), vec3(1.0, 0.14, 0.84), smoothstep(0.15, 0.95, -normSign));
        }
        return mix(vec3(0.10, 0.88, 1.0), vec3(0.42, 1.0, 0.16), smoothstep(0.15, 0.95, normSign));
    } else if (uPalette == 1) {
        // CHROME_RED: Crimson Red (left) vs Ice Cyan (right)
        return (normSign < 0.0)
            ? mix(vec3(1.0, 0.35, 0.25), vec3(1.0, 0.08, 0.26), smoothstep(0.15, 0.95, -normSign))
            : mix(vec3(0.35, 0.92, 1.0), vec3(0.08, 0.78, 1.0), smoothstep(0.15, 0.95, normSign));
    } else {
        // ORIGINAL_GHOST: Clean neutral photographic afterimage
        return vec3(0.95, 0.97, 1.0);
    }
}

// Deliberate sparse horizontal glitch slice offset (only ~18% of bands shear — never full-frame scanline noise)
float glitchSliceOffset(float yCoord, float echoIdx, float glitchAmt) {
    if (glitchAmt <= 0.005) return 0.0;
    float bandA = floor(yCoord * 22.0 + echoIdx * 3.7);
    float bandB = floor(yCoord * 54.0 - echoIdx * 7.1);
    float rA = hash11(bandA * 17.3 + echoIdx * 5.9);
    float rB = hash11(bandB * 31.1 + echoIdx * 11.3);

    float trigA = step(0.82 - 0.14 * glitchAmt, rA);
    float trigB = step(0.88 - 0.10 * glitchAmt, rB);
    float dirA = (hash11(bandA * 9.7 + 1.3) - 0.5) * 2.0;
    float dirB = (hash11(bandB * 13.3 + 4.1) - 0.5) * 2.0;

    return (trigA * dirA * 0.022 + trigB * dirB * 0.012) * glitchAmt;
}

void main() {
    vec3 origColor = texture(uSourceTex, globalToSourceUv(vGlobalUv)).rgb;
    float opacity = clamp(uOpacity, 0.0, 1.0);
    if (opacity <= 0.001) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    int count = clamp(uEchoCount, 2, 6);
    float spread = clamp(uSpread, 0.01, 0.22);
    float warpAmt = clamp(uWarpAmount, 0.0, 1.0);
    float edgeAmt = clamp(uNeonEdgeStrength, 0.0, 1.0);
    float clarity = clamp(uSubjectClarity, 0.0, 1.0);
    float glitchAmt = clamp(uGlitchIntensity, 0.0, 1.0);

    vec2 invRes = 1.0 / max(uResolution, vec2(1.0));
    vec2 structStep = invRes * 2.2;
    vec2 maskStep = invRes * 2.2;

    ivec2 maskSize = textureSize(uMaskTex, 0);
    bool hasSelectiveMask = (maskSize.x > 1 || maskSize.y > 1);
    float selfMask = hasSelectiveMask ? texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r : 1.0;

    // =========================================================================
    // LAYER B: DISPLACED AFTERIMAGE ECHOES (Composited Back-to-Front BEHIND Subject)
    // =========================================================================
    vec3 echoBg = origColor;
    vec3 echoNeonAccum = vec3(0.0);
    vec3 echoGlowAccum = vec3(0.0);

    // Subtle intentional vertical asymmetry so echoes don't look mechanically mirrored
    for (int stepIdx = 0; stepIdx < 6; ++stepIdx) {
        if (stepIdx >= count) break;
        // Order from outermost echoes inward so closer echoes cleanly layer over distant ones
        int pairRank = (count - 1 - stepIdx) / 2;
        bool isRight = (stepIdx % 2) == 1;
        float halfSpan = max(float(count - 1) * 0.5, 0.5);
        float rankNorm = clamp((float(pairRank) + 0.55) / (halfSpan + 0.35), 0.22, 1.0);
        float frac = isRight ? rankNorm : -rankNorm; // Signed distance -1..+1, never 0
        float absF = abs(frac);

        // Non-linear progressive spacing + subtle vertigo scale & asymmetric vertical drift
        float horizOff = sign(frac) * pow(absF, 1.15) * spread * 1.12;
        float vertOff = -absF * spread * 0.14 + (isRight ? 0.008 : -0.006) * absF;

        // Controlled perceptual distortion: stronger on distant echoes, restrained on near echoes
        float distWarpScale = warpAmt * (0.30 + 0.70 * absF);
        float driftX = (sin(vGlobalUv.y * 5.2 + frac * 2.7) * 0.65
                      + sin(vGlobalUv.y * 12.8 - frac * 4.1) * 0.35) * 0.011 * distWarpScale;
        float driftY = (cos(vGlobalUv.x * 4.6 + frac * 3.1) * 0.65
                      + cos(vGlobalUv.x * 11.4 + frac * 2.2) * 0.35) * 0.007 * distWarpScale;

        // Localized horizontal data-shear slices on outer echoes
        float sliceX = glitchSliceOffset(vGlobalUv.y, float(stepIdx) + 1.0, glitchAmt * (0.35 + 0.65 * absF));

        // Slight vertigo magnification on outer echoes around frame center
        vec2 centered = vGlobalUv - vec2(0.5);
        float scaleOut = 1.0 - absF * 0.025 * (0.4 + 0.6 * warpAmt);
        vec2 sUv = clamp(vec2(0.5) + centered * scaleOut + vec2(horizOff + driftX + sliceX, vertOff + driftY), 0.001, 0.999);

        float m = hasSelectiveMask ? texture(uMaskTex, sUv).r : 1.0;
        if (m <= 0.04) continue;

        // Distant echoes degrade smoothly in opacity and become more holographic/stylized
        vec3 tint = echoTint(frac);
        vec3 ghostCol;
        if (glitchAmt > 0.05 && absF > 0.45) {
            float ca = 0.0045 * glitchAmt * absF;
            ghostCol = vec3(
                texture(uSourceTex, globalToSourceUv(clamp(sUv + vec2(ca, 0.0), 0.001, 0.999))).r,
                texture(uSourceTex, globalToSourceUv(sUv)).g,
                texture(uSourceTex, globalToSourceUv(clamp(sUv - vec2(ca, 0.0), 0.001, 0.999))).b
            );
        } else {
            ghostCol = texture(uSourceTex, globalToSourceUv(sUv)).rgb;
        }

        // Controlled palette tinting: preserves form while cleanly separating echoes by color
        vec3 styledGhost;
        if (uPalette == 2) {
            styledGhost = ghostCol;
        } else {
            float gLuma = luma(ghostCol);
            vec3 tinted = mix(ghostCol * tint * 1.15, tint * (0.28 + 0.85 * gLuma), 0.34);
            styledGhost = mix(ghostCol, clamp(tinted, 0.0, 1.0), 0.38 + 0.34 * absF);
        }

        // Progressive echo opacity falloff (closer echoes clearer, distant echoes fainter)
        float echoAlpha = mix(0.66, 0.32, absF) * m * (hasSelectiveMask ? 1.0 : 0.52);
        echoBg = mix(echoBg, styledGhost, echoAlpha);

        // Selective neon edges for echoes:
        // Prioritize crisp MASK SILHOUETTE boundary + high-threshold structural contours only!
        if (edgeAmt > 0.01) {
            float silEdge = hasSelectiveMask ? smoothstep(0.14, 0.58, maskSilhouetteEdge(sUv, maskStep)) : 0.0;
            float structRaw = structuralEdge4(sUv, structStep);
            // High threshold rejects fine skin/glasses/cloth noise while keeping major silhouettes
            float structEdge = smoothstep(0.32, 0.72, structRaw) * m;

            float combinedEdge = hasSelectiveMask
                ? max(silEdge * 1.05, structEdge * (0.26 + 0.16 * absF))
                : structEdge * 0.72;

            // Optional fragmentation on distant echo contours under high glitch
            float fragMask = 1.0;
            if (glitchAmt > 0.15 && absF > 0.5) {
                float segHash = hash11(floor(vGlobalUv.y * 42.0) * 19.1 + float(stepIdx) * 7.3);
                fragMask = mix(1.0, step(0.22 * glitchAmt, segHash), 0.65);
            }

            float edgeWeight = edgeAmt * (0.55 + 0.45 * absF) * fragMask;
            echoNeonAccum = max(echoNeonAccum, tint * combinedEdge * edgeWeight);
            echoGlowAccum += tint * (silEdge * 0.45 + structEdge * 0.14) * edgeWeight * 0.42;
        }
    }

    // Soft-saturate echo neon glow so overlapping echo boundaries never clip to white washout
    vec3 softEchoGlow = 1.0 - exp(-echoGlowAccum * 1.15);
    vec3 echoComposite = clamp(echoBg + softEchoGlow * 0.55 + echoNeonAccum * 0.62, 0.0, 1.0);

    // =========================================================================
    // LAYER A: DOMINANT ORIGINAL SUBJECT (Crisp, Recognizable Focal Point)
    // =========================================================================
    vec3 finalCol;
    if (hasSelectiveMask) {
        // Subtle localized micro-glitch ONLY on a tiny fraction of subject bands when glitch is high
        float subjSlice = glitchSliceOffset(vGlobalUv.y, 0.0, glitchAmt * 0.35);
        vec2 subjUv = clamp(vGlobalUv + vec2(subjSlice * selfMask, 0.0), 0.001, 0.999);
        vec3 subjectCol;
        if (glitchAmt > 0.12 && abs(subjSlice) > 0.0005) {
            float caS = 0.003 * glitchAmt;
            subjectCol = vec3(
                texture(uSourceTex, globalToSourceUv(clamp(subjUv + vec2(caS, 0.0), 0.001, 0.999))).r,
                texture(uSourceTex, globalToSourceUv(subjUv)).g,
                texture(uSourceTex, globalToSourceUv(clamp(subjUv - vec2(caS, 0.0), 0.001, 0.999))).b
            );
        } else {
            subjectCol = texture(uSourceTex, globalToSourceUv(subjUv)).rgb;
        }

        // Original subject sits cleanly IN FRONT of echoes (controlled by uSubjectClarity)
        // Only subtle translucent echo ghosting (1 - clarity) bleeds across the subject!
        float subjFrontAlpha = smoothstep(0.18, 0.72, selfMask) * mix(0.45, 0.95, clarity);
        finalCol = mix(echoComposite, subjectCol, subjFrontAlpha);

        // Restrained, deliberate neon silhouette rim strictly on the outer boundary of the original subject
        if (edgeAmt > 0.01 && uPalette != 2) {
            float subjSil = smoothstep(0.22, 0.68, maskSilhouetteEdge(vGlobalUv, maskStep * 0.85));
            vec3 rimTint = (uPalette == 0)
                ? mix(vec3(1.0, 0.18, 0.84), vec3(0.14, 0.92, 1.0), smoothstep(0.2, 0.8, vGlobalUv.x))
                : mix(vec3(1.0, 0.12, 0.28), vec3(0.14, 0.88, 1.0), smoothstep(0.2, 0.8, vGlobalUv.x));
            finalCol = clamp(finalCol + rimTint * subjSil * edgeAmt * 0.42, 0.0, 1.0);
        }
    } else {
        // Full-Image fallback: blend crisp original subject center-weighted with echoes
        float preserve = mix(0.35, 0.68, clarity);
        finalCol = mix(echoComposite, origColor, preserve);
        finalCol = clamp(finalCol + echoNeonAccum * 0.35, 0.0, 1.0);
    }

    fragColor = vec4(mix(origColor, clamp(finalCol, 0.0, 1.0), opacity), 1.0);
}
