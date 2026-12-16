#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform highp sampler3D uLutTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform float uLutSize;
uniform float uIntensity;

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 gUv) {
    if (uUseLocalSource == 0) return clamp(gUv, 0.0, 1.0);
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.0, 1.0);
}

void main() {
    vec3 origColor = texture(uSourceTex, globalToSourceUv(vGlobalUv)).rgb;
    float maskVal = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
    float effectMask = maskVal * clamp(uOpacity, 0.0, 1.0) * clamp(uIntensity, 0.0, 1.0);

    if (effectMask <= 0.001 || uLutSize < 2.0) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    float scale = (uLutSize - 1.0) / uLutSize;
    float offset = 0.5 / uLutSize;
    vec3 lutCoord = clamp(origColor, 0.0, 1.0) * scale + offset;
    vec3 graded = texture(uLutTex, lutCoord).rgb;

    float _keep = (uResolution.x + vLocalUv.x) * 0.0;
    fragColor = vec4(mix(origColor, graded, effectMask) + _keep, 1.0);
}
