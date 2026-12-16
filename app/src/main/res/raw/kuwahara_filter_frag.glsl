#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform sampler2D uTensorTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform float uBrushRadius;
uniform float uEccentricity;
uniform float uSharpness;
uniform float uFlowSwirl;
uniform float uPaintTexture;

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 gUv) {
    if (uUseLocalSource == 0) return clamp(gUv, 0.0, 1.0);
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.0, 1.0);
}

vec2 globalToTileUv(vec2 gUv) {
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.0, 1.0);
}

vec2 hash22(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xx + p3.yz) * p3.zy);
}

float swirlAngleAt(vec2 gUv) {
    if (uFlowSwirl <= 0.001) return 0.0;
    float w1 = sin(gUv.x * 11.0 + cos(gUv.y * 8.5)) * 0.72
             + cos(gUv.y * 13.5 - sin(gUv.x * 10.0)) * 0.55;
    float w2 = sin(gUv.x * 23.0 - gUv.y * 19.0) * 0.30;
    return (w1 + w2) * uFlowSwirl * 1.25;
}

void sampleFlowAt(vec2 gUv, out float angle, out float anisotropy) {
    vec3 tensor = texture(uTensorTex, globalToTileUv(gUv)).rgb;
    float E = tensor.r;
    float G = tensor.g;
    float F = (tensor.b - 0.5) * 2.0;

    float diff = E - G;
    float disc = sqrt(max(diff * diff + 4.0 * F * F, 0.0));
    float lambda1 = 0.5 * (E + G + disc);
    float lambda2 = 0.5 * (E + G - disc);

    float flowAng = (abs(diff) + abs(F) > 1e-6) ? (0.5 * atan(2.0 * F, diff)) : 0.0;
    angle = flowAng + swirlAngleAt(gUv);
    anisotropy = (lambda1 + lambda2 > 1e-4) ? ((lambda1 - lambda2) / (lambda1 + lambda2)) : 0.0;
}

void accumOctant(
    vec2 bx,
    vec2 by,
    vec3 origRgb,
    float sx,
    float sy,
    mat2 rot,
    vec2 pxToUv,
    float qHalf,
    inout vec3 finalSum,
    inout float weightSum
) {
    vec3 m = origRgb;
    vec3 s2 = origRgb * origRgb;

    // 6 symmetric lattice points per octant (u*u + v*v <= 10) -> 48 taps total, 0 atan(), 0 local arrays.
    vec2 stepX = (rot * vec2(bx.x * sx, bx.y * sy)) * pxToUv;
    vec2 stepY = (rot * vec2(by.x * sx, by.y * sy)) * pxToUv;

    vec3 c1 = texture(uSourceTex, globalToSourceUv(vGlobalUv + stepX)).rgb;
    vec3 c2 = texture(uSourceTex, globalToSourceUv(vGlobalUv + stepX + stepY)).rgb;
    vec3 c3 = texture(uSourceTex, globalToSourceUv(vGlobalUv + 2.0 * stepX)).rgb;
    vec3 c4 = texture(uSourceTex, globalToSourceUv(vGlobalUv + 2.0 * stepX + stepY)).rgb;
    vec3 c5 = texture(uSourceTex, globalToSourceUv(vGlobalUv + 3.0 * stepX)).rgb;
    vec3 c6 = texture(uSourceTex, globalToSourceUv(vGlobalUv + 3.0 * stepX + stepY)).rgb;

    m += c1 + c2 + c3 + c4 + c5 + c6;
    s2 += c1 * c1 + c2 * c2 + c3 * c3 + c4 * c4 + c5 * c5 + c6 * c6;

    const float invN = 1.0 / 7.0;
    m *= invN;
    vec3 v = max(s2 * invN - m * m, vec3(0.0));
    float sigma2 = v.r + v.g + v.b;
    float w = 1.0 / (1.0 + pow(sigma2 * 44.0, qHalf));
    finalSum += m * w;
    weightSum += w;
}

void main() {
    vec2 origSrcUv = globalToSourceUv(vGlobalUv);
    vec3 origColor = texture(uSourceTex, origSrcUv).rgb;
    float maskVal = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
    float effectMask = maskVal * clamp(uOpacity, 0.0, 1.0);

    if (effectMask <= 0.001) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    float angle;
    float anisotropy;
    sampleFlowAt(vGlobalUv, angle, anisotropy);

    float scale = clamp(uEccentricity, 0.0, 1.0) * (0.35 + 0.65 * anisotropy);
    float sx = 1.0 + scale * 1.35;
    float sy = max(0.32, 1.0 - scale * 0.62);

    float c = cos(angle);
    float s = sin(angle);
    mat2 rot = mat2(c, -s, s, c);

    float minDim = max(min(uResolution.x, uResolution.y), 1.0);
    float resScale = max(minDim / 850.0, 0.65);
    float detailScale = mix(1.0, 0.72, smoothstep(0.45, 0.85, anisotropy));
    float radius = clamp(uBrushRadius, 2.0, 9.0) * detailScale;
    vec2 pxToUv = (radius / 3.0) * resScale / max(uResolution, vec2(1.0));

    // 8-sector elliptical anisotropic Kuwahara underpainting pass (array-free, register-friendly)
    vec3 finalSum = vec3(0.0);
    float weightSum = 0.0;
    float qHalf = 0.5 * clamp(uSharpness, 1.0, 16.0);

    accumOctant(vec2( 1.0,  0.0), vec2( 0.0,  1.0), origColor, sx, sy, rot, pxToUv, qHalf, finalSum, weightSum);
    accumOctant(vec2( 0.0,  1.0), vec2( 1.0,  0.0), origColor, sx, sy, rot, pxToUv, qHalf, finalSum, weightSum);
    accumOctant(vec2( 0.0,  1.0), vec2(-1.0,  0.0), origColor, sx, sy, rot, pxToUv, qHalf, finalSum, weightSum);
    accumOctant(vec2(-1.0,  0.0), vec2( 0.0,  1.0), origColor, sx, sy, rot, pxToUv, qHalf, finalSum, weightSum);
    accumOctant(vec2(-1.0,  0.0), vec2( 0.0, -1.0), origColor, sx, sy, rot, pxToUv, qHalf, finalSum, weightSum);
    accumOctant(vec2( 0.0, -1.0), vec2(-1.0,  0.0), origColor, sx, sy, rot, pxToUv, qHalf, finalSum, weightSum);
    accumOctant(vec2( 0.0, -1.0), vec2( 1.0,  0.0), origColor, sx, sy, rot, pxToUv, qHalf, finalSum, weightSum);
    accumOctant(vec2( 1.0,  0.0), vec2( 0.0, -1.0), origColor, sx, sy, rot, pxToUv, qHalf, finalSum, weightSum);

    vec3 underpaint = finalSum / max(weightSum, 1e-4);

    // 2 overlapping depth layers of local cell-centered flow-oriented impasto capsule dabs
    float texAmt = clamp(uPaintTexture, 0.0, 1.0);
    vec3 painted = underpaint;
    if (texAmt > 0.001) {
        vec2 asp = uResolution / minDim;
        float shortFreq = mix(34.0, 15.0, clamp((uBrushRadius - 2.0) / 6.5, 0.0, 1.0));
        float eccFactor = clamp(uEccentricity, 0.0, 1.0);
        float baseHalfLen = mix(0.68, 1.08, eccFactor);
        float baseHalfWid = mix(0.48, 0.34, eccFactor);

        for (int layer = 0; layer < 2; ++layer) {
            float freq = (layer == 0) ? shortFreq : shortFreq * 1.18;
            vec2 layerShift = vec2(float(layer) * 0.47, float(layer) * 0.31);
            vec2 invAspFreq = 1.0 / (asp * freq);
            vec2 gridPos = vGlobalUv * asp * freq + layerShift;
            vec2 ip = floor(gridPos);

            float bestCov = 0.0;
            float bestPriority = -1.0;
            vec2 bestCUv = vGlobalUv;
            float bestAcrossNorm = 0.0;
            float bestNormDist = 1.0;
            float bestRndY = 0.5;

            for (int dy = -1; dy <= 1; ++dy) {
                for (int dx = -1; dx <= 1; ++dx) {
                    vec2 cellId = ip + vec2(float(dx), float(dy));
                    vec2 rnd = hash22(cellId + vec2(float(layer) * 19.3, 7.1));
                    float priority = rnd.x + float(layer) * 0.25;
                    if (priority <= bestPriority) continue;

                    vec2 cGrid = cellId + 0.16 + 0.68 * rnd;
                    vec2 diff = gridPos - cGrid;
                    float maxHalfLen = baseHalfLen * (0.85 + 0.28 * rnd.x);
                    if (dot(diff, diff) >= maxHalfLen * maxHalfLen) continue;

                    vec2 cUv = clamp((cGrid - layerShift) * invAspFreq, 0.0, 1.0);
                    float cAngle;
                    float cAniso;
                    sampleFlowAt(cUv, cAngle, cAniso);
                    float ca = cos(cAngle);
                    float sa = sin(cAngle);

                    float along = diff.x * ca + diff.y * sa;
                    float across = -diff.x * sa + diff.y * ca;

                    float edgeTight = mix(1.0, 0.72, smoothstep(0.45, 0.85, cAniso));
                    float halfLen = maxHalfLen * edgeTight;
                    float halfWid = baseHalfWid * (0.88 + 0.24 * rnd.y) * edgeTight;

                    float normDist = length(vec2(along / max(halfLen, 0.1), across / max(halfWid, 0.1)));
                    if (normDist >= 1.0) continue;

                    bestPriority = priority;
                    bestCov = 1.0 - smoothstep(0.70, 1.0, normDist);
                    bestCUv = cUv;
                    bestAcrossNorm = clamp(across / max(halfWid, 0.1), -1.0, 1.0);
                    bestNormDist = normDist;
                    bestRndY = rnd.y;
                }
            }

            if (bestCov > 0.001) {
                vec3 cSample = texture(uSourceTex, globalToSourceUv(bestCUv)).rgb;
                vec3 dabBase = mix(underpaint, cSample, 0.52);

                // Prominent tactile bristle grooves + thick impasto catchlight & edge shadow
                float bristles = sin(bestAcrossNorm * 14.0 + bestRndY * 6.28318) * 0.5 + 0.5;
                float edgeCatch = -bestAcrossNorm * 0.55;
                float lipShadow = -smoothstep(0.68, 0.98, bestNormDist) * 0.35;
                float dabRhythm = (bestRndY - 0.5) * 0.18;

                float relief = ((bristles - 0.5) * 0.20 + edgeCatch * 0.18 + lipShadow * 0.16 + dabRhythm) * texAmt;
                vec3 bestCol = clamp(dabBase * (1.0 + relief), 0.0, 1.0);

                float layerAlpha = bestCov * mix(0.32, 0.86, texAmt) * ((layer == 0) ? 0.82 : 0.90);
                painted = mix(painted, bestCol, layerAlpha);
            }
        }
    }

    fragColor = vec4(mix(origColor, clamp(painted, 0.0, 1.0), effectMask), 1.0);
}

