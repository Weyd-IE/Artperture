#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform sampler2D uTileMetaTex;
uniform sampler2D uTileColorTex;
uniform sampler2D uSlotTex0;
uniform sampler2D uSlotTex1;
uniform sampler2D uSlotTex2;

uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform vec2 uGridDims;     // (cols, rows)
uniform float uGutterWidth; // 0..0.08 relative to cell size
uniform int uShowBorders;   // 0 or 1
uniform vec3 uBorderColor;

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 gUv) {
    if (uUseLocalSource == 0) return clamp(gUv, 0.001, 0.999);
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.001, 0.999);
}

vec3 applyTier1Filter(int kind, vec3 origCol, vec2 cellOriginUv, vec2 cellSizeUv, vec2 cellUv) {
    float luma = dot(origCol, vec3(0.299, 0.587, 0.114));

    if (kind == 0) {
        // MONOCHROME: clean high-contrast editorial B&W
        float c = smoothstep(0.04, 0.96, luma);
        return vec3(mix(luma, c, 0.45));
    } else if (kind == 1) {
        // COOL_MINT: soft cool mint/sage tint
        vec3 mintDark = vec3(0.10, 0.24, 0.22);
        vec3 mintLight = vec3(0.76, 0.96, 0.89);
        return mix(origCol * vec3(0.84, 1.05, 0.98), mix(mintDark, mintLight, luma), 0.62);
    } else if (kind == 2) {
        // LAVENDER_TINT: soft editorial pink-lavender tint
        vec3 lavDark = vec3(0.24, 0.16, 0.28);
        vec3 lavLight = vec3(0.97, 0.82, 0.93);
        return mix(origCol * vec3(1.04, 0.88, 1.04), mix(lavDark, lavLight, luma), 0.62);
    } else if (kind == 3) {
        // EMERALD_TINT: rich emerald-teal duotone
        vec3 emDark = vec3(0.04, 0.18, 0.14);
        vec3 emLight = vec3(0.45, 0.94, 0.72);
        return mix(emDark, emLight, smoothstep(0.05, 0.95, luma));
    } else if (kind == 4) {
        // WARM_SEPIA: warm analog sepia
        vec3 sepDark = vec3(0.14, 0.09, 0.05);
        vec3 sepLight = vec3(0.98, 0.89, 0.74);
        return mix(origCol, mix(sepDark, sepLight, luma), 0.85);
    } else if (kind == 5) {
        // NEGATIVE: clean color inversion
        return vec3(1.0) - origCol;
    } else if (kind == 6) {
        // POSTERIZE: crisp 4-band posterization
        return floor(origCol * 4.0 + 0.5) / 4.0;
    } else if (kind == 7) {
        // HALFTONE: crisp rotated monochrome/tinted dot screen inside cell
        vec2 p = cellUv * 9.0;
        mat2 rot = mat2(0.866, 0.5, -0.5, 0.866);
        vec2 f = fract(rot * p) - 0.5;
        float r = length(f);
        float dotRad = (1.0 - luma) * 0.48;
        float ink = 1.0 - smoothstep(dotRad - 0.06, dotRad + 0.06, r);
        vec3 paper = mix(vec3(0.95), origCol * 0.35 + vec3(0.65), 0.45);
        vec3 inkCol = origCol * 0.22;
        return mix(paper, inkCol, ink);
    } else if (kind == 8) {
        // PIXELATE: 6x6 sub-cell mosaic clamped strictly inside cell UV
        vec2 subUv = (floor(cellUv * 6.0) + 0.5) / 6.0;
        vec2 sampleUv = cellOriginUv + clamp(subUv, 0.02, 0.98) * cellSizeUv;
        return texture(uSourceTex, globalToSourceUv(sampleUv)).rgb;
    } else {
        // INK_SKETCH (kind == 9): local Sobel edge ink sketch clamped inside cell
        vec2 stepUv = cellSizeUv * 0.045;
        vec2 minUv = cellOriginUv + cellSizeUv * 0.01;
        vec2 maxUv = cellOriginUv + cellSizeUv * 0.99;
        vec2 cUv = clamp(vGlobalUv, minUv, maxUv);

        float lL = dot(texture(uSourceTex, globalToSourceUv(clamp(cUv - vec2(stepUv.x, 0.0), minUv, maxUv))).rgb, vec3(0.299, 0.587, 0.114));
        float lR = dot(texture(uSourceTex, globalToSourceUv(clamp(cUv + vec2(stepUv.x, 0.0), minUv, maxUv))).rgb, vec3(0.299, 0.587, 0.114));
        float lU = dot(texture(uSourceTex, globalToSourceUv(clamp(cUv - vec2(0.0, stepUv.y), minUv, maxUv))).rgb, vec3(0.299, 0.587, 0.114));
        float lD = dot(texture(uSourceTex, globalToSourceUv(clamp(cUv + vec2(0.0, stepUv.y), minUv, maxUv))).rgb, vec3(0.299, 0.587, 0.114));
        float edge = clamp(length(vec2(lR - lL, lD - lU)) * 3.8, 0.0, 1.0);
        vec3 paper = vec3(0.95, 0.94, 0.92);
        vec3 ink = vec3(0.09, 0.09, 0.11);
        float shade = smoothstep(0.22, 0.78, luma);
        vec3 sketch = mix(ink, paper, shade * 0.85 + 0.15);
        return mix(sketch, ink, smoothstep(0.18, 0.55, edge));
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

    vec2 gridDims = max(uGridDims, vec2(2.0));
    vec2 cellPos = vGlobalUv * gridDims;
    vec2 cellIdx = clamp(floor(cellPos), vec2(0.0), gridDims - 1.0);
    vec2 cellUv = fract(cellPos);
    vec2 cellSizeUv = 1.0 / gridDims;
    vec2 cellOriginUv = cellIdx * cellSizeUv;

    // Fetch per-tile metadata & flat color
    vec2 metaUv = (cellIdx + 0.5) / gridDims;
    vec4 meta = texture(uTileMetaTex, metaUv);
    vec3 flatCol = texture(uTileColorTex, metaUv).rgb;

    float treatmentRaw = meta.r;
    int filterKind = int(floor(meta.g * 255.0 + 0.5));
    float filterStrength = meta.b;
    int extSlot = int(floor(meta.a * 255.0 + 0.5));

    vec3 tileCol = origColor;
    if (treatmentRaw >= 0.20 && treatmentRaw < 0.55) {
        // FLAT_COLOR
        tileCol = flatCol;
    } else if (treatmentRaw >= 0.55) {
        // FILTER
        vec3 filtered;
        if (extSlot == 1) {
            filtered = texture(uSlotTex0, clamp(vLocalUv, 0.001, 0.999)).rgb;
        } else if (extSlot == 2) {
            filtered = texture(uSlotTex1, clamp(vLocalUv, 0.001, 0.999)).rgb;
        } else if (extSlot == 3) {
            filtered = texture(uSlotTex2, clamp(vLocalUv, 0.001, 0.999)).rgb;
        } else {
            filtered = applyTier1Filter(filterKind, origColor, cellOriginUv, cellSizeUv, cellUv);
        }
        tileCol = mix(origColor, filtered, clamp(filterStrength, 0.0, 1.0));
    }

    // Uniform-width aspect-corrected grid borders
    if (uShowBorders == 1 && uGutterWidth > 0.0005) {
        vec2 cellPx = uResolution / gridDims;
        float minCellPx = max(min(cellPx.x, cellPx.y), 4.0);
        float halfBorderPx = max(uGutterWidth * minCellPx * 0.5, 0.65);

        vec2 distToEdgePx = min(cellUv, 1.0 - cellUv) * cellPx;
        float edgeDistPx = min(distToEdgePx.x, distToEdgePx.y);
        float borderMask = 1.0 - smoothstep(halfBorderPx - 0.6, halfBorderPx + 0.6, edgeDistPx);
        tileCol = mix(tileCol, uBorderColor, borderMask);
    }

    fragColor = vec4(mix(origColor, clamp(tileCol, 0.0, 1.0), effectMask), 1.0);
}
