#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform int uPalette;        // 0 = PHOTO_SYNTHETIC, 1 = ANALYTICAL_OCHRE
uniform float uFacetSize;    // 0.03 .. 0.16
uniform float uFractureShift;// 0.0 .. 1.0
uniform float uAngleJitter;  // 0.0 .. 1.0
uniform float uEdgeInk;      // 0.0 .. 1.0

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

    float cellScale = 1.0 / max(uFacetSize, 0.02);
    vec2 p = vGlobalUv * aspectScale * cellScale;
    vec2 ip = floor(p);
    vec2 fp = fract(p);

    // 2nd-nearest Voronoi distance gives crisp geometric facet edges
    float d1 = 8.0;
    float d2 = 8.0;
    vec2 bestCell = ip;
    vec2 bestRnd = vec2(0.5);

    for (int y = -1; y <= 1; ++y) {
        for (int x = -1; x <= 1; ++x) {
            vec2 neighbor = vec2(float(x), float(y));
            vec2 cellId = ip + neighbor;
            vec2 rnd = hash22(cellId);
            vec2 diff = neighbor + (0.12 + 0.76 * rnd) - fp;
            // Manhattan/Chebyshev blend gives angular Cubist planes rather than round cells
            float d = mix(length(diff), max(abs(diff.x), abs(diff.y)) * 1.15, 0.45);
            if (d < d1) {
                d2 = d1;
                d1 = d;
                bestCell = cellId;
                bestRnd = rnd;
            } else if (d < d2) {
                d2 = d;
            }
        }
    }

    vec2 cellCenterUv = (bestCell + 0.12 + 0.76 * bestRnd) / (aspectScale * cellScale);
    vec2 rel = vGlobalUv - cellCenterUv;

    float rotAngle = (bestRnd.x - 0.5) * 1.2 * clamp(uAngleJitter, 0.0, 1.0);
    float c = cos(rotAngle);
    float s = sin(rotAngle);
    vec2 rotRel = vec2(rel.x * c - rel.y * s, rel.x * s + rel.y * c);

    vec2 shift = (bestRnd - 0.5) * uFacetSize * 1.15 * clamp(uFractureShift, 0.0, 1.0);
    vec2 sampleUv = clamp(cellCenterUv + rotRel * 0.72 + shift, 0.0, 1.0);
    vec3 sampled = texture(uSourceTex, globalToSourceUv(sampleUv)).rgb;

    // Subtle per-plane tonal bevel / value shift
    float planeShade = 1.0 + (bestRnd.y - 0.5) * 0.22;
    vec3 cubistColor;
    if (uPalette == 1) {
        // ANALYTICAL_OCHRE: Braque/Picasso ochre, slate, umber, warm ivory
        float lum = dot(sampled, vec3(0.2126, 0.7152, 0.0722));
        vec3 darkUmber = vec3(0.14, 0.12, 0.10);
        vec3 slate = vec3(0.36, 0.41, 0.44);
        vec3 ochre = vec3(0.73, 0.56, 0.31);
        vec3 ivory = vec3(0.89, 0.85, 0.76);
        vec3 analytical = (lum < 0.30)
            ? mix(darkUmber, slate, lum / 0.30)
            : (lum < 0.65)
                ? mix(slate, ochre, (lum - 0.30) / 0.35)
                : mix(ochre, ivory, (lum - 0.65) / 0.35);
        cubistColor = mix(sampled, analytical, 0.82) * planeShade;
    } else {
        cubistColor = sampled * planeShade;
    }

    // Crisp charcoal facet borders
    float edge = 1.0 - smoothstep(0.012, 0.055, d2 - d1);
    cubistColor = mix(cubistColor, vec3(0.08, 0.07, 0.06), edge * clamp(uEdgeInk, 0.0, 1.0) * 0.82);

    cubistColor = clamp(cubistColor, 0.0, 1.0);
    fragColor = vec4(mix(origColor, cubistColor, effectMask), 1.0);
}
