#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform int uMode;           // 0 = HARD_EDGE, 1 = FACETED
uniform int uPalette;        // 0 = PHOTO_SYNTHETIC, 1 = ANALYTICAL_OCHRE
uniform float uFacetSize;    // 0.03 .. 0.16
uniform float uFractureShift;// 0.0 .. 1.0
uniform float uAngleJitter;  // 0.0 .. 1.0
uniform float uEdgeInk;      // 0.0 .. 1.0
uniform float uPlaneShading; // 0.0 .. 1.0
uniform float uBrushTexture; // 0.0 .. 1.0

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

float luma(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

vec3 applyAnalyticalPalette(vec3 rgb, float rampFactor) {
    float lum = luma(rgb);
    vec3 darkUmber = vec3(0.14, 0.12, 0.10);
    vec3 slate = vec3(0.36, 0.41, 0.44);
    vec3 ochre = vec3(0.73, 0.56, 0.31);
    vec3 ivory = vec3(0.89, 0.85, 0.76);
    vec3 analytical = (lum < 0.30)
        ? mix(darkUmber, slate, lum / 0.30)
        : (lum < 0.65)
            ? mix(slate, ochre, (lum - 0.30) / 0.35)
            : mix(ochre, ivory, (lum - 0.65) / 0.35);
    return mix(rgb, analytical, 0.84) * rampFactor;
}

vec3 renderHardEdgeCubism(vec2 aspectScale, float minDim, vec3 origColor) {
    float cellScale = 1.0 / max(uFacetSize * 1.12, 0.025);
    vec2 p = vGlobalUv * aspectScale * cellScale;
    vec2 ip = floor(p);
    vec2 fp = fract(p);

    // Pure Euclidean L2 Voronoi yields 100% straight polygonal cleavage edges;
    // low jitter anchors planes around a rectilinear architectural rhythm like Picasso 1910
    float jitterAmt = mix(0.28, 0.68, clamp(uAngleJitter, 0.0, 1.0));
    float d1 = 8.0;
    float d2 = 8.0;
    vec2 bestCell = ip;
    vec2 bestCenter = vec2(0.5);
    vec2 bestRnd = vec2(0.5);

    for (int y = -1; y <= 1; ++y) {
        for (int x = -1; x <= 1; ++x) {
            vec2 neighbor = vec2(float(x), float(y));
            vec2 cellId = ip + neighbor;
            vec2 rnd = hash22(cellId);
            vec2 siteOffset = mix(vec2(0.5), rnd, jitterAmt);
            vec2 site = neighbor + siteOffset;
            float d = length(site - fp);
            if (d < d1) {
                d2 = d1;
                d1 = d;
                bestCell = cellId;
                bestCenter = siteOffset;
                bestRnd = rnd;
            } else if (d < d2) {
                d2 = d;
            }
        }
    }

    vec2 cellCenterGrid = bestCell + bestCenter;
    vec2 relGrid = p - cellCenterGrid;
    vec2 cellCenterUv = cellCenterGrid / (aspectScale * cellScale);

    // Local image gradient biases secondary straight diagonal cleavage angle
    vec2 texel = 2.0 / max(uResolution, vec2(1.0));
    float gX = luma(texture(uSourceTex, globalToSourceUv(cellCenterUv + vec2(texel.x, 0.0))).rgb)
             - luma(texture(uSourceTex, globalToSourceUv(cellCenterUv - vec2(texel.x, 0.0))).rgb);
    float gY = luma(texture(uSourceTex, globalToSourceUv(cellCenterUv + vec2(0.0, texel.y))).rgb)
             - luma(texture(uSourceTex, globalToSourceUv(cellCenterUv - vec2(0.0, texel.y))).rgb);
    float gradAngle = (abs(gX) + abs(gY) > 1e-6) ? atan(gY, gX) : 0.0;

    // Discrete Cubist angles: 0, PI/2, +-28 deg, +-58 deg biased by image structure
    int angleChoice = int(floor(bestRnd.x * 6.0));
    float baseAngle = (angleChoice == 0) ? 0.0
                    : (angleChoice == 1) ? 1.57079
                    : (angleChoice == 2) ? 0.488
                    : (angleChoice == 3) ? -0.488
                    : (angleChoice == 4) ? 1.012
                    : -1.012;
    float cutAngle = mix(baseAngle, gradAngle, 0.35) + (bestRnd.y - 0.5) * 0.25 * clamp(uAngleJitter, 0.0, 1.0);
    vec2 cutNormal = vec2(cos(cutAngle), sin(cutAngle));
    vec2 cutTangent = vec2(-cutNormal.y, cutNormal.x);

    // Secondary straight diagonal split through the facet
    float cutOffset = (bestRnd.y - 0.5) * 0.28;
    float signedCut = dot(relGrid, cutNormal) - cutOffset;
    float subSide = step(0.0, signedCut);
    vec2 subRnd = hash22(bestCell + vec2(subSide * 13.7, 5.1));

    // Distance to nearest straight edge (Euclidean Voronoi bisector half-dist or internal cleavage)
    float voronoiEdgeDist = 0.5 * (d2 - d1);
    float cutEdgeDist = abs(signedCut);
    float edgeDist = min(voronoiEdgeDist, cutEdgeDist);

    // Sample planar shifted photo color preserving subject geometry & original colors by default
    vec2 shift = (subRnd - 0.5) * uFacetSize * 0.72 * clamp(uFractureShift, 0.0, 1.0);
    float rotA = (subRnd.x - 0.5) * 0.22 * clamp(uAngleJitter, 0.0, 1.0);
    float rc = cos(rotA);
    float rs = sin(rotA);
    vec2 relUv = relGrid / (aspectScale * cellScale);
    vec2 rotUv = vec2(relUv.x * rc - relUv.y * rs, relUv.x * rs + relUv.y * rc);
    vec2 sampleUv = clamp(cellCenterUv + rotUv * 0.80 + shift, 0.0, 1.0);
    vec3 planeSample = texture(uSourceTex, globalToSourceUv(sampleUv)).rgb;
    vec3 centerSample = texture(uSourceTex, globalToSourceUv(clamp(cellCenterUv + shift * 0.65, 0.0, 1.0))).rgb;
    vec3 baseCol = mix(planeSample, centerSample, 0.38);

    // Picasso chiaroscuro directional gradient across each plane: sharp light ridge -> shaded edge
    float shadeAngle = cutAngle + (subSide * 1.57079) + 0.65;
    vec2 lightDir = vec2(cos(shadeAngle), sin(shadeAngle));
    float gradPos = clamp(dot(relGrid, lightDir) * 1.15 + 0.5, 0.0, 1.0);
    float ridgeBoost = exp(-edgeDist * 7.5) * 0.16;
    float chiaroscuro = mix(1.0, (0.76 + gradPos * 0.44 + ridgeBoost), clamp(uPlaneShading, 0.0, 1.0));
    float subTone = 1.0 + (subRnd.y - 0.5) * 0.12 * clamp(uPlaneShading, 0.0, 1.0);
    float rampFactor = chiaroscuro * subTone;

    vec3 cubistColor = (uPalette == 1)
        ? applyAnalyticalPalette(baseCol, rampFactor)
        : (baseCol * rampFactor);

    // Dry oil brush & woven linen texture along plane orientation (luminance-only)
    float brushAmt = clamp(uBrushTexture, 0.0, 1.0);
    if (brushAmt > 0.001) {
        float strokeCoord = dot(vGlobalUv * aspectScale * 180.0, cutTangent);
        float crossCoord = dot(vGlobalUv * aspectScale * 48.0, cutNormal);
        float brushGrain = sin(strokeCoord + subRnd.x * 12.0) * 0.5 + 0.5;
        float canvasWeave = (hash22(floor(vGlobalUv * minDim * 0.45)).x - 0.5);
        float texMod = ((brushGrain - 0.5) * 0.08 + canvasWeave * 0.06) * brushAmt;
        cubistColor *= (1.0 + texMod);
    }

    // Crisp, thin charcoal structural lines along cleavage edges
    float inkMask = 1.0 - smoothstep(0.006, 0.030, edgeDist);
    float edgeAccent = mix(0.45, 1.0, subRnd.x);
    cubistColor = mix(cubistColor, vec3(0.09, 0.08, 0.07), inkMask * edgeAccent * clamp(uEdgeInk, 0.0, 1.0) * 0.85);

    return clamp(cubistColor, 0.0, 1.0);
}

vec3 renderFacetedCubism(vec2 aspectScale) {
    float cellScale = 1.0 / max(uFacetSize, 0.02);
    vec2 p = vGlobalUv * aspectScale * cellScale;
    vec2 ip = floor(p);
    vec2 fp = fract(p);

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

    float planeShade = 1.0 + (bestRnd.y - 0.5) * 0.22;
    vec3 cubistColor = (uPalette == 1)
        ? applyAnalyticalPalette(sampled, planeShade)
        : (sampled * planeShade);

    float edge = 1.0 - smoothstep(0.012, 0.055, d2 - d1);
    cubistColor = mix(cubistColor, vec3(0.08, 0.07, 0.06), edge * clamp(uEdgeInk, 0.0, 1.0) * 0.82);
    return clamp(cubistColor, 0.0, 1.0);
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

    vec3 cubistColor = (uMode == 0)
        ? renderHardEdgeCubism(aspectScale, minDim, origColor)
        : renderFacetedCubism(aspectScale);

    fragColor = vec4(mix(origColor, cubistColor, effectMask), 1.0);
}

