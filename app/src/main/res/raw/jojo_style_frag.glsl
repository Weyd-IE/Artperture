#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform int uPalette;        // 0 = ORIGINAL, 1 = MORIOH_POP, 2 = STARDUST_CRIMSON, 3 = GOLDEN_WIND
uniform float uInkWeight;    // 0 .. 1
uniform float uHatchDensity; // 0 .. 1
uniform float uContrastBoost;// 0 .. 1
uniform float uColorBands;   // 3 .. 6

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

vec3 applyJoJoPalette(vec3 col, float lum) {
    if (uPalette == 0) return col;
    if (uPalette == 1) {
        // Morioh Pop: Electric cyan highlights, magenta midtones, deep violet shadows
        vec3 s = vec3(0.16, 0.06, 0.30);
        vec3 m = vec3(0.88, 0.24, 0.62);
        vec3 h = vec3(0.98, 0.88, 0.26);
        vec3 pal = (lum < 0.5) ? mix(s, m, lum * 2.0) : mix(m, h, (lum - 0.5) * 2.0);
        return mix(col, pal, 0.68);
    } else if (uPalette == 2) {
        // Stardust Crimson: Bold navy shadows, crimson mids, warm gold highlights
        vec3 s = vec3(0.06, 0.08, 0.20);
        vec3 m = vec3(0.76, 0.14, 0.22);
        vec3 h = vec3(0.98, 0.82, 0.45);
        vec3 pal = (lum < 0.5) ? mix(s, m, lum * 2.0) : mix(m, h, (lum - 0.5) * 2.0);
        return mix(col, pal, 0.68);
    } else {
        // Golden Wind: Royal indigo shadows, teal mids, bright gold highlights
        vec3 s = vec3(0.12, 0.06, 0.28);
        vec3 m = vec3(0.14, 0.64, 0.72);
        vec3 h = vec3(1.0, 0.84, 0.24);
        vec3 pal = (lum < 0.5) ? mix(s, m, lum * 2.0) : mix(m, h, (lum - 0.5) * 2.0);
        return mix(col, pal, 0.68);
    }
}

void main() {
    vec3 origColor = texture(uSourceTex, globalToSourceUv(vGlobalUv)).rgb;
    float maskVal = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
    float effectMask = maskVal * clamp(uOpacity, 0.0, 1.0);

    if (effectMask <= 0.001) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    vec2 texel = (1.1 + clamp(uInkWeight, 0.0, 1.0) * 1.6) / max(uResolution, vec2(1.0));
    vec3 tl = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(-texel.x, -texel.y))).rgb;
    vec3 t  = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(0.0,      -texel.y))).rgb;
    vec3 tr = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(texel.x,  -texel.y))).rgb;
    vec3 l  = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(-texel.x, 0.0))).rgb;
    vec3 r  = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(texel.x,  0.0))).rgb;
    vec3 bl = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(-texel.x, texel.y))).rgb;
    vec3 b  = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(0.0,      texel.y))).rgb;
    vec3 br = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(texel.x,  texel.y))).rgb;

    float gx = -luma(tl) - 2.0 * luma(l) - luma(bl) + luma(tr) + 2.0 * luma(r) + luma(br);
    float gy = -luma(tl) - 2.0 * luma(t) - luma(tr) + luma(bl) + 2.0 * luma(b) + luma(br);
    float edgeMag = length(vec2(gx, gy));

    // Slight box-smoothed color for crisp cel shading planes
    vec3 smoothCol = (origColor * 2.0 + t + b + l + r) / 6.0;
    float lum = luma(smoothCol);
    float contrast = 1.0 + clamp(uContrastBoost, 0.0, 1.0) * 0.65;
    float boostedLum = clamp((lum - 0.5) * contrast + 0.5, 0.0, 1.0);
    float bands = clamp(floor(uColorBands + 0.5), 3.0, 6.0);
    float qLum = floor(boostedLum * bands + 0.5) / bands;

    vec3 baseCol = smoothCol * (qLum / max(lum, 0.03));
    baseCol = applyJoJoPalette(clamp(baseCol, 0.0, 1.0), boostedLum);

    // Araki-style dramatic contour shadow hatching aligned perpendicular to luminance gradient
    vec2 pxCoord = vGlobalUv * uResolution;
    float hatchFreq = mix(0.28, 0.62, clamp(uHatchDensity, 0.0, 1.0));
    vec2 gDir = (edgeMag > 0.04) ? normalize(vec2(-gy, gx)) : normalize(vec2(0.75, 0.66));
    float contourCoord = dot(pxCoord, gDir);
    float diagCoord = dot(pxCoord, vec2(0.7071, -0.7071));

    float hLine1 = smoothstep(0.45, 0.82, sin(contourCoord * hatchFreq));
    float hLine2 = smoothstep(0.55, 0.88, sin(diagCoord * hatchFreq * 1.15));

    float midShadowMask = (1.0 - smoothstep(0.28, 0.50, boostedLum)) * clamp(uHatchDensity, 0.0, 1.0);
    float deepShadowMask = (1.0 - smoothstep(0.10, 0.28, boostedLum)) * clamp(uHatchDensity, 0.0, 1.0);
    float hatchInk = clamp(hLine1 * midShadowMask * 0.85 + hLine2 * deepShadowMask * 0.90, 0.0, 1.0);

    // Heavy bold black Araki contour lines + stark ink shadow pools
    float inkW = clamp(uInkWeight, 0.0, 1.0);
    float boldEdge = smoothstep(mix(0.32, 0.14, inkW), mix(0.58, 0.30, inkW), edgeMag);
    float crushBlack = (1.0 - smoothstep(0.05, 0.14, boostedLum)) * (0.45 + 0.50 * inkW);
    float totalInk = clamp(max(boldEdge, max(hatchInk * 0.85, crushBlack)), 0.0, 1.0);

    vec3 finalCol = mix(baseCol, vec3(0.03, 0.025, 0.04), totalInk);
    fragColor = vec4(mix(origColor, clamp(finalCol, 0.0, 1.0), effectMask), 1.0);
}
