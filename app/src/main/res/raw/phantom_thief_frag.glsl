#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform float uShadowCut;    // 0.15 .. 0.65
uniform float uHighlightCut; // 0.45 .. 0.90
uniform float uHalftoneScale;// 0 .. 1
uniform vec3 uAccentColor;   // Default Persona 5 crimson red
uniform float uInkEdge;      // 0 .. 1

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
    float lumC = luma(origColor);
    float lumL = luma(texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(-texel.x, 0.0))).rgb);
    float lumR = luma(texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(texel.x, 0.0))).rgb);
    float lumU = luma(texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(0.0, -texel.y))).rgb);
    float lumD = luma(texture(uSourceTex, globalToSourceUv(vGlobalUv + vec2(0.0, texel.y))).rgb);

    float edge = length(vec2(lumR - lumL, lumD - lumU));
    float smoothLum = (lumC * 2.0 + lumL + lumR + lumU + lumD) / 6.0;

    // 45-degree Persona 5 graphic halftone dot grid
    vec2 px = vGlobalUv * uResolution;
    float cellPx = mix(11.0, 4.5, clamp(uHalftoneScale, 0.0, 1.0));
    mat2 rot45 = mat2(0.7071, -0.7071, 0.7071, 0.7071);
    vec2 hCell = fract((rot45 * px) / cellPx) - 0.5;
    float dotDist = length(hCell);

    float sCut = clamp(uShadowCut, 0.12, 0.65);
    float hCut = max(clamp(uHighlightCut, 0.40, 0.92), sCut + 0.12);

    vec3 pureBlack = vec3(0.035, 0.035, 0.045);
    vec3 starkWhite = vec3(0.985, 0.98, 0.97);
    vec3 outCol;

    if (smoothLum < sCut) {
        // Razor-sharp black shadow cutout with crimson halftone transition near border
        float trans = smoothstep(sCut - 0.08, sCut, smoothLum);
        float dotMask = step(dotDist, trans * 0.42);
        outCol = mix(pureBlack, uAccentColor, dotMask);
    } else if (smoothLum > hCut) {
        // Stark white highlight band with crisp crimson halftone transition near border
        float trans = 1.0 - smoothstep(hCut, hCut + 0.08, smoothLum);
        float dotMask = step(dotDist, trans * 0.42);
        outCol = mix(starkWhite, uAccentColor, dotMask);
    } else {
        // Midtone band: bold crimson accent with black/white halftone dots at edges
        float midNorm = (smoothLum - sCut) / max(hCut - sCut, 0.01);
        float darkDots = step(dotDist, (1.0 - smoothstep(0.0, 0.45, midNorm)) * 0.36);
        float lightDots = step(dotDist, smoothstep(0.55, 1.0, midNorm) * 0.36);
        outCol = uAccentColor;
        outCol = mix(outCol, pureBlack, darkDots);
        outCol = mix(outCol, starkWhite, lightDots);
    }

    // Razor-sharp ink cutout contour lines
    float inkMask = smoothstep(0.18, 0.34, edge) * clamp(uInkEdge, 0.0, 1.0);
    outCol = mix(outCol, pureBlack, step(0.45, inkMask));

    fragColor = vec4(mix(origColor, clamp(outCol, 0.0, 1.0), effectMask), 1.0);
}
