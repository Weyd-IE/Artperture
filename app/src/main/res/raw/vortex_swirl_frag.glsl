#version 300 es
precision highp float;

const int MAX_SWIRLS = 16;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform int uSwirlCount;
uniform vec4 uSwirls[MAX_SWIRLS]; // xy = center (0..1), z = sigma, w = alpha (radians)
uniform float uRadiusScale;
uniform float uTwistScale;

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 globalUv) {
    if (uUseLocalSource == 0) {
        return globalUv;
    }
    vec2 tileSize = max(uTileUvRect.zw, vec2(1e-5));
    return (globalUv - uTileUvRect.xy) / tileSize;
}

void main() {
    vec2 origSrcUv = clamp(globalToSourceUv(vGlobalUv), 0.0, 1.0);
    vec4 origColor = texture(uSourceTex, origSrcUv);
    float maskVal = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
    float effectMask = maskVal * clamp(uOpacity, 0.0, 1.0);

    if (effectMask <= 0.001 || uSwirlCount <= 0) {
        fragColor = origColor;
        return;
    }

    float minDim = max(min(uResolution.x, uResolution.y), 1.0);
    vec2 aspectScale = uResolution / minDim; // ensures circular swirls on non-square photos

    vec2 p = vGlobalUv * aspectScale;
    int count = min(uSwirlCount, MAX_SWIRLS);

    for (int i = 0; i < MAX_SWIRLS; ++i) {
        if (i >= count) break;
        vec4 anchor = uSwirls[i];
        vec2 center = anchor.xy * aspectScale;
        vec2 d = p - center;
        float r2 = dot(d, d);
        float sigma = max(anchor.z * uRadiusScale, 0.005);
        float falloff = exp(-r2 / (sigma * sigma));
        if (falloff > 0.0005) {
            float theta = (anchor.w * uTwistScale) * falloff * maskVal;
            float s = sin(theta);
            float c = cos(theta);
            d = vec2(d.x * c - d.y * s, d.x * s + d.y * c);
            p = center + d;
        }
    }

    vec2 warpedGlobalUv = clamp(p / aspectScale, 0.0, 1.0);
    vec2 warpedSrcUv = clamp(globalToSourceUv(warpedGlobalUv), 0.0, 1.0);
    vec4 warpedColor = texture(uSourceTex, warpedSrcUv);

    fragColor = mix(origColor, warpedColor, effectMask);
}
