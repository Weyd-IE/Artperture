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

float hash21(vec2 p) {
    p = fract(p * vec2(127.1, 311.7));
    p += dot(p, p + 34.5);
    return fract(p.x * p.y);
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

    vec3 tensor = texture(uTensorTex, clamp(vLocalUv, 0.0, 1.0)).rgb;
    float E = tensor.r;
    float G = tensor.g;
    float F = (tensor.b - 0.5) * 2.0;

    float diff = E - G;
    float disc = sqrt(max(diff * diff + 4.0 * F * F, 0.0));
    float lambda1 = 0.5 * (E + G + disc);
    float lambda2 = 0.5 * (E + G - disc);

    float angle = 0.5 * atan(2.0 * F, diff);
    float anisotropy = (lambda1 + lambda2 > 1e-4) ? ((lambda1 - lambda2) / (lambda1 + lambda2)) : 0.0;

    // Post-Impressionist rhythmic curl flow modulation
    if (uFlowSwirl > 0.001) {
        float swirlNoise = sin(vGlobalUv.x * 15.0 + cos(vGlobalUv.y * 11.0)) * 0.65
                         + cos(vGlobalUv.y * 18.0 - sin(vGlobalUv.x * 13.0)) * 0.50;
        angle += swirlNoise * uFlowSwirl * 1.1;
    }

    // Elliptical aspect ratio: elongated strokes in coherent regions, slightly tighter near fine edges
    float scale = clamp(uEccentricity, 0.0, 1.0) * (0.35 + 0.65 * anisotropy);
    float sx = 1.0 + scale * 1.35;
    float sy = max(0.32, 1.0 - scale * 0.62);

    float c = cos(angle);
    float s = sin(angle);
    mat2 rot = mat2(c, -s, s, c);
    mat2 rotInv = mat2(c, s, -s, c);

    float minDim = max(min(uResolution.x, uResolution.y), 1.0);
    float resScale = max(minDim / 850.0, 0.65);
    // Keep slightly finer strokes along strong subject boundaries so subjects stay recognizable
    float detailScale = mix(1.0, 0.72, smoothstep(0.45, 0.85, anisotropy));
    float radius = clamp(uBrushRadius, 2.0, 9.0) * detailScale;
    int rInt = 5;
    vec2 pxToUv = (radius / float(rInt)) * resScale / max(uResolution, vec2(1.0));

    // 8-sector elliptical anisotropic Kuwahara filter
    vec3 mean[8];
    vec3 sqMean[8];
    float count[8];
    for (int k = 0; k < 8; ++k) {
        mean[k] = vec3(0.0);
        sqMean[k] = vec3(0.0);
        count[k] = 0.0;
    }

    for (int j = -5; j <= 5; ++j) {
        for (int i = -5; i <= 5; ++i) {
            float d2 = float(i * i + j * j);
            if (d2 > 28.0) continue;
            vec2 v = vec2(float(i) * sx, float(j) * sy);
            vec2 offsetUv = (rot * v) * pxToUv;
            vec3 col = texture(uSourceTex, globalToSourceUv(vGlobalUv + offsetUv)).rgb;

            float phi = atan(float(j), float(i)) + 3.14159265;
            int sector = int(floor(phi / 0.78539816)) & 7;
            mean[sector] += col;
            sqMean[sector] += col * col;
            count[sector] += 1.0;
        }
    }

    vec3 finalSum = vec3(0.0);
    float weightSum = 0.0;
    float qSharp = clamp(uSharpness, 1.0, 16.0);

    for (int k = 0; k < 8; ++k) {
        float n = max(count[k], 1.0);
        vec3 m = mean[k] / n;
        vec3 v = max(sqMean[k] / n - m * m, vec3(0.0));
        float sigma2 = v.r + v.g + v.b;
        float w = 1.0 / (1.0 + pow(sigma2 * 44.0, 0.5 * qSharp));
        finalSum += m * w;
        weightSum += w;
    }

    vec3 painted = finalSum / max(weightSum, 1e-4);

    // Stroke-aligned impasto paint-dab texture & bristle relief (preserving original hue/luminance)
    float texAmt = clamp(uPaintTexture, 0.0, 1.0);
    if (texAmt > 0.001) {
        vec2 asp = uResolution / minDim;
        vec2 pStroke = rotInv * (vGlobalUv * asp);
        float dabFreqAcross = mix(95.0, 48.0, clamp((uBrushRadius - 2.0) / 7.0, 0.0, 1.0));
        float dabFreqAlong = dabFreqAcross * 0.28;

        float rowIdx = floor(pStroke.y * dabFreqAcross);
        float stagger = hash21(vec2(rowIdx, 7.3));
        float colIdx = floor(pStroke.x * dabFreqAlong + stagger);

        float acrossFrac = fract(pStroke.y * dabFreqAcross);
        float alongFrac = fract(pStroke.x * dabFreqAlong + stagger);

        // Bristle hair streaks + paint ridge highlight/shadow on dab edges (pure luminance modulation)
        float bristles = sin(acrossFrac * 18.8495 + stagger * 6.28) * 0.5 + 0.5;
        float ridge = smoothstep(0.0, 0.16, acrossFrac) - smoothstep(0.84, 1.0, acrossFrac);
        float endCap = smoothstep(0.0, 0.12, alongFrac) * (1.0 - smoothstep(0.88, 1.0, alongFrac));
        float relief = ((bristles - 0.5) * 0.065 + (ridge - 0.5) * 0.04 + (endCap - 0.8) * 0.04) * texAmt;

        // Subtle per-dab organic impasto tonal variation without shifting hue
        float dabTone = (hash21(vec2(colIdx, rowIdx)) - 0.5) * 0.05 * texAmt;
        painted = clamp(painted * (1.0 + relief + dabTone), 0.0, 1.0);
    }

    fragColor = vec4(mix(origColor, painted, effectMask), 1.0);
}
