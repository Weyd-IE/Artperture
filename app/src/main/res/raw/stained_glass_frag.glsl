#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform float uCellSize;
uniform float uGroutWidth;
uniform float uGlassLuminance;
uniform float uJitter;

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 gUv) {
    if (uUseLocalSource == 0) return clamp(gUv, 0.0, 1.0);
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.0, 1.0);
}

vec2 hash22(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xx + p3.yz) * p3.zy);
}

void main() {
    vec3 origColor = texture(uSourceTex, globalToSourceUv(vGlobalUv)).rgb;
    float maskVal = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
    float effectMask = maskVal * clamp(uOpacity, 0.0, 1.0);

    if (effectMask <= 0.001) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    float minDim = max(min(uResolution.x, uResolution.y), 1.0);
    vec2 aspectScale = uResolution / minDim;

    float freq = 1.0 / max(uCellSize, 0.015);
    vec2 p = vGlobalUv * aspectScale * freq;
    vec2 ip = floor(p);
    vec2 fp = fract(p);

    float d1 = 8.0;
    float d2 = 8.0;
    vec2 bestCell = ip;
    vec2 bestCenter = vec2(0.5);
    vec2 bestRnd = vec2(0.5);
    float j = clamp(uJitter, 0.0, 1.0);

    for (int y = -1; y <= 1; ++y) {
        for (int x = -1; x <= 1; ++x) {
            vec2 nb = vec2(float(x), float(y));
            vec2 cell = ip + nb;
            vec2 rnd = hash22(cell);
            vec2 offset = mix(vec2(0.5), 0.12 + 0.76 * rnd, j);
            float d = length(nb + offset - fp);
            if (d < d1) {
                d2 = d1;
                d1 = d;
                bestCell = cell;
                bestCenter = offset;
                bestRnd = rnd;
            } else if (d < d2) {
                d2 = d;
            }
        }
    }

    vec2 cellUv = clamp((bestCell + bestCenter) / (aspectScale * freq), 0.0, 1.0);
    vec3 cellCol = texture(uSourceTex, globalToSourceUv(cellUv)).rgb;

    // Luminous cathedral glass glow + bevel modulation toward cell edges (preserving original hue)
    float bevelGlow = mix(1.08, 0.86, smoothstep(0.0, 0.55, d1));
    float glassLift = 1.0 + clamp(uGlassLuminance, 0.0, 1.0) * 0.22;
    vec3 glassColor = clamp(cellCol * bevelGlow * glassLift * (0.95 + 0.10 * bestRnd.x), 0.0, 1.0);

    // Dark lead/grout came between glass pieces
    float edgeDist = d2 - d1;
    float gw = clamp(uGroutWidth, 0.01, 0.25);
    float groutMask = 1.0 - smoothstep(gw * 0.65, gw, edgeDist);
    vec3 leadColor = vec3(0.07, 0.07, 0.08);
    vec3 finalGlass = mix(glassColor, leadColor, groutMask);

    fragColor = vec4(mix(origColor, finalGlass, effectMask), 1.0);
}
