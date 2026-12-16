#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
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

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 gUv) {
    if (uUseLocalSource == 0) return clamp(gUv, 0.0, 1.0);
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.0, 1.0);
}

vec2 hash22(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xx + p3.yz) * p3.zy);
}

// Exact perpendicular-bisector Euclidean Voronoi for crisp straight polygon glass shards.
void voronoiExact(
    vec2 p,
    float jitter,
    out float edgeDist,
    out vec2 bestRel,
    out vec2 bestRnd,
    out vec2 edgeNormal
) {
    vec2 ip = floor(p);
    vec2 fp = fract(p);

    float minD2 = 16.0;
    vec2 bestOffset = vec2(0.0);
    vec2 bestNb = vec2(0.0);
    bestRnd = vec2(0.5);

    for (int y = -1; y <= 1; ++y) {
        for (int x = -1; x <= 1; ++x) {
            vec2 nb = vec2(float(x), float(y));
            vec2 rnd = hash22(ip + nb);
            vec2 diff = nb + mix(vec2(0.5), 0.10 + 0.80 * rnd, jitter) - fp;
            float d2 = dot(diff, diff);
            if (d2 < minD2) {
                minD2 = d2;
                bestOffset = diff;
                bestNb = nb;
                bestRnd = rnd;
            }
        }
    }

    bestRel = -bestOffset; // vector from closest site to fragment p
    edgeDist = 8.0;
    edgeNormal = vec2(0.0, 1.0);

    for (int y = -1; y <= 1; ++y) {
        for (int x = -1; x <= 1; ++x) {
            vec2 nb = vec2(float(x), float(y));
            if (abs(nb.x - bestNb.x) < 0.5 && abs(nb.y - bestNb.y) < 0.5) continue;
            vec2 rnd = hash22(ip + nb);
            vec2 diff = nb + mix(vec2(0.5), 0.10 + 0.80 * rnd, jitter) - fp;
            vec2 toOther = diff - bestOffset;
            float len = length(toOther);
            if (len > 1e-4) {
                vec2 n = toOther / len;
                float d = dot(0.5 * (bestOffset + diff), n);
                if (d < edgeDist) {
                    edgeDist = d;
                    edgeNormal = n;
                }
            }
        }
    }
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

    float crackDist = 1.0;
    vec2 shardRnd = vec2(0.5);
    vec2 bevelGrad = vec2(0.0, 1.0);

    if (uMode == 0) {
        // RADIAL MODE: Irregular angular fracture wedges + spiderweb rings around uImpactPoint
        vec2 delta = (vGlobalUv - uImpactPoint) * aspectScale;
        float r = max(length(delta), 0.002);
        float ang = (abs(delta.x) + abs(delta.y) > 1e-6) ? atan(delta.y, delta.x) : 0.0;

        // Integer angular bin count eliminates any fractional-density seam along -PI
        float radialFreq = clamp(uShardDensity, 4.0, 28.0);
        float angularBins = max(floor(radialFreq + 0.5), 4.0);
        float angWarp = sin(ang * 4.0 + log(r + 0.25) * 2.5) * 0.12 * varAmt;
        float angNorm = fract((ang + angWarp) / 6.2831853 + 1.0);

        float radialCoord = pow(r, 0.56) * radialFreq * 0.72;
        vec2 polarP = vec2(radialCoord, angNorm * angularBins);
        vec2 ip = floor(polarP);
        vec2 fp = fract(polarP);

        float minD2 = 16.0;
        vec2 bestOffset = vec2(0.0);
        vec2 bestNb = vec2(0.0);
        float jitter = 0.42 + 0.50 * varAmt;

        for (int y = -1; y <= 1; ++y) {
            for (int x = -1; x <= 1; ++x) {
                vec2 nb = vec2(float(x), float(y));
                float wrappedY = mod(ip.y + nb.y + angularBins, angularBins);
                vec2 cell = vec2(ip.x + nb.x, wrappedY);
                vec2 rnd = hash22(cell + vec2(uSeed * 0.17));
                vec2 diff = nb + mix(vec2(0.5), 0.10 + 0.80 * rnd, jitter) - fp;
                float d2 = dot(diff, diff);
                if (d2 < minD2) {
                    minD2 = d2;
                    bestOffset = diff;
                    bestNb = nb;
                    shardRnd = rnd;
                }
            }
        }

        crackDist = 8.0;
        for (int y = -1; y <= 1; ++y) {
            for (int x = -1; x <= 1; ++x) {
                vec2 nb = vec2(float(x), float(y));
                if (abs(nb.x - bestNb.x) < 0.5 && abs(nb.y - bestNb.y) < 0.5) continue;
                float wrappedY = mod(ip.y + nb.y + angularBins, angularBins);
                vec2 cell = vec2(ip.x + nb.x, wrappedY);
                vec2 rnd = hash22(cell + vec2(uSeed * 0.17));
                vec2 diff = nb + mix(vec2(0.5), 0.10 + 0.80 * rnd, jitter) - fp;
                vec2 toOther = diff - bestOffset;
                float len = length(toOther);
                if (len > 1e-4) {
                    vec2 n = toOther / len;
                    float d = dot(0.5 * (bestOffset + diff), n);
                    if (d < crackDist) {
                        crackDist = d;
                        bevelGrad = n;
                    }
                }
            }
        }
    } else {
        // FLAT MODE: Clean exact-distance irregular Voronoi + shard-local internal cleavage splits
        float freq = clamp(uShardDensity, 4.0, 28.0) * 0.62;
        vec2 seedOff = vec2(uSeed * 1.37, uSeed * 2.13);

        // Seed-varied rotation angle prevents axis-aligned banding
        float a = fract(uSeed * 0.173) * 3.14159 + 0.37;
        float ca = cos(a);
        float sa = sin(a);
        mat2 rot = mat2(ca, -sa, sa, ca);
        vec2 pBase = (rot * (vGlobalUv * aspectScale)) * vec2(1.0, 1.18) * freq + seedOff;

        float primaryEdge;
        vec2 primaryRel;
        vec2 primaryRnd;
        vec2 primaryNormal;
        voronoiExact(pBase, 0.62 + 0.36 * varAmt, primaryEdge, primaryRel, primaryRnd, primaryNormal);

        crackDist = primaryEdge;
        shardRnd = primaryRnd;
        bevelGrad = primaryNormal;

        // Shard-local straight internal cleavage cut (terminates strictly at each shard's border)
        if (varAmt > 0.05 && primaryRnd.x > (1.0 - varAmt * 0.78)) {
            float cutAngle = primaryRnd.y * 6.2831853;
            vec2 cutN = vec2(cos(cutAngle), sin(cutAngle));
            float cutShift = (primaryRnd.x - 0.5) * 0.24;
            float signedCut = dot(primaryRel, cutN) - cutShift;
            float cutDist = abs(signedCut);
            if (cutDist < crackDist) {
                crackDist = cutDist;
                bevelGrad = (signedCut >= 0.0) ? cutN : -cutN;
            }
            float halfId = step(0.0, signedCut);
            shardRnd = hash22(primaryRnd * 19.7 + vec2(halfId * 11.3, uSeed * 0.13));
        }

        // Secondary finer splinter clusters on high-variation shards (distance rescaled to primary space)
        if (varAmt > 0.30 && primaryRnd.y > (1.12 - varAmt * 0.65)) {
            float subScale = 1.95;
            float secEdge;
            vec2 secRel;
            vec2 secRnd;
            vec2 secNormal;
            voronoiExact(pBase * subScale + vec2(17.3, 9.1), 0.88, secEdge, secRel, secRnd, secNormal);
            float rescaledSec = secEdge / subScale;
            if (rescaledSec < crackDist) {
                crackDist = rescaledSec;
                bevelGrad = secNormal;
            }
            shardRnd = mix(shardRnd, secRnd, 0.72);
        }
    }

    // Clean tilted glass refraction preserving original photo colors
    vec2 tiltNormal = (shardRnd - 0.5) * 2.0;
    vec2 shardOffset = tiltNormal * 0.028 * clamp(uShiftStrength, 0.0, 1.0) * (0.45 + 0.55 * depthAmt);
    vec2 refractedUv = clamp(vGlobalUv + shardOffset, 0.0, 1.0);

    float dispersion = 0.0024 * clamp(uShiftStrength, 0.0, 1.0) * depthAmt;
    float cr = texture(uSourceTex, globalToSourceUv(refractedUv + bevelGrad * dispersion)).r;
    float cg = texture(uSourceTex, globalToSourceUv(refractedUv)).g;
    float cb = texture(uSourceTex, globalToSourceUv(refractedUv - bevelGrad * dispersion)).b;
    vec3 shardColor = vec3(cr, cg, cb);

    // Subtle realistic glass-plane tilt glare
    float glare = max(dot(normalize(vec3(tiltNormal * depthAmt, 1.6)), normalize(vec3(-0.45, -0.55, 0.7))), 0.0);
    shardColor += vec3(0.07, 0.08, 0.10) * pow(glare, 5.0) * depthAmt;
    shardColor *= (0.96 + 0.07 * shardRnd.x * depthAmt);

    // Resolution-independent anti-aliased crisp thin glass fracture + directional specular bevel glint
    // Analytic pixel width avoids divergent fwidth() after the early-return mask branch.
    float highlight = clamp(uCrackHighlight, 0.0, 1.0);
    float pxWidth = max(clamp(uShardDensity, 4.0, 28.0) * 0.72 / minDim, 0.0025);
    float coreWidth = pxWidth * 1.15;
    float glintOffset = pxWidth * 1.35;

    float crackCore = 1.0 - smoothstep(coreWidth * 0.35, coreWidth * 1.65, crackDist);
    float bevelLit = max(dot(bevelGrad, normalize(vec2(-0.6, -0.8))), 0.0) * 0.75 + 0.25;
    float crackGlint = (1.0 - smoothstep(0.0, pxWidth * 1.45, abs(crackDist - glintOffset))) * bevelLit;

    shardColor = mix(shardColor, vec3(0.08, 0.09, 0.11), crackCore * highlight * 0.58);
    shardColor = mix(shardColor, vec3(0.95, 0.98, 1.00), crackGlint * highlight * 0.80);

    fragColor = vec4(mix(origColor, clamp(shardColor, 0.0, 1.0), effectMask), 1.0);
}

