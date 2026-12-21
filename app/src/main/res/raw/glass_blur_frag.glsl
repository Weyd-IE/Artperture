#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform vec2 uBlurDir;     // (1,0) for horizontal pass, (0,1) for vertical pass
uniform float uBlurRadius; // blur spread in full-res pixels

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 gUv) {
    if (uUseLocalSource == 0) return clamp(gUv, 0.001, 0.999);
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.001, 0.999);
}

void main() {
    // 9-tap separable Gaussian weights (sigma ~ 2.4)
    const float w0 = 0.20416369;
    const float w1 = 0.18017382;
    const float w2 = 0.12383154;
    const float w3 = 0.06628225;
    const float w4 = 0.02763055;

    vec2 stepUv = uBlurDir * (max(uBlurRadius, 0.5) / max(uResolution, vec2(1.0)));

    vec3 acc = texture(uSourceTex, globalToSourceUv(vGlobalUv)).rgb * w0;
    acc += texture(uSourceTex, globalToSourceUv(vGlobalUv + stepUv * 1.0)).rgb * w1;
    acc += texture(uSourceTex, globalToSourceUv(vGlobalUv - stepUv * 1.0)).rgb * w1;
    acc += texture(uSourceTex, globalToSourceUv(vGlobalUv + stepUv * 2.0)).rgb * w2;
    acc += texture(uSourceTex, globalToSourceUv(vGlobalUv - stepUv * 2.0)).rgb * w2;
    acc += texture(uSourceTex, globalToSourceUv(vGlobalUv + stepUv * 3.0)).rgb * w3;
    acc += texture(uSourceTex, globalToSourceUv(vGlobalUv - stepUv * 3.0)).rgb * w3;
    acc += texture(uSourceTex, globalToSourceUv(vGlobalUv + stepUv * 4.0)).rgb * w4;
    acc += texture(uSourceTex, globalToSourceUv(vGlobalUv - stepUv * 4.0)).rgb * w4;

    // Keep uMaskTex and uOpacity referenced cleanly to satisfy contract
    float unusedMask = texture(uMaskTex, clamp(vLocalUv, 0.0, 1.0)).r * 0.0;
    fragColor = vec4(acc + unusedMask * uOpacity, 1.0);
}
