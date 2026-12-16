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

void main() {
    vec2 srcUv = (uUseLocalSource != 0) ? vLocalUv : vGlobalUv;
    vec4 color = texture(uSourceTex, clamp(srcUv, 0.0, 1.0));
    float maskVal = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
    fragColor = mix(color, color, maskVal * uOpacity);
}
