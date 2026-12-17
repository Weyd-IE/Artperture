#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform int uEchoCount;          // 2..6
uniform float uSpread;           // 0.02 .. 0.18
uniform float uWarpAmount;       // 0 .. 1
uniform float uNeonEdgeStrength; // 0 .. 1
uniform float uGlitchSplit;      // 0 .. 1
uniform int uPalette;            // 0 = LUCY_NEON, 1 = CHROME_RED, 2 = ORIGINAL_GHOST

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 gUv) {
    if (uUseLocalSource == 0) return clamp(gUv, 0.0, 1.0);
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.0, 1.0);
}

float luma(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

float sobelEdge(vec2 uv, vec2 texel) {
    float tl = luma(texture(uSourceTex, globalToSourceUv(uv + vec2(-texel.x, -texel.y))).rgb);
    float t  = luma(texture(uSourceTex, globalToSourceUv(uv + vec2(0.0,      -texel.y))).rgb);
    float tr = luma(texture(uSourceTex, globalToSourceUv(uv + vec2(texel.x,  -texel.y))).rgb);
    float l  = luma(texture(uSourceTex, globalToSourceUv(uv + vec2(-texel.x, 0.0))).rgb);
    float r  = luma(texture(uSourceTex, globalToSourceUv(uv + vec2(texel.x,  0.0))).rgb);
    float bl = luma(texture(uSourceTex, globalToSourceUv(uv + vec2(-texel.x, texel.y))).rgb);
    float b  = luma(texture(uSourceTex, globalToSourceUv(uv + vec2(0.0,      texel.y))).rgb);
    float br = luma(texture(uSourceTex, globalToSourceUv(uv + vec2(texel.x,  texel.y))).rgb);
    float gx = -tl - 2.0 * l - bl + tr + 2.0 * r + br;
    float gy = -tl - 2.0 * t - tr + bl + 2.0 * b + br;
    return clamp(length(vec2(gx, gy)), 0.0, 1.0);
}

vec3 echoTint(float normSign) {
    if (uPalette == 0) {
        // LUCY_NEON: Magenta left, Cyan center, Electric Lime right
        if (normSign < 0.0) return mix(vec3(0.18, 0.90, 1.0), vec3(1.0, 0.16, 0.88), -normSign);
        return mix(vec3(0.18, 0.90, 1.0), vec3(0.45, 1.0, 0.14), normSign);
    } else if (uPalette == 1) {
        // CHROME_RED: Crimson & Ice Cyan cyber-glitch
        return (normSign < 0.0) ? vec3(1.0, 0.14, 0.28) : vec3(0.14, 0.88, 1.0);
    } else {
        return vec3(1.0);
    }
}

void main() {
    vec3 origColor = texture(uSourceTex, globalToSourceUv(vGlobalUv)).rgb;
    float opacity = clamp(uOpacity, 0.0, 1.0);
    if (opacity <= 0.001) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    int count = clamp(uEchoCount, 2, 6);
    float spread = clamp(uSpread, 0.01, 0.22);
    float warpAmt = clamp(uWarpAmount, 0.0, 1.0);
    float edgeAmt = clamp(uNeonEdgeStrength, 0.0, 1.0);
    float glitch = clamp(uGlitchSplit, 0.0, 1.0);
    vec2 texel = 1.6 / max(uResolution, vec2(1.0));

    // Subtle horizontal scan-band glitch offset
    float band = floor(vGlobalUv.y * 42.0);
    float bandHash = fract(sin(band * 127.1) * 43758.5453) - 0.5;
    float bandJitter = bandHash * 0.018 * glitch * step(0.65, abs(bandHash * 2.0));

    vec3 accum = origColor;
    float totalWeight = 1.0;
    vec3 neonGlow = vec3(0.0);

    for (int i = 0; i < 6; ++i) {
        if (i >= count) break;
        float frac = (float(i) / max(float(count - 1), 1.0)) * 2.0 - 1.0; // -1..+1
        float waveY = sin(vGlobalUv.x * 11.0 + frac * 3.14) * 0.014 * warpAmt;
        float waveX = cos(vGlobalUv.y * 9.0 + frac * 2.6) * 0.016 * warpAmt;

        vec2 off = vec2(frac * spread + waveX + bandJitter * frac, waveY - abs(frac) * spread * 0.16);
        vec2 sUv = clamp(vGlobalUv + off, 0.0, 1.0);
        float m = texture(uMaskTex, sUv).r;
        if (m <= 0.03) continue;

        vec3 ghostCol = texture(uSourceTex, globalToSourceUv(sUv)).rgb;
        vec3 tint = echoTint(frac);
        vec3 styledGhost = (uPalette == 2) ? ghostCol : mix(ghostCol, ghostCol * tint * 1.25, 0.42);

        float w = (0.48 - 0.16 * abs(frac)) * m;
        accum += styledGhost * w;
        totalWeight += w;

        if (edgeAmt > 0.01) {
            float e = smoothstep(0.18, 0.58, sobelEdge(sUv, texel));
            neonGlow += tint * e * edgeAmt * m * (0.65 + 0.35 * abs(frac));
        }
    }

    vec3 blended = accum / max(totalWeight, 1.0);
    // Slight vertigo darken in shadowed areas when neon palette is active so glowing edges pop
    float selfMask = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
    if (uPalette != 2) {
        blended = mix(blended, blended * vec3(0.78, 0.86, 1.05), 0.25 * selfMask);
    }
    vec3 finalCol = clamp(blended + neonGlow * 0.72, 0.0, 1.0);

    fragColor = vec4(mix(origColor, finalCol, opacity), 1.0);
}
