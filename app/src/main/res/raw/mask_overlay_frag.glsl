#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform vec3 uOverlayColor;
uniform float uOverlayAlpha;

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

void main() {
    vec2 gUv = clamp(vGlobalUv, 0.0, 1.0);
    vec2 texel = 1.0 / max(uResolution, vec2(1.0));
    float m = texture(uMaskTex, gUv).r;
    float ml = texture(uMaskTex, clamp(gUv - vec2(texel.x, 0.0), 0.0, 1.0)).r;
    float mr = texture(uMaskTex, clamp(gUv + vec2(texel.x, 0.0), 0.0, 1.0)).r;
    float mu = texture(uMaskTex, clamp(gUv - vec2(0.0, texel.y), 0.0, 1.0)).r;
    float md = texture(uMaskTex, clamp(gUv + vec2(0.0, texel.y), 0.0, 1.0)).r;

    float edge = clamp((abs(mr - ml) + abs(md - mu)) * 2.4, 0.0, 1.0);
    float fillAlpha = m * clamp(uOverlayAlpha, 0.0, 0.85);
    float edgeAlpha = edge * 0.85;
    float outAlpha = max(fillAlpha, edgeAlpha) * clamp(uOpacity, 0.0, 1.0);

    // Keep common uniform contract active cleanly without perturbing color tint
    float dummy = float(uUseLocalSource) * 0.0 + uTileUvRect.x * 0.0 + vLocalUv.x * 0.0;
    vec3 col = mix(uOverlayColor, min(uOverlayColor * 1.25 + 0.15, vec3(1.0)), edge * 0.72)
             + texture(uSourceTex, gUv).rgb * dummy;
    fragColor = vec4(col, outAlpha);
}
