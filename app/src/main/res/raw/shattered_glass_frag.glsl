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

float hash21(vec2 p) {
    p = fract(p * vec2(127.1, 311.7));
    p += dot(p, p + 34.5);
    return fract(p.x * p.y);
}

// Evaluate Voronoi returning vec4(d1, d2, rndX, rndY)
vec4 voronoi2D(vec2 p, float jitter) {
    vec2 ip = floor(p);
    vec2 fp = fract(p);
    float d1 = 8.0;
    float d2 = 8.0;
    vec2 bestRnd = vec2(0.5);

    for (int y = -1; y <= 1; ++y) {
        for (int x = -1; x <= 1; ++x) {
            vec2 nb = vec2(float(x), float(y));
            vec2 cell = ip + nb;
            vec2 rnd = hash22(cell);
            vec2 diff = nb + mix(vec2(0.5), 0.08 + 0.84 * rnd, jitter) - fp;
            float d = length(diff);
            if (d < d1) {
                d2 = d1;
                d1 = d;
                bestRnd = rnd;
            } else if (d < d2) {
                d2 = d;
            }
        }
    }
    return vec4(d1, d2, bestRnd);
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
    vec2 bevelGrad = vec2(0.0);

    if (uMode == 0) {
        // RADIAL MODE: Irregular angular fracture wedges + non-uniform spiderweb rings around uImpactPoint
        vec2 delta = (vGlobalUv - uImpactPoint) * aspectScale;
        float r = max(length(delta), 0.002);
        float ang = atan(delta.y, delta.x);

        float radialFreq = clamp(uShardDensity, 4.0, 28.0);
        // Domain-warp angle slightly with distance so radial crack lines bend organically
        float angWarp = sin(ang * 5.0 + log(r + 0.2) * 3.0) * 0.14 * varAmt;
        float angNorm = (ang + angWarp) / 6.2831853 + 0.5;

        // Expanding spiderweb ring spacing further from impact
        float radialCoord = pow(r, 0.55) * radialFreq * 0.72;
        vec2 polarP = vec2(radialCoord, angNorm * radialFreq);
        vec2 ip = floor(polarP);
        vec2 fp = fract(polarP);

        float d1 = 8.0;
        float d2 = 8.0;
        vec2 bestDir = vec2(0.0);

        for (int y = -1; y <= 1; ++y) {
            for (int x = -1; x <= 1; ++x) {
                vec2 nb = vec2(float(x), float(y));
                float wrappedY = mod(ip.y + nb.y + radialFreq, radialFreq);
                vec2 cell = vec2(ip.x + nb.x, wrappedY);
                vec2 rnd = hash22(cell + vec2(uSeed * 0.17));
                vec2 diff = nb + mix(vec2(0.5), 0.10 + 0.80 * rnd, 0.45 + 0.55 * varAmt) - fp;
                float d = length(diff);
                if (d < d1) {
                    d2 = d1;
                    d1 = d;
                    shardRnd = rnd;
                    bestDir = diff;
                } else if (d < d2) {
                    d2 = d;
                }
            }
        }
        crackDist = d2 - d1;
        bevelGrad = normalize(bestDir + vec2(1e-4));
    } else {
        // FLAT MODE: Two-scale irregular Voronoi + angular stress cleavage (zero radial center)
        float freq = clamp(uShardDensity, 4.0, 28.0) * 0.68;
        vec2 seedOff = vec2(uSeed * 1.37, uSeed * 2.13);

        // Slight anisotropic rotation + shear creates sharp flat glass plates instead of round bubbles
        float a = 0.48;
        mat2 rot = mat2(cos(a), -sin(a), sin(a), cos(a));
        vec2 pBase = (rot * (vGlobalUv * aspectScale)) * vec2(1.0, 1.28) * freq + seedOff;

        vec4 primary = voronoi2D(pBase, 0.55 + 0.45 * varAmt);
        vec4 secondary = voronoi2D(pBase * 2.15 + vec2(17.3, 9.1), 0.90);

        float primaryEdge = primary.y - primary.x;
        float secondaryEdge = secondary.y - secondary.x;

        // Subdivide large shards selectively based on primary cell hash & variation
        float splitMask = step(1.0 - varAmt * 0.72, primary.z);
        crackDist = mix(primaryEdge, min(primaryEdge, secondaryEdge * 0.85), splitMask);
        shardRnd = mix(primary.zw, secondary.zw, splitMask * 0.65);

        // Add diagonal planar stress cleavage lines across clusters of shards
        float stressCoord = (pBase.x * 0.62 + pBase.y * 0.78) * 0.42 + hash21(floor(pBase * 0.5)) * 0.8;
        float stressDist = abs(fract(stressCoord) - 0.5) * 2.0;
        float stressLine = stressDist * mix(1.4, 0.35, varAmt);
        crackDist = min(crackDist, stressLine);
        bevelGrad = normalize(shardRnd - 0.5 + vec2(1e-4));
    }

    // 3D glass shard tilt & refractive UV displacement
    vec2 tiltNormal = (shardRnd - 0.5) * 2.0;
    vec2 shardOffset = tiltNormal * 0.038 * clamp(uShiftStrength, 0.0, 1.0) * (0.45 + 0.55 * depthAmt);
    vec2 refractedUv = clamp(vGlobalUv + shardOffset, 0.0, 1.0);

    float dispersion = 0.0032 * clamp(uShiftStrength, 0.0, 1.0) * depthAmt;
    float cr = texture(uSourceTex, globalToSourceUv(refractedUv + bevelGrad * dispersion)).r;
    float cg = texture(uSourceTex, globalToSourceUv(refractedUv)).g;
    float cb = texture(uSourceTex, globalToSourceUv(refractedUv - bevelGrad * dispersion)).b;
    vec3 shardColor = vec3(cr, cg, cb);

    // Subtle glass-plane specular glare based on shard tilt normal
    float glare = max(dot(normalize(vec3(tiltNormal * depthAmt, 1.4)), normalize(vec3(-0.45, -0.55, 0.7))), 0.0);
    shardColor += vec3(0.08, 0.09, 0.11) * pow(glare, 4.0) * depthAmt;
    shardColor *= (0.94 + 0.10 * shardRnd.x * depthAmt);

    // Realistic double-edge glass fracture (dark internal shadow + bright bevel glint)
    float highlight = clamp(uCrackHighlight, 0.0, 1.0);
    float outerCrack = 1.0 - smoothstep(0.014, 0.048, crackDist);
    float innerGlint = 1.0 - smoothstep(0.004, 0.020, abs(crackDist - 0.018));
    shardColor = mix(shardColor, vec3(0.05, 0.06, 0.08), outerCrack * highlight * 0.72);
    shardColor = mix(shardColor, vec3(0.95, 0.98, 1.00), innerGlint * highlight * 0.88);

    fragColor = vec4(mix(origColor, clamp(shardColor, 0.0, 1.0), effectMask), 1.0);
}
