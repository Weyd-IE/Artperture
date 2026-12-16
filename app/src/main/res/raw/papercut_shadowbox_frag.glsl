#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform sampler2D uSmoothTex;
uniform sampler2D uLayerMapTex;
uniform int uHasLayerMap;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform int uPalette;        // 0 = PHOTO_MATTE, 1 = MOONLIT_TEAL, 2 = WARM_TERRACOTTA
uniform int uFrameMode;      // 0 = NONE, 1 = CIRCLE, 2 = ROUNDED_RECT
uniform int uLayerCount;     // 3..7
uniform float uShadowDepth;  // 0..1
uniform float uLayerSpacing; // 0..1
uniform float uLightAngleRad;
uniform float uPaperGrain;   // 0..1

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 gUv) {
    if (uUseLocalSource == 0) return clamp(gUv, 0.0, 1.0);
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.0, 1.0);
}

vec2 globalToSmoothUv(vec2 gUv) {
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.0, 1.0);
}

float luma(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

float hash21(vec2 p) {
    p = fract(p * vec2(127.1, 311.7));
    p += dot(p, p + 34.5);
    return fract(p.x * p.y);
}

float sampleElevation(vec2 gUv, int layers) {
    vec2 clamped = clamp(gUv, 0.0, 1.0);
    if (uHasLayerMap != 0) {
        return texture(uLayerMapTex, clamped).r;
    }
    vec3 sm = texture(uSmoothTex, globalToSmoothUv(clamped)).rgb;
    float lum = luma(sm);
    float elev = clamp((1.0 - lum) * 0.55 + clamped.y * 0.45, 0.0, 0.999);
    return floor(elev * float(layers)) / max(float(layers - 1), 1.0);
}

vec3 moonlitPalette(float t) {
    vec3 c0 = vec3(0.05, 0.14, 0.22);
    vec3 c1 = vec3(0.08, 0.29, 0.39);
    vec3 c2 = vec3(0.32, 0.58, 0.62);
    vec3 c3 = vec3(0.66, 0.84, 0.84);
    vec3 c4 = vec3(0.95, 0.93, 0.87);
    if (t < 0.25) return mix(c0, c1, t * 4.0);
    if (t < 0.50) return mix(c1, c2, (t - 0.25) * 4.0);
    if (t < 0.75) return mix(c2, c3, (t - 0.50) * 4.0);
    return mix(c3, c4, (t - 0.75) * 4.0);
}

vec3 terracottaPalette(float t) {
    vec3 c0 = vec3(0.18, 0.11, 0.10);
    vec3 c1 = vec3(0.51, 0.22, 0.16);
    vec3 c2 = vec3(0.79, 0.42, 0.25);
    vec3 c3 = vec3(0.91, 0.69, 0.48);
    vec3 c4 = vec3(0.96, 0.90, 0.80);
    if (t < 0.25) return mix(c0, c1, t * 4.0);
    if (t < 0.50) return mix(c1, c2, (t - 0.25) * 4.0);
    if (t < 0.75) return mix(c2, c3, (t - 0.50) * 4.0);
    return mix(c3, c4, (t - 0.75) * 4.0);
}

float frameSdf(vec2 centeredAsp, float minSpan) {
    if (uFrameMode == 1) {
        return length(centeredAsp) - minSpan * 0.44;
    }
    vec2 q = abs(centeredAsp) - vec2(minSpan * 0.42);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - 0.04;
}

void main() {
    vec3 origColor = texture(uSourceTex, globalToSourceUv(vGlobalUv)).rgb;
    float maskVal = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
    float effectMask = maskVal * clamp(uOpacity, 0.0, 1.0);

    if (effectMask <= 0.001) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    int layers = clamp(uLayerCount, 3, 7);
    vec3 smColor = texture(uSmoothTex, globalToSmoothUv(vGlobalUv)).rgb;
    float layerLevel = sampleElevation(vGlobalUv, layers);

    // 1. Paper surface color: PHOTO_MATTE preserves original photo colors faithfully
    vec3 paperColor;
    if (uPalette == 0) {
        paperColor = smColor;
    } else if (uPalette == 1) {
        paperColor = moonlitPalette(layerLevel);
    } else {
        paperColor = terracottaPalette(layerLevel);
    }

    // 2. Height-scaled directional cast drop shadows from higher paper layers onto lower layers
    vec2 lightDir = vec2(cos(uLightAngleRad), sin(uLightAngleRad));
    float minDim = max(min(uResolution.x, uResolution.y), 1.0);
    float spacingScale = mix(0.0014, 0.0044, clamp(uLayerSpacing, 0.0, 1.0));
    vec2 uvPerStep = (minDim * spacingScale) / max(uResolution, vec2(1.0));

    float shadowAccum = 0.0;
    for (int s = 1; s <= 10; ++s) {
        vec2 sampleUv = vGlobalUv + lightDir * uvPerStep * float(s);
        float neighborLevel = sampleElevation(sampleUv, layers);
        float heightStep = neighborLevel - layerLevel;
        if (heightStep > 0.03) {
            float distFalloff = 1.0 - float(s - 1) / 10.0;
            float heightWeight = clamp(heightStep * 2.4, 0.35, 1.0);
            shadowAccum = max(shadowAccum, distFalloff * heightWeight);
        }
    }

    // Crisp illuminated paper cut-edge rim bevel on the light-facing edge
    float downLevel = sampleElevation(vGlobalUv - lightDir * uvPerStep * 1.2, layers);
    float rimHighlight = clamp((layerLevel - downLevel) * 2.5, 0.0, 1.0) * 0.22;

    float shadowStrength = clamp(uShadowDepth, 0.0, 1.0);
    paperColor *= (1.0 - shadowAccum * shadowStrength * 0.62);
    paperColor += vec3(0.96, 0.95, 0.91) * rimHighlight * (0.35 + 0.65 * shadowStrength);

    // 3. Optional shadowbox outer cardstock mat frame (off by default -> Full Bleed)
    if (uFrameMode != 0) {
        vec2 aspectScale = uResolution / minDim;
        vec2 centered = (vGlobalUv - 0.5) * aspectScale;
        float dist = frameSdf(centered, 1.0);
        float shadowDist = frameSdf(centered - lightDir * 0.022, 1.0);

        float frameAlpha = smoothstep(-0.003, 0.003, dist);
        float innerShadow = smoothstep(-0.045, 0.004, shadowDist) * (1.0 - frameAlpha);
        paperColor *= (1.0 - innerShadow * shadowStrength * 0.72);

        vec3 matColor = (uPalette == 2) ? vec3(0.94, 0.90, 0.83) : vec3(0.93, 0.92, 0.88);
        paperColor = mix(paperColor, matColor, frameAlpha);
    }

    // 4. Fine matte cardstock fiber grain
    if (uPaperGrain > 0.001) {
        float grain = (hash21(floor(vGlobalUv * uResolution * 0.7)) - 0.5) * 0.055 * uPaperGrain;
        paperColor += grain;
    }

    paperColor = clamp(paperColor, 0.0, 1.0);
    fragColor = vec4(mix(origColor, paperColor, effectMask), 1.0);
}
