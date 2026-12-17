#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform float uCmykOffset;  // 0 .. 1
uniform float uBenDayScale; // 0 .. 1
uniform float uShadowHatch; // 0 .. 1
uniform float uInkOutline;  // 0 .. 1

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

void main() {
    vec3 origColor = texture(uSourceTex, globalToSourceUv(vGlobalUv)).rgb;
    float maskVal = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
    float effectMask = maskVal * clamp(uOpacity, 0.0, 1.0);

    if (effectMask <= 0.001) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    vec2 texel = 1.4 / max(uResolution, vec2(1.0));
    float lL = luma(texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(-texel.x, 0.0))).rgb);
    float lR = luma(texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(texel.x, 0.0))).rgb);
    float lU = luma(texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(0.0, -texel.y))).rgb);
    float lD = luma(texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(0.0, texel.y))).rgb);
    float edgeMag = length(vec2(lR - lL, lD - lU));

    // Estimate softness/defocus: stronger CMYK misregistration in blurred/peripheral regions like Spider-Verse
    float centerDist = length((vGlobalUv - vec2(0.5)) * vec2(1.15, 1.0));
    float blurWeight = clamp((1.0 - smoothstep(0.06, 0.28, edgeMag)) * 0.55 + smoothstep(0.18, 0.65, centerDist) * 0.65, 0.15, 1.0);
    float cmykShift = clamp(uCmykOffset, 0.0, 1.0) * 0.0075 * blurWeight;

    // Misaligned CMYK print plates (Cyan, Magenta, Yellow offsets)
    vec3 colC = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(cmykShift, -cmykShift * 0.45))).rgb;
    vec3 colM = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(-cmykShift * 0.75, cmykShift * 0.65))).rgb;
    vec3 colY = texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(cmykShift * 0.35, cmykShift * 0.85))).rgb;

    vec3 printCol = vec3(
        mix(origColor.r, colC.r, 0.85),
        mix(origColor.g, colM.g, 0.85),
        mix(origColor.b, colY.b, 0.85)
    );

    float lum = luma(printCol);
    // Subtle comic color stepping
    float qLum = floor(lum * 6.0 + 0.5) / 6.0;
    printCol = clamp(printCol * mix(1.0, qLum / max(lum, 0.04), 0.45), 0.0, 1.0);

    // Ben-Day halftone dots in bright highlights (rotated 30 degrees)
    vec2 px = vGlobalUv * uResolution;
    float dotPitch = mix(12.0, 5.2, clamp(uBenDayScale, 0.0, 1.0));
    mat2 rot30 = mat2(0.866, -0.5, 0.5, 0.866);
    vec2 hCell = fract((rot30 * px) / dotPitch) - 0.5;
    float highlightMask = smoothstep(0.54, 0.86, lum);
    float dotR = mix(0.08, 0.36, highlightMask);
    float benDay = (1.0 - smoothstep(dotR - 0.06, dotR + 0.06, length(hCell))) * highlightMask;
    printCol = mix(printCol, min(printCol * 1.18 + vec3(0.14), vec3(1.0)), benDay * 0.65);

    // Sketchy cross-hatch ink lines in shadows
    float hatchAmt = clamp(uShadowHatch, 0.0, 1.0);
    float jitter = sin(px.y * 0.09) * 1.4;
    float h1 = smoothstep(0.64, 0.88, sin((px.x + px.y + jitter) * 0.50));
    float h2 = smoothstep(0.68, 0.90, sin((px.x - px.y - jitter) * 0.46));
    float sh1 = (1.0 - smoothstep(0.26, 0.46, lum)) * hatchAmt;
    float sh2 = (1.0 - smoothstep(0.10, 0.25, lum)) * hatchAmt;
    float hatchInk = clamp(h1 * sh1 * 0.78 + h2 * sh2 * 0.85, 0.0, 1.0);

    // Hand-drawn comic ink outlines
    float inkAmt = clamp(uInkOutline, 0.0, 1.0);
    float inkEdge = smoothstep(mix(0.38, 0.16, inkAmt), mix(0.60, 0.32, inkAmt), edgeMag) * inkAmt;

    vec3 finalCol = mix(printCol, vec3(0.05, 0.04, 0.08), clamp(max(inkEdge, hatchInk * 0.78), 0.0, 1.0));
    fragColor = vec4(mix(origColor, clamp(finalCol, 0.0, 1.0), effectMask), 1.0);
}
