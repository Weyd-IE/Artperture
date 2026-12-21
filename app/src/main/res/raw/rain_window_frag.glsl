#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform sampler2D uBlurredTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform float uDensity;
uniform float uDropletSize;
uniform float uStreakLength;
uniform float uGlassFog;
uniform float uRefraction;
uniform float uHighlightIntensity;
uniform float uVariation;
uniform float uFlowPhase;
uniform float uSeed;
uniform int uHasBlur;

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

vec2 hash22(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xx + p3.yz) * p3.zy);
}

// Evaluates running teardrop + meandering gravity trail + trailing micro-beads
// Returns vec4(normalX, normalY, dropHeight, trailClear)
vec4 evalRunningLayer(vec2 uvAspect, float scale, float t, float seedOffset) {
    vec2 cellAspect = vec2(1.0, 0.34);
    vec2 p = uvAspect * scale * cellAspect;

    vec2 baseId = floor(p);
    vec2 baseF = fract(p);

    vec2 bestNorm = vec2(0.0);
    float bestHeight = 0.0;
    float bestTrail = 0.0;

    float varAmt = clamp(uVariation, 0.0, 1.0);
    float dropScale = mix(0.65, 1.38, clamp(uDropletSize, 0.2, 1.0));
    float densityCut = mix(0.18, 0.95, clamp(uDensity, 0.15, 1.0));
    float streakAmt = clamp(uStreakLength, 0.0, 1.0);

    for (int dy = -1; dy <= 1; ++dy) {
        for (int dx = -1; dx <= 1; ++dx) {
            vec2 nb = vec2(float(dx), float(dy));
            vec2 id = baseId + nb;
            vec2 rnd = hash22(id + vec2(seedOffset, seedOffset * 1.37));
            float rnd3 = hash12(id.yx + vec2(seedOffset * 2.13, 7.19));

            if (rnd.x > densityCut) continue;

            // Deterministic column scroll speed & vertical drop phase
            float speed = mix(0.22, 0.58, rnd.y);
            float colPhase = fract(rnd3 + t * speed * (0.25 + 0.75 * streakAmt));

            // Organic horizontal meander along the vertical track
            float trackY = (baseF.y - nb.y);
            float meander = sin((id.y + trackY) * (4.5 + 3.0 * rnd.x) + rnd3 * 6.28318) * 0.14 * varAmt;
            float dropX = mix(0.22, 0.78, rnd.x) + meander;
            float dropY = mix(0.15, 0.88, colPhase);

            // Vector from drop center to fragment in local isotropic units
            vec2 delta = (baseF - nb) - vec2(dropX, dropY);
            delta.y /= cellAspect.y;

            // Gravity teardrop shape: heavier bottom lobe (delta.y > 0), tapered top (delta.y < 0)
            float rad = mix(0.11, 0.21, rnd3 * varAmt + 0.5 * (1.0 - varAmt)) * dropScale;
            float shapeWarp = 1.0 + 0.14 * varAmt * sin(atan(delta.y, delta.x) * 3.0 + rnd.y * 6.28);
            float yStretch = (delta.y < 0.0) ? 1.48 : 0.88;
            vec2 shaped = vec2(delta.x, delta.y / yStretch) / (rad * shapeWarp);
            float r2 = dot(shaped, shaped);

            if (r2 < 1.0) {
                float h = sqrt(max(1.0 - r2, 0.0));
                if (h > bestHeight) {
                    bestHeight = h;
                    bestNorm = shaped * h;
                }
            }

            // Gravity trail wake above the drop head (delta.y < 0 in top-down UV)
            if (streakAmt > 0.02 && delta.y < 0.0) {
                float trailLen = mix(0.45, 2.35, streakAmt) * (0.65 + 0.65 * rnd.y);
                float along = -delta.y / max(trailLen, 0.001);
                if (along < 1.0) {
                    float wakeWidth = rad * mix(0.72, 0.22, along);
                    float dxAbs = abs(delta.x);
                    float wake = (1.0 - smoothstep(wakeWidth * 0.45, wakeWidth, dxAbs)) * (1.0 - along * along);
                    bestTrail = max(bestTrail, wake * (0.65 + 0.35 * streakAmt));

                    // Tiny trailing micro-beads left behind along the wake
                    float beadFreq = 5.5 + 3.0 * rnd.x;
                    float beadCell = fract(along * beadFreq);
                    float beadIdx = floor(along * beadFreq);
                    float beadHash = hash12(id + vec2(beadIdx * 3.7, seedOffset));
                    if (beadHash < 0.62) {
                        vec2 beadDelta = vec2(delta.x, (beadCell - 0.5) * (trailLen / beadFreq));
                        float beadRad = rad * mix(0.24, 0.42, beadHash) * (1.0 - along * 0.45);
                        vec2 bNorm = beadDelta / max(beadRad, 0.001);
                        float br2 = dot(bNorm, bNorm);
                        if (br2 < 1.0) {
                            float bh = sqrt(max(1.0 - br2, 0.0)) * 0.62;
                            if (bh > bestHeight) {
                                bestHeight = bh;
                                bestNorm = bNorm * bh;
                            }
                        }
                    }
                }
            }
        }
    }

    return vec4(bestNorm, bestHeight, bestTrail);
}

// Evaluates static irregular glass beads (medium or micro mist)
// Returns vec3(normalX, normalY, height)
vec3 evalStaticBeads(vec2 uvAspect, float scale, float densityFactor, float sizeFactor, float seedOffset) {
    vec2 p = uvAspect * scale;
    vec2 id = floor(p);
    vec2 f = fract(p);

    vec2 rnd = hash22(id + vec2(seedOffset, seedOffset * 0.71));
    float rnd3 = hash12(id.yx + vec2(seedOffset * 1.91, 13.7));
    if (rnd.x > densityFactor) return vec3(0.0);

    vec2 center = 0.22 + 0.56 * hash22(id + vec2(seedOffset + 5.3, 19.1));
    vec2 delta = f - center;

    float varAmt = clamp(uVariation, 0.0, 1.0);
    float ang = atan(delta.y, delta.x);
    float irregularity = 1.0 + 0.16 * varAmt * (sin(ang * 2.0 + rnd.y * 6.28) * 0.6 + cos(ang * 3.0 + rnd3 * 6.28) * 0.4);
    // Slight gravity sag on static beads
    vec2 sagged = vec2(delta.x, delta.y * (delta.y < 0.0 ? 0.90 : 1.08));
    float rad = mix(0.12, 0.28, rnd.y) * sizeFactor * irregularity;
    vec2 n = sagged / max(rad, 0.001);
    float r2 = dot(n, n);
    if (r2 >= 1.0) return vec3(0.0);

    float h = sqrt(max(1.0 - r2, 0.0));
    return vec3(n * h, h);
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
    vec2 aspect = uResolution / minDim;
    vec2 uvAspect = vGlobalUv * aspect;

    float sizeScale = mix(0.70, 1.35, clamp(uDropletSize, 0.2, 1.0));
    float dens = clamp(uDensity, 0.15, 1.0);

    // Layer 1: Primary running drops & gravity streaks
    vec4 run1 = evalRunningLayer(uvAspect, 7.5 / sizeScale, uFlowPhase, uSeed);
    // Layer 1b: Secondary smaller running drops for depth
    vec4 run2 = evalRunningLayer(uvAspect + vec2(0.37, 0.19), 12.5 / sizeScale, uFlowPhase * 0.82 + 3.1, uSeed + 41.0);

    // Layer 2: Medium static beads
    vec3 medBeads = evalStaticBeads(uvAspect + vec2(0.13, 0.41), 18.0 / sizeScale, mix(0.28, 0.85, dens), 0.95, uSeed + 83.0);
    // Layer 3: Micro condensation mist beads
    vec3 mistBeads = evalStaticBeads(uvAspect + vec2(0.61, 0.29), 42.0 / mix(0.85, 1.15, uDropletSize), mix(0.35, 0.92, dens), 0.78, uSeed + 137.0);

    // Combine highest droplet dome analytically
    vec2 dropNorm = run1.xy;
    float dropH = run1.z;
    if (run2.z * 0.88 > dropH) {
        dropH = run2.z * 0.88;
        dropNorm = run2.xy * 0.88;
    }
    if (medBeads.z * 0.78 > dropH) {
        dropH = medBeads.z * 0.78;
        dropNorm = medBeads.xy * 0.78;
    }
    if (mistBeads.z * 0.45 > dropH) {
        dropH = mistBeads.z * 0.45;
        dropNorm = mistBeads.xy * 0.45;
    }

    float trailClear = max(run1.w, run2.w * 0.85);
    float dropMask = smoothstep(0.02, 0.16, dropH);

    // Base glass: condensation fog cleared inside drops & along running trails
    vec3 blurColor = (uHasBlur == 1) ? texture(uBlurredTex, clamp(vLocalUv, 0.001, 0.999)).rgb : origColor;
    float clearFactor = max(dropMask, clamp(trailClear * 0.92, 0.0, 1.0));
    float fogAmt = clamp(uGlassFog, 0.0, 1.0) * (1.0 - clearFactor);
    vec3 glassBase = mix(origColor, blurColor, fogAmt);
    // Subtle neutral condensation light scatter (preserves original hue)
    glassBase = mix(glassBase, glassBase * 0.94 + vec3(0.06), fogAmt * 0.35);

    // Physical convex droplet lens refraction (samples sharp uSourceTex)
    float refrStr = clamp(uRefraction, 0.0, 1.0) * 0.048;
    vec2 refrUv = clamp(vGlobalUv - dropNorm * refrStr, 0.001, 0.999);
    vec2 disp = dropNorm * (refrStr * 0.08);
    vec3 refrColor = vec3(
        texture(uSourceTex, globalToSourceUv(refrUv + disp)).r,
        texture(uSourceTex, globalToSourceUv(refrUv)).g,
        texture(uSourceTex, globalToSourceUv(refrUv - disp)).b
    );

    // Subtle trail refraction along wet wake
    if (dropMask < 0.5 && trailClear > 0.05) {
        vec2 wakeUv = clamp(vGlobalUv + vec2(0.0, -0.0025 * trailClear * uRefraction), 0.001, 0.999);
        glassBase = mix(glassBase, texture(uSourceTex, globalToSourceUv(wakeUv)).rgb, trailClear * 0.45);
    }

    vec3 wetColor = mix(glassBase, refrColor, dropMask);

    // Wet Fresnel specular glint (upper-left key light) + bottom meniscus shadow rim
    float hi = clamp(uHighlightIntensity, 0.0, 1.0);
    if (dropMask > 0.01 && hi > 0.001) {
        vec3 N = normalize(vec3(dropNorm * 1.45, max(dropH, 0.15)));
        vec3 L = normalize(vec3(-0.48, -0.68, 0.55));
        vec3 H = normalize(L + vec3(0.0, 0.0, 1.0));
        float spec = pow(max(dot(N, H), 0.0), 28.0);
        float rim = pow(1.0 - max(N.z, 0.0), 2.4);
        float bottomMeniscus = smoothstep(0.15, 0.85, N.y) * rim;
        float topGlint = smoothstep(-0.15, -0.85, N.y) * rim;

        wetColor *= (1.0 - bottomMeniscus * 0.34 * hi * dropMask);
        wetColor += vec3(spec * 0.72 + topGlint * 0.24) * hi * dropMask;
    }

    fragColor = vec4(mix(origColor, clamp(wetColor, 0.0, 1.0), effectMask), 1.0);
}
