#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform float uSimplification;
uniform float uBrushScale;

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 gUv) {
    if (uUseLocalSource == 0) return clamp(gUv, 0.0, 1.0);
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.0, 1.0);
}

void main() {
    vec3 center = texture(uSourceTex, globalToSourceUv(vGlobalUv)).rgb;
    float simp = clamp(uSimplification, 0.0, 1.0);
    float bScale = clamp(uBrushScale, 0.1, 1.0);

    float minDim = max(min(uResolution.x, uResolution.y), 1.0);
    float radiusPx = mix(2.0, 8.5, simp * 0.65 + bScale * 0.35) * max(minDim / 850.0, 0.7);
    vec2 stepUv = radiusPx / max(uResolution, vec2(1.0));

    float rangeSigma = mix(0.08, 0.34, simp);
    float inv2Sigma2 = 1.0 / (2.0 * rangeSigma * rangeSigma);

    vec3 sum = center;
    float wSum = 1.0;

    // 25-tap (5x5) broad edge-preserving filter melts photographic micro-detail into flat Fauvist planes
    for (int y = -2; y <= 2; ++y) {
        for (int x = -2; x <= 2; ++x) {
            if (x == 0 && y == 0) continue;
            vec2 off = vec2(float(x), float(y)) * stepUv;
            vec3 s = texture(uSourceTex, globalToSourceUv(vGlobalUv + off)).rgb;
            vec3 d = s - center;
            float spatialW = exp(-float(x * x + y * y) * 0.18);
            float rangeW = exp(-dot(d, d) * inv2Sigma2);
            float w = spatialW * rangeW;
            sum += s * w;
            wSum += w;
        }
    }

    float maskVal = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
    float _keep = (vLocalUv.x + maskVal + uOpacity) * 0.0;
    fragColor = vec4(clamp(sum / max(wSum, 1e-4) + _keep, 0.0, 1.0), 1.0);
}
