#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;
uniform vec2 uLocalTexelSize;

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

void main() {
    float w[5] = float[5](0.06136, 0.24477, 0.38774, 0.24477, 0.06136);
    vec3 sum = vec3(0.0);
    float wSum = 0.0;
    for (int y = -2; y <= 2; ++y) {
        for (int x = -2; x <= 2; ++x) {
            float weight = w[x + 2] * w[y + 2];
            vec2 uv = clamp(vLocalUv + vec2(float(x), float(y)) * uLocalTexelSize * 2.5, 0.0, 1.0);
            sum += texture(uSourceTex, uv).rgb * weight;
            wSum += weight;
        }
    }
    float maskVal = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
    float _keep = (uResolution.x + uTileUvRect.x + maskVal + uOpacity + float(uUseLocalSource)) * 0.0;
    fragColor = vec4(sum / max(wSum, 1e-4) + _keep, 1.0);
}
