#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform sampler2D uBlurredTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform float uFrostDensity;
uniform float uCrystalScale;
uniform float uEdgeCreep;
uniform float uGlassBlur;
uniform float uIceRefraction;
uniform float uCrystalSparkle;
uniform float uIceTint;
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

float valueNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    float a = hash12(i);
    float b = hash12(i + vec2(1.0, 0.0));
    float c = hash12(i + vec2(0.0, 1.0));
    float d = hash12(i + vec2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float ridgedFbm(vec2 p) {
    float acc = 0.0;
    float amp = 0.55;
    mat2 rot = mat2(0.80, 0.60, -0.60, 0.80);
    for (int i = 0; i < 4; ++i) {
        float n = 1.0 - abs(valueNoise(p) * 2.0 - 1.0);
        acc += n * n * amp;
        p = rot * p * 2.12 + vec2(1.7, 9.2);
        amp *= 0.52;
    }
    return acc;
}

// Voronoi crystal facets: returns vec4(facetNormal.xy, edgeRidge, cellRand)
vec4 voronoiCrystal(vec2 p, float seedOff) {
    vec2 ip = floor(p);
    vec2 fp = fract(p);
    float d1 = 8.0;
    float d2 = 8.0;
    vec2 bestVec = vec2(0.0);
    float bestRnd = 0.5;

    for (int y = -1; y <= 1; ++y) {
        for (int x = -1; x <= 1; ++x) {
            vec2 nb = vec2(float(x), float(y));
            vec2 cell = ip + nb;
            vec2 rnd = hash22(cell + vec2(seedOff, seedOff * 0.61));
            vec2 v = nb + 0.14 + 0.72 * rnd - fp;
            float d = dot(v, v);
            if (d < d1) {
                d2 = d1;
                d1 = d;
                bestVec = v;
                bestRnd = rnd.x;
            } else if (d < d2) {
                d2 = d;
            }
        }
    }
    float edge = clamp(sqrt(d2) - sqrt(d1), 0.0, 1.0);
    float ridge = 1.0 - smoothstep(0.0, 0.22, edge);
    vec2 norm = normalize(bestVec + vec2(1e-4)) * clamp(sqrt(d1) * 1.4, 0.0, 1.0);
    return vec4(norm, ridge, bestRnd);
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

    float scaleFreq = mix(28.0, 9.0, clamp(uCrystalScale, 0.15, 1.0));
    float dens = clamp(uFrostDensity, 0.15, 1.0);
    float creep = clamp(uEdgeCreep, 0.0, 1.0);

    // Organic fern-like dendrite ridges
    vec2 warp = vec2(
        valueNoise(uvAspect * 5.2 + vec2(uSeed * 0.31, 4.1)),
        valueNoise(uvAspect * 5.2 + vec2(11.3, uSeed * 0.47))
    ) - 0.5;
    float dendrites = ridgedFbm(uvAspect * (scaleFreq * 0.42) + warp * 1.35 + vec2(uSeed * 0.17));

    // Two-octave Voronoi ice facets (coarse ice plates + fine hoarfrost crystals)
    vec4 coarse = voronoiCrystal(uvAspect * scaleFreq + warp * 0.65, uSeed);
    vec4 fine = voronoiCrystal(uvAspect * (scaleFreq * 2.45) - warp * 0.4, uSeed + 57.0);

    // Edge-creeping winter window frame mask (0 = full frosted pane, 1 = creeps inward from edges)
    vec2 distToEdge = min(vGlobalUv, 1.0 - vGlobalUv);
    float edgeProx = 1.0 - clamp(min(distToEdge.x, distToEdge.y) * 2.0, 0.0, 1.0);
    float noisyEdge = edgeProx + (dendrites - 0.45) * 0.58 + (coarse.z - 0.35) * 0.22;
    float frameMask = smoothstep(mix(0.18, 0.62, creep), mix(0.55, 0.92, creep), noisyEdge);
    float frostCoverage = mix(1.0, frameMask, creep);
    frostCoverage = clamp(frostCoverage * (0.55 + 0.65 * dens), 0.0, 1.0);

    // Combined crystal micro-facet normal
    vec2 facetNormal = coarse.xy * 0.68 + fine.xy * 0.32;
    float iceRefr = clamp(uIceRefraction, 0.0, 1.0) * 0.024 * frostCoverage;
    vec2 refrUv = clamp(vGlobalUv + facetNormal * iceRefr, 0.001, 0.999);
    vec3 sharpRefr = texture(uSourceTex, globalToSourceUv(refrUv)).rgb;

    // Frosted optical diffusion behind ice crystals
    vec3 blurCol = (uHasBlur == 1) ? texture(uBlurredTex, clamp(vLocalUv, 0.001, 0.999)).rgb : sharpRefr;
    float blurMix = clamp(uGlassBlur, 0.0, 1.0) * frostCoverage;
    vec3 baseIce = mix(sharpRefr, blurCol, blurMix);

    // Translucent frost crystal scattering along ridges & dendrites (neutral white preserves photo hue)
    float ridgePattern = clamp(coarse.z * 0.52 + fine.z * 0.38 + dendrites * 0.55, 0.0, 1.25);
    float frostScatter = clamp(ridgePattern * dens * 0.42 * frostCoverage, 0.0, 0.68);
    vec3 frostWhite = vec3(0.96, 0.97, 0.99);
    vec3 frosted = mix(baseIce, max(baseIce, frostWhite * 0.88), frostScatter);

    // Crisp specular crystal sparkle glints
    float sparkleAmt = clamp(uCrystalSparkle, 0.0, 1.0);
    if (sparkleAmt > 0.001) {
        vec2 lightDir = normalize(vec2(-0.55, -0.75));
        float facetGlint = pow(max(dot(normalize(facetNormal + vec2(1e-4)), lightDir), 0.0), 10.0);
        float microGlint = smoothstep(0.84, 0.99, fine.w) * fine.z;
        float sparkle = (facetGlint * 0.38 + microGlint * 0.72) * frostCoverage * sparkleAmt;
        frosted += vec3(sparkle * 0.85);
    }

    // Optional glacial tint (0.0 by default so built-in presets preserve original colors)
    float tint = clamp(uIceTint, 0.0, 1.0);
    if (tint > 0.001) {
        vec3 glacial = frosted * vec3(0.84, 0.95, 1.08) + vec3(0.0, 0.03, 0.08) * frostCoverage;
        frosted = mix(frosted, glacial, tint * 0.75);
    }

    fragColor = vec4(mix(origColor, clamp(frosted, 0.0, 1.0), effectMask), 1.0);
}
