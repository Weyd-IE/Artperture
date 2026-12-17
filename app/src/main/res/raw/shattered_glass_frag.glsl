#version 300 es
precision highp float;

const int MAX_IMPACTS = 6;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform sampler2D uSecondaryTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform int uMode;               // 0 = RADIAL, 1 = FLAT
uniform float uShardDensity;
uniform float uShiftStrength;
uniform float uCrackHighlight;
uniform float uFragmentVariation;
uniform float uDepthRefraction;
uniform float uSeed;
uniform vec2 uImpactPoint;
uniform int uImpactCount;
uniform vec4 uImpactPoints[MAX_IMPACTS]; // xy = uv, z = radiusScale
uniform float uImpactRadius;     // 0.14 .. 1.25
uniform float uGapSpread;        // 0.0 .. 1.0
uniform vec3 uBackdropColor;
uniform int uHasBackdropTex;

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 gUv) {
    if (uUseLocalSource == 0) return clamp(gUv, 0.0, 1.0);
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.0, 1.0);
}

float hash11(float p) {
    p = fract(p * 0.1031);
    p *= p + 33.33;
    p *= p + p;
    return fract(p);
}

vec2 hash22(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xx + p3.yz) * p3.zy);
}

bool testTriangle(
    vec2 p,
    vec2 a,
    vec2 b,
    vec2 c,
    out float edgeDist,
    out vec2 edgeNormal
) {
    vec2 ab = b - a;
    vec2 bc = c - b;
    vec2 ca = a - c;
    float area2 = ab.x * (c.y - a.y) - ab.y * (c.x - a.x);
    float sgn = (area2 >= 0.0) ? 1.0 : -1.0;

    float lenAB = max(length(ab), 1e-5);
    float lenBC = max(length(bc), 1e-5);
    float lenCA = max(length(ca), 1e-5);

    vec2 nAB = vec2(-ab.y, ab.x) * (sgn / lenAB);
    vec2 nBC = vec2(-bc.y, bc.x) * (sgn / lenBC);
    vec2 nCA = vec2(-ca.y, ca.x) * (sgn / lenCA);

    float dAB = dot(p - a, nAB);
    float dBC = dot(p - b, nBC);
    float dCA = dot(p - c, nCA);

    if (dAB >= -1e-4 && dBC >= -1e-4 && dCA >= -1e-4) {
        edgeDist = dAB;
        edgeNormal = nAB;
        if (dBC < edgeDist) {
            edgeDist = dBC;
            edgeNormal = nBC;
        }
        if (dCA < edgeDist) {
            edgeDist = dCA;
            edgeNormal = nCA;
        }
        edgeDist = max(edgeDist, 0.0);
        return true;
    }
    return false;
}

// Exact signed distance to directed segment edge (positive inside CCW/CW triangle)
float segEdgeDist(vec2 p, vec2 a, vec2 b, float sgn, out vec2 nOut) {
    vec2 e = b - a;
    float len = max(length(e), 1e-5);
    nOut = vec2(-e.y, e.x) * (sgn / len);
    return dot(p - a, nOut);
}

// 2D Cartesian vertex on ring m, spoke k (shared by all adjacent shards -> 100% straight, connected edges)
vec2 craterVertex(float k, float m, float N, float M, float maxR, float varAmt, float seedShift) {
    if (m <= 0.5) return vec2(0.0);
    float kw = mod(k + N, N);
    vec2 rnd = hash22(vec2(kw * 3.17, m * 5.73) + vec2(seedShift * 1.9, seedShift * 3.1));
    // Per-spoke base angle + subtle kink per ring so rays feel naturally fractured without crossing
    float spokeBaseRnd = hash11(kw * 11.31 + seedShift * 2.7);
    float baseAng = (kw / N) * 6.2831853 + (spokeBaseRnd - 0.5) * (6.2831853 / N) * 0.42 * varAmt;
    float kink = (rnd.x - 0.5) * (6.2831853 / N) * 0.16 * varAmt;
    float ang = baseAng + kink;

    // Outermost ring (m == M) has uneven shooting ray lengths so the starburst silhouette looks organic
    float normM = m / M;
    float spokeLenVar = (m >= M - 0.5)
        ? (0.62 + 0.68 * hash11(kw * 19.7 + seedShift * 4.1))
        : (0.80 + 0.36 * rnd.y * (0.35 + 0.65 * varAmt));
    float rad = maxR * pow(normM, 1.55) * spokeLenVar;
    return vec2(cos(ang), sin(ang)) * rad;
}

// Exact Cartesian glass impact crater:
// Inner crushed core + crisp concentric spiderweb panes + outermost shooting radial cracks (NO closed outer rim!)
void evaluateTriCrater(
    vec2 delta,
    float maxR,
    float density,
    float varAmt,
    float seedShift,
    out bool hitShard,
    out float crackWorld,
    out float crackStrength,
    out float refractFade,
    out float shardNormR,
    out vec2 shardRnd,
    out vec2 shardCentroid,
    out vec2 crackNormal
) {
    hitShard = false;
    crackWorld = 999.0;
    crackStrength = 1.0;
    refractFade = 1.0;
    shardNormR = 999.0;
    shardRnd = vec2(0.5);
    shardCentroid = vec2(0.0);
    crackNormal = vec2(0.0, 1.0);

    float r = length(delta);
    if (r > maxR * 1.42) return;

    float N = max(floor(mix(10.0, 22.0, clamp((density - 4.0) / 24.0, 0.0, 1.0)) + 0.5), 9.0);
    float M = max(floor(mix(4.0, 7.0, clamp((density - 4.0) / 24.0, 0.0, 1.0)) + 0.5), 4.0);

    float ang = (r > 1e-5) ? atan(delta.y, delta.x) : 0.0;
    if (ang < 0.0) ang += 6.2831853;
    float approxK = floor((ang / 6.2831853) * N);
    float approxM = clamp(floor(pow(r / max(maxR, 0.001), 1.0 / 1.55) * M), 0.0, M - 1.0);

    for (int dm = -1; dm <= 1 && !hitShard; ++dm) {
        float m = approxM + float(dm);
        if (m < 0.0 || m >= M) continue;
        bool isOuterShootRing = (m >= M - 1.5);
        for (int dk = -1; dk <= 1 && !hitShard; ++dk) {
            float k = approxK + float(dk);
            float kw = mod(k + N, N);
            vec2 v00 = craterVertex(k, m, N, M, maxR, varAmt, seedShift);
            vec2 v10 = craterVertex(k + 1.0, m, N, M, maxR, varAmt, seedShift);
            vec2 v01 = craterVertex(k, m + 1.0, N, M, maxR, varAmt, seedShift);
            vec2 v11 = craterVertex(k + 1.0, m + 1.0, N, M, maxR, varAmt, seedShift);

            float dE;
            vec2 nE;
            if (m < 0.5) {
                // Inner core shards converging directly onto the exact impact point
                if (testTriangle(delta, vec2(0.0), v01, v11, dE, nE)) {
                    hitShard = true;
                    crackWorld = dE;
                    crackNormal = nE;
                    crackStrength = 1.0;
                    refractFade = 1.0;
                    shardCentroid = (v01 + v11) / 3.0;
                    shardNormR = length(shardCentroid) / max(maxR, 0.001);
                    shardRnd = hash22(vec2(kw * 7.3, 1.3) + vec2(seedShift));
                }
            } else {
                // Test point inside quad (v00, v10, v11, v01) via its two triangles
                bool inHalfA = testTriangle(delta, v00, v10, v11, dE, nE);
                bool inHalfB = (!inHalfA) && testTriangle(delta, v00, v11, v01, dE, nE);
                if (inHalfA || inHalfB) {
                    hitShard = true;
                    // Compute exact signed distances to the 4 true spiderweb quad edges
                    vec2 ab = v10 - v00;
                    float sgn = ((ab.x * (v11.y - v00.y) - ab.y * (v11.x - v00.x)) >= 0.0) ? 1.0 : -1.0;
                    vec2 nIn, nSpokeR, nOut, nSpokeL;
                    float dIn = max(segEdgeDist(delta, v00, v10, sgn, nIn), 0.0);
                    float dSpokeR = max(segEdgeDist(delta, v10, v11, sgn, nSpokeR), 0.0);
                    float dOut = max(segEdgeDist(delta, v11, v01, sgn, nOut), 0.0);
                    float dSpokeL = max(segEdgeDist(delta, v01, v00, sgn, nSpokeL), 0.0);

                    shardCentroid = 0.25 * (v00 + v10 + v11 + v01);
                    shardNormR = length(shardCentroid) / max(maxR, 0.001);
                    shardRnd = hash22(vec2(kw * 9.1, m * 17.3) + vec2(seedShift));

                    if (isOuterShootRing) {
                        // OUTER STARBURST RING: Omit outer closing rim (dOut) so radial cracks shoot out & taper cleanly!
                        float rInEst = 0.5 * (length(v00) + length(v10));
                        float rOutEst = 0.5 * (length(v01) + length(v11));
                        float outerT = clamp((r - rInEst) / max(rOutEst - rInEst, 1e-4), 0.0, 1.0);

                        // Choose nearest active crack: inner ring chord OR left/right shooting radial rays
                        crackWorld = dIn;
                        crackNormal = nIn;
                        float localStr = 1.0;

                        float tipFadeL = 1.0 - smoothstep(0.35, 0.98, outerT);
                        float tipFadeR = 1.0 - smoothstep(0.35, 0.98, outerT);
                        if (dSpokeL < crackWorld) {
                            crackWorld = dSpokeL;
                            crackNormal = nSpokeL;
                            localStr = tipFadeL;
                        }
                        if (dSpokeR < crackWorld) {
                            crackWorld = dSpokeR;
                            crackNormal = nSpokeR;
                            localStr = tipFadeR;
                        }
                        crackStrength = localStr;
                        refractFade = (1.0 - smoothstep(0.0, 0.65, outerT)) * 0.45;
                    } else {
                        // MIDDLE SPIDERWEB RINGS: Crisp polygonal panes + occasional inner diagonal splinter
                        crackWorld = dIn;
                        crackNormal = nIn;
                        if (dOut < crackWorld) { crackWorld = dOut; crackNormal = nOut; }
                        if (dSpokeL < crackWorld) { crackWorld = dSpokeL; crackNormal = nSpokeL; }
                        if (dSpokeR < crackWorld) { crackWorld = dSpokeR; crackNormal = nSpokeR; }

                        // Add a clean diagonal splinter on ~35% of inner shards for realistic broken-glass variety
                        if (m <= 2.5 && shardRnd.x > (0.72 - 0.30 * varAmt)) {
                            vec2 nDiag;
                            float dDiag = abs(segEdgeDist(delta, v00, v11, sgn, nDiag));
                            if (dDiag < crackWorld) {
                                crackWorld = dDiag;
                                crackNormal = nDiag;
                            }
                            if (inHalfB) {
                                shardRnd = hash22(vec2(kw * 9.1, m * 17.3 + 41.0) + vec2(seedShift));
                            }
                        }
                        crackStrength = 1.0;
                        refractFade = 1.0;
                    }
                }
            }
        }
    }
}

vec2 flatGridVertex(vec2 id, float seedOff, float varAmt) {
    vec2 rnd = hash22(id + vec2(seedOff * 1.37, seedOff * 2.19));
    return id + mix(vec2(0.5), 0.06 + 0.88 * rnd, 0.55 + 0.45 * varAmt);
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
    float varAmt = clamp(uFragmentVariation, 0.0, 1.0);
    float depthAmt = clamp(uDepthRefraction, 0.0, 1.0);
    float pxWorld = 1.0 / minDim;

    vec3 backdropCol = (uHasBackdropTex == 1)
        ? texture(uSecondaryTex, clamp(vGlobalUv, 0.0, 1.0)).rgb
        : uBackdropColor;

    if (uMode == 1) {
        // FLAT MODE: Sharp watertight irregular triangular glass shards across the frame
        float freq = clamp(uShardDensity, 4.0, 28.0) * 0.42;
        float a = fract(uSeed * 0.173) * 3.14159 + 0.37;
        float caR = cos(a);
        float saR = sin(a);
        mat2 rot = mat2(caR, -saR, saR, caR);
        mat2 invRot = mat2(caR, saR, -saR, caR);
        vec2 stretch = vec2(1.0, 1.24);
        vec2 p = (rot * (vGlobalUv * aspectScale)) * stretch * freq;
        vec2 baseCell = floor(p);

        float crackGrid = 1.0;
        vec2 bevelGrad = vec2(0.0, 1.0);
        vec2 shardRnd = vec2(0.5);
        bool found = false;

        for (int dy = -1; dy <= 1 && !found; ++dy) {
            for (int dx = -1; dx <= 1 && !found; ++dx) {
                vec2 cid = baseCell + vec2(float(dx), float(dy));
                vec2 v00 = flatGridVertex(cid, uSeed, varAmt);
                vec2 v10 = flatGridVertex(cid + vec2(1.0, 0.0), uSeed, varAmt);
                vec2 v01 = flatGridVertex(cid + vec2(0.0, 1.0), uSeed, varAmt);
                vec2 v11 = flatGridVertex(cid + vec2(1.0, 1.0), uSeed, varAmt);

                bool splitMain = hash22(cid * 4.3 + vec2(uSeed * 0.51, 9.1)).x > 0.5;
                vec2 t0a = v00;
                vec2 t0b = v10;
                vec2 t0c = splitMain ? v11 : v01;
                vec2 t1a = splitMain ? v00 : v10;
                vec2 t1b = v11;
                vec2 t1c = v01;

                float dE;
                vec2 nE;
                if (testTriangle(p, t0a, t0b, t0c, dE, nE)) {
                    crackGrid = dE;
                    bevelGrad = normalize(invRot * nE);
                    shardRnd = hash22(cid * 13.1 + vec2(3.7, uSeed * 0.23));
                    found = true;
                } else if (testTriangle(p, t1a, t1b, t1c, dE, nE)) {
                    crackGrid = dE;
                    bevelGrad = normalize(invRot * nE);
                    shardRnd = hash22(cid * 13.1 + vec2(31.7, uSeed * 0.23));
                    found = true;
                }
            }
        }

        float crackWorld = crackGrid / max(freq * 1.10, 1.0);
        vec2 tiltNormal = (shardRnd - 0.5) * 2.0;
        vec2 shardOffset = tiltNormal * 0.024 * clamp(uShiftStrength, 0.0, 1.0) * (0.45 + 0.55 * depthAmt);
        vec2 refractedUv = clamp(vGlobalUv + shardOffset, 0.0, 1.0);

        float dispersion = 0.0024 * clamp(uShiftStrength, 0.0, 1.0) * depthAmt;
        vec3 shardColor = vec3(
            texture(uSourceTex, globalToSourceUv(refractedUv + bevelGrad * dispersion)).r,
            texture(uSourceTex, globalToSourceUv(refractedUv)).g,
            texture(uSourceTex, globalToSourceUv(refractedUv - bevelGrad * dispersion)).b
        );
        vec3 glassN = normalize(vec3(tiltNormal * depthAmt * 0.72, 1.0));
        float spec = pow(max(dot(glassN, normalize(vec3(-0.4, -0.5, 0.76))), 0.0), 7.0);
        shardColor += vec3(0.10, 0.12, 0.15) * spec * depthAmt;
        shardColor *= (0.94 + 0.12 * shardRnd.x * depthAmt);

        float highlight = clamp(uCrackHighlight, 0.0, 1.0);
        float lineW = pxWorld * 1.35;
        float crackCore = 1.0 - smoothstep(lineW * 0.35, lineW * 1.45, crackWorld);
        float bevelLit = max(dot(bevelGrad, normalize(vec2(-0.55, -0.83))), 0.0) * 0.72 + 0.28;
        float glint = (1.0 - smoothstep(0.0, lineW * 1.5, abs(crackWorld - lineW * 1.4))) * bevelLit;

        vec3 finalCol = mix(shardColor, shardColor * 0.25, crackCore * (0.55 + 0.38 * highlight));
        finalCol += vec3(0.94, 0.97, 1.0) * glint * highlight * 0.92;
        fragColor = vec4(mix(origColor, clamp(finalCol, 0.0, 1.0), effectMask), 1.0);
        return;
    }

    // RADIAL (0): True 2D Cartesian triangulated glass craters with optional Gap & Breakaway (uGapSpread > 0)
    int impCount = clamp(uImpactCount, 1, MAX_IMPACTS);
    float baseRadius = clamp(uImpactRadius, 0.14, 1.30);
    float spread = clamp(uGapSpread, 0.0, 1.0);
    bool breakawayActive = spread > 0.005;

    bool anyHit = false;
    bool shardBrokenAway = false;
    float bestNormR = 999.0;
    float bestCrackWorld = 999.0;
    float bestCrackStr = 0.0;
    float bestRefractFade = 0.0;
    float nearestImpactDistNorm = 999.0;
    vec2 bestShardRnd = vec2(0.5);
    vec2 bestBevelGrad = vec2(0.0, 1.0);
    vec2 bestBlastDir = vec2(0.0);

    for (int i = 0; i < MAX_IMPACTS; ++i) {
        if (i >= impCount) break;
        vec2 ipos = uImpactPoints[i].xy;
        float maxR = baseRadius * max(uImpactPoints[i].z, 0.35);
        vec2 delta = (vGlobalUv - ipos) * aspectScale;
        nearestImpactDistNorm = min(nearestImpactDistNorm, length(delta) / max(maxR, 0.001));

        bool hit;
        float cw;
        float cStr;
        float rFade;
        float nr;
        vec2 sr;
        vec2 sc;
        vec2 cn;
        evaluateTriCrater(delta, maxR, uShardDensity, varAmt, uSeed * 0.17 + float(i) * 5.31, hit, cw, cStr, rFade, nr, sr, sc, cn);

        if (hit) {
            anyHit = true;
            if (breakawayActive && rFade > 0.5) {
                // Whole sharp inner glass panes drop out cleanly along their straight edges
                float holeNorm = 0.12 + 0.44 * spread;
                float looseBand = holeNorm + 0.20 * spread;
                if (nr < holeNorm || (nr < looseBand && sr.x < (0.20 + 0.52 * spread))) {
                    shardBrokenAway = true;
                }
            }
            if (nr < bestNormR) {
                bestNormR = nr;
                bestCrackWorld = cw;
                bestCrackStr = cStr;
                bestRefractFade = rFade;
                bestShardRnd = sr;
                bestBevelGrad = cn;
                float sl = max(length(sc), 1e-4);
                bestBlastDir = sc / sl;
            }
        }
    }

    if (!anyHit) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    if (breakawayActive && shardBrokenAway) {
        fragColor = vec4(mix(origColor, backdropCol, effectMask), 1.0);
        return;
    }

    // Per-shard tilted refraction & specular plane lighting (fades smoothly to 0 in outer starburst tips)
    vec2 tiltNormal = (bestShardRnd - 0.5) * 2.0;
    float proxBoost = (1.0 - smoothstep(0.35, 1.05, bestNormR) * 0.45) * bestRefractFade;
    vec2 shardOffset = tiltNormal * 0.028 * clamp(uShiftStrength, 0.0, 1.0) * (0.45 + 0.55 * depthAmt) * proxBoost;
    if (breakawayActive) {
        shardOffset += bestBlastDir * (0.032 * spread * proxBoost) / aspectScale;
    }
    vec2 refractedUv = clamp(vGlobalUv + shardOffset, 0.0, 1.0);

    float dispersion = 0.0028 * clamp(uShiftStrength, 0.0, 1.0) * depthAmt * proxBoost;
    vec3 shardColor = vec3(
        texture(uSourceTex, globalToSourceUv(refractedUv + bestBevelGrad * dispersion)).r,
        texture(uSourceTex, globalToSourceUv(refractedUv)).g,
        texture(uSourceTex, globalToSourceUv(refractedUv - bestBevelGrad * dispersion)).b
    );

    vec3 glassN = normalize(vec3(tiltNormal * depthAmt * 0.78 * bestRefractFade, 1.0));
    float spec = pow(max(dot(glassN, normalize(vec3(-0.4, -0.5, 0.76))), 0.0), 6.0);
    shardColor += vec3(0.12, 0.14, 0.18) * spec * depthAmt * bestRefractFade;
    shardColor *= mix(1.0, 0.93 + 0.14 * bestShardRnd.x * depthAmt, bestRefractFade);

    float highlight = clamp(uCrackHighlight, 0.0, 1.0);
    float lineW = pxWorld * 1.40;

    if (breakawayActive && bestRefractFade > 0.5) {
        float gapW = pxWorld * (1.2 + 5.0 * spread * proxBoost);
        float gapAlpha = smoothstep(gapW * 0.55, gapW * 1.20, bestCrackWorld);
        float bevelRim = (1.0 - smoothstep(gapW * 0.85, gapW * 2.35, bestCrackWorld)) * gapAlpha;
        float bevelLit = max(dot(bestBevelGrad, normalize(vec2(-0.55, -0.83))), 0.0) * 0.75 + 0.25;
        vec3 rimShard = clamp(shardColor + vec3(0.92, 0.96, 1.0) * bevelRim * bevelLit * highlight * 0.90, 0.0, 1.0);
        vec3 finalCol = mix(backdropCol, rimShard, gapAlpha);
        fragColor = vec4(mix(origColor, finalCol, effectMask), 1.0);
        return;
    }

    // Crisp dark fracture core + bright silver-white glass thickness glint + frosted impact pinpoint
    float crackCore = (1.0 - smoothstep(lineW * 0.35, lineW * 1.45, bestCrackWorld)) * bestCrackStr;
    float bevelLit = max(dot(bestBevelGrad, normalize(vec2(-0.55, -0.83))), 0.0) * 0.75 + 0.25;
    float thicknessGlint = (1.0 - smoothstep(0.0, lineW * 1.55, abs(bestCrackWorld - lineW * 1.45))) * bevelLit * bestCrackStr;
    float impactFrost = exp(-nearestImpactDistNorm * 16.0) * (0.45 + 0.55 * highlight) * 0.78;

    vec3 finalCol = mix(shardColor, shardColor * 0.22, crackCore * (0.60 + 0.38 * highlight));
    finalCol += vec3(0.94, 0.97, 1.0) * (thicknessGlint * highlight * 0.95 + impactFrost);
    finalCol = clamp(finalCol, 0.0, 1.0);

    fragColor = vec4(mix(origColor, finalCol, effectMask), 1.0);
}
