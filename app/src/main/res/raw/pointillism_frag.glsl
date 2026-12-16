#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform float uDotSize;         // 0.005 .. 0.030
uniform float uDensity;         // 0.4 .. 1.0
uniform float uColorSeparation; // 0.0 .. 1.0
uniform float uCanvasTooth;     // 0.0 .. 1.0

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

float hash21(vec2 p) {
    p = fract(p * vec2(127.1, 311.7));
    p += dot(p, p + 34.5);
    return fract(p.x * p.y);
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

    float freq = 1.0 / max(uDotSize, 0.004);
    vec2 p = vGlobalUv * aspectScale * freq;
    vec2 ip = floor(p);
    vec2 fp = fract(p);

    float minDist = 8.0;
    vec2 bestCell = ip;
    vec2 bestRnd = vec2(0.5);

    for (int y = -1; y <= 1; ++y) {
        for (int x = -1; x <= 1; ++x) {
            vec2 nb = vec2(float(x), float(y));
            vec2 cell = ip + nb;
            vec2 rnd = hash22(cell);
            vec2 center = nb + 0.18 + 0.64 * rnd;
            float d = length(center - fp);
            if (d < minDist) {
                minDist = d;
                bestCell = cell;
                bestRnd = rnd;
            }
        }
    }

    vec2 dotUv = clamp((bestCell + 0.18 + 0.64 * bestRnd) / (aspectScale * freq), 0.0, 1.0);
    vec3 sampleCol = texture(uSourceTex, globalToSourceUv(dotUv)).rgb;

    // Divisionist optical color splitting: adjacent dabs split slightly toward R/G/B or warm/cool complements
    float sep = clamp(uColorSeparation, 0.0, 1.0);
    float band = fract(bestRnd.x * 3.0 + bestRnd.y);
    vec3 splitTint = (band < 0.33)
        ? vec3(1.18, 0.92, 0.90)
        : (band < 0.66)
            ? vec3(0.90, 1.15, 0.94)
            : vec3(0.90, 0.96, 1.22);

    vec3 vividSample = sampleCol;
    vec3 dotColor = clamp(mix(vividSample, vividSample * splitTint, sep * 0.65), 0.0, 1.0);

    // Warm primed gesso/canvas tooth between paint dots
    float weave = (sin(vGlobalUv.x * aspectScale.x * 260.0) * sin(vGlobalUv.y * aspectScale.y * 260.0)) * 0.03;
    float grain = (hash21(floor(vGlobalUv * uResolution * 0.8)) - 0.5) * 0.04;
    vec3 canvasBg = mix(sampleCol * 0.85, vec3(0.93, 0.90, 0.83), clamp(uCanvasTooth, 0.0, 1.0)) + weave + grain;

    float radius = mix(0.32, 0.62, clamp(uDensity, 0.0, 1.0)) * (0.85 + 0.30 * bestRnd.y);
    float dotMask = 1.0 - smoothstep(radius - 0.10, radius + 0.06, minDist);

    vec3 result = mix(clamp(canvasBg, 0.0, 1.0), dotColor, dotMask);
    fragColor = vec4(mix(origColor, result, effectMask), 1.0);
}
