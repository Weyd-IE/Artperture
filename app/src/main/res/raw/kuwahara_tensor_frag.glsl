#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 gUv) {
    if (uUseLocalSource == 0) return clamp(gUv, 0.0, 1.0);
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.0, 1.0);
}

vec3 sampleOffset(vec2 dPx) {
    vec2 gUv = vGlobalUv + dPx / max(uResolution, vec2(1.0));
    return texture(uSourceTex, globalToSourceUv(gUv)).rgb;
}

void main() {
    vec3 c00 = sampleOffset(vec2(-1.0, -1.0));
    vec3 c10 = sampleOffset(vec2( 0.0, -1.0));
    vec3 c20 = sampleOffset(vec2( 1.0, -1.0));
    vec3 c01 = sampleOffset(vec2(-1.0,  0.0));
    vec3 c21 = sampleOffset(vec2( 1.0,  0.0));
    vec3 c02 = sampleOffset(vec2(-1.0,  1.0));
    vec3 c12 = sampleOffset(vec2( 0.0,  1.0));
    vec3 c22 = sampleOffset(vec2( 1.0,  1.0));

    vec3 gx = (-c00 + c20 - 2.0 * c01 + 2.0 * c21 - c02 + c22) * 0.25;
    vec3 gy = (-c00 - 2.0 * c10 - c20 + c02 + 2.0 * c12 + c22) * 0.25;

    float E = dot(gx, gx);
    float F = dot(gx, gy);
    float G = dot(gy, gy);

    // Encode safely into [0, 1] so both RGBA16F and RGBA8 fallback FBOs work cleanly.
    float norm = max(E + G, 1e-4);
    float eNorm = clamp(E / max(norm, 0.02), 0.0, 1.0);
    float gNorm = clamp(G / max(norm, 0.02), 0.0, 1.0);
    float fNorm = clamp(0.5 + 0.5 * (F / max(norm, 0.02)), 0.0, 1.0);

    // Keep contract tokens referenced
    float maskVal = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
    float _keep = (vLocalUv.x + maskVal + uOpacity) * 0.0;
    fragColor = vec4(eNorm, gNorm, fNorm + _keep, 1.0);
}
