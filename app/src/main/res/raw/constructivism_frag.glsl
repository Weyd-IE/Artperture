#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform int uMode;            // 0 = POSTER (clean architectural silhouettes), 1 = LOW_POLY (triangle mesh)
uniform int uColorMode;       // 0 = PHOTO_STRONGEST, 1 = RODCHENKO, 2 = INDUSTRIAL
uniform float uShapeScale;    // normalized facet / simplification scale
uniform float uAngleRad;      // diagonal tilt angle in radians
uniform float uBeamIntensity; // 0.0 .. 1.0
uniform float uPosterGrain;   // 0.0 .. 1.0
uniform vec2 uFocalPoint;     // normalized (0..1) focal origin for beams & ring

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 gUv) {
    if (uUseLocalSource == 0) return clamp(gUv, 0.0, 1.0);
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.0, 1.0);
}

vec3 sampleGlobal(vec2 globalUv) {
    return texture(uSourceTex, globalToSourceUv(clamp(globalUv, 0.0, 1.0))).rgb;
}

float luma(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

float chromaStrength(vec3 c) {
    float maxC = max(c.r, max(c.g, c.b));
    float minC = min(c.r, min(c.g, c.b));
    float sat = (maxC > 1e-4) ? ((maxC - minC) / maxC) : 0.0;
    float lum = luma(c);
    return sat * (0.35 + 0.65 * lum) + 0.05 * lum;
}

vec3 applyGraphicPalette(vec3 baseCol, float lum, float score) {
    if (uColorMode == 0) {
        // PHOTO_STRONGEST: preserve original photo hues & values cleanly
        return clamp(baseCol, 0.0, 1.0);
    } else if (uColorMode == 1) {
        // RODCHENKO: Ink Black, Aged Cream, Crimson Red
        vec3 ink = vec3(0.08, 0.08, 0.09);
        vec3 cream = vec3(0.93, 0.89, 0.81);
        vec3 crimson = vec3(0.79, 0.16, 0.13);
        if (lum < 0.34) return ink;
        if (lum > 0.68) return cream;
        return (score > 0.18) ? crimson : mix(ink, cream, 0.52);
    } else {
        // INDUSTRIAL: Charcoal, Warm Paper, Ochre Gold, Steel Slate
        vec3 charcoal = vec3(0.09, 0.10, 0.12);
        vec3 paper = vec3(0.90, 0.86, 0.78);
        vec3 ochre = vec3(0.84, 0.60, 0.16);
        vec3 steel = vec3(0.33, 0.38, 0.42);
        if (lum < 0.28) return charcoal;
        if (lum > 0.70) return paper;
        return (score > 0.16) ? ochre : steel;
    }
}

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

mat2 rot2(float a) {
    float c = cos(a);
    float s = sin(a);
    return mat2(c, -s, s, c);
}

void main() {
    vec3 origColor = sampleGlobal(vGlobalUv);
    float maskVal = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
    float effectMask = maskVal * clamp(uOpacity, 0.0, 1.0);

    if (effectMask <= 0.001) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    float minDim = max(min(uResolution.x, uResolution.y), 1.0);
    vec2 aspectScale = uResolution / minDim;

    vec3 baseGraphic;
    float edgeHighlight = 0.0;

    if (uMode == 0) {
        // POSTER MODE: Broad unbroken architectural/subject silhouette planes (Constructivist poster)
        float spread = clamp(uShapeScale, 0.02, 0.14) * 0.12;
        vec3 sumCol = origColor;
        float wSum = 1.0;
        for (int y = -2; y <= 2; ++y) {
            for (int x = -2; x <= 2; ++x) {
                if (x == 0 && y == 0) continue;
                vec2 sampleUv = vGlobalUv + vec2(float(x), float(y)) * spread / aspectScale;
                vec3 s = sampleGlobal(sampleUv);
                float rangeW = exp(-dot(s - origColor, s - origColor) * 14.0);
                float spatialW = exp(-float(x * x + y * y) * 0.22);
                float w = rangeW * spatialW;
                sumCol += s * w;
                wSum += w;
            }
        }
        vec3 smoothCol = sumCol / max(wSum, 1e-4);
        float sLum = max(luma(smoothCol), 1e-3);
        // Posterize into 4 clean graphic value planes while keeping source hue proportions
        float posterLum = floor(sLum * 4.0 + 0.35) / 4.0;
        vec3 posterPhoto = clamp(smoothCol * (max(posterLum, 0.06) / sLum), 0.0, 1.0);
        baseGraphic = applyGraphicPalette(posterPhoto, sLum, chromaStrength(smoothCol));

        // Crisp silhouette edge ink
        vec2 px = vec2(2.0) / max(uResolution, vec2(1.0));
        float gX = abs(luma(sampleGlobal(vGlobalUv + vec2(px.x, 0.0))) - luma(sampleGlobal(vGlobalUv - vec2(px.x, 0.0))));
        float gY = abs(luma(sampleGlobal(vGlobalUv + vec2(0.0, px.y))) - luma(sampleGlobal(vGlobalUv - vec2(0.0, px.y))));
        edgeHighlight = smoothstep(0.10, 0.32, gX + gY);
    } else {
        // LOW_POLY MODE: Tilted polygonal/triangular mesh facets
        float cellSize = max(uShapeScale, 0.015);
        mat2 R = rot2(-uAngleRad);
        mat2 Rinv = rot2(uAngleRad);

        vec2 p = R * ((vGlobalUv - 0.5) * aspectScale);
        vec2 gridCoord = p / cellSize;
        vec2 cellIdx = floor(gridCoord);
        vec2 f = fract(gridCoord);

        float parity = mod(cellIdx.x + cellIdx.y, 2.0);
        bool upperTri = (parity < 0.5) ? (f.x + f.y > 1.0) : (f.x > f.y);
        float edgeDist = (parity < 0.5)
            ? min(min(f.x, 1.0 - f.x), min(min(f.y, 1.0 - f.y), abs(f.x + f.y - 1.0) * 0.7071))
            : min(min(f.x, 1.0 - f.x), min(min(f.y, 1.0 - f.y), abs(f.x - f.y) * 0.7071));

        vec2 triCenterLocal = (parity < 0.5)
            ? (upperTri ? vec2(0.68, 0.68) : vec2(0.32, 0.32))
            : (upperTri ? vec2(0.68, 0.32) : vec2(0.32, 0.68));
        vec2 pCenter = (cellIdx + triCenterLocal) * cellSize;
        float tapSpread = cellSize * 0.24;

        vec2 offsets[5];
        offsets[0] = vec2(0.0, 0.0);
        offsets[1] = vec2(tapSpread, 0.0);
        offsets[2] = vec2(-tapSpread, 0.0);
        offsets[3] = vec2(0.0, tapSpread);
        offsets[4] = vec2(0.0, -tapSpread);

        vec3 strongestColor = origColor;
        float bestScore = -1.0;
        vec3 sumColor = vec3(0.0);

        for (int i = 0; i < 5; ++i) {
            vec2 sampleUv = (Rinv * (pCenter + offsets[i])) / aspectScale + 0.5;
            vec3 s = sampleGlobal(sampleUv);
            sumColor += s;
            float score = chromaStrength(s);
            if (score > bestScore) {
                bestScore = score;
                strongestColor = s;
            }
        }
        vec3 meanColor = sumColor * 0.2;
        float facetLum = luma(meanColor);
        vec3 faithfulFacet = mix(meanColor, strongestColor, 0.55);
        baseGraphic = applyGraphicPalette(faithfulFacet, facetLum, bestScore);
        edgeHighlight = 1.0 - smoothstep(0.015, 0.055, edgeDist);
    }

    // Analytical Constructivist radiating beams, tilted bar & target ring anchored at uFocalPoint
    vec3 result = baseGraphic;
    if (uBeamIntensity > 0.001) {
        vec2 focalAsp = uFocalPoint * aspectScale;
        vec2 dFocal = vGlobalUv * aspectScale - focalAsp;
        float dist = length(dFocal);
        float ang = ((abs(dFocal.x) + abs(dFocal.y) > 1e-6) ? atan(dFocal.y, dFocal.x) : 0.0) - uAngleRad;

        float rayWave = cos(ang * 12.0);
        float rays = smoothstep(0.45, 0.52, rayWave) * smoothstep(0.04, 0.18, dist);

        vec2 barCoord = rot2(-uAngleRad) * dFocal;
        float barMask = 1.0 - smoothstep(0.026, 0.030, abs(barCoord.y));
        float ringMask = 1.0 - smoothstep(0.010, 0.014, abs(dist - 0.18));

        vec3 focalSample = sampleGlobal(uFocalPoint);
        vec3 accentColor = (uColorMode == 0)
            ? mix(focalSample * 1.15, vec3(0.95, 0.92, 0.86), 0.22)
            : ((uColorMode == 1) ? vec3(0.79, 0.16, 0.13) : vec3(0.84, 0.60, 0.16));
        vec3 barColor = (uColorMode == 0) ? baseGraphic * 0.35 : vec3(0.08, 0.08, 0.09);

        // In POSTER mode, keep bright rays subtly stronger in sky/background luminance bands
        float bgBias = (uMode == 0) ? smoothstep(0.18, 0.65, luma(origColor) + 0.15) : 1.0;
        float beamAmt = clamp(uBeamIntensity, 0.0, 1.0);
        result = mix(result, mix(result, accentColor, 0.55), rays * beamAmt * 0.68 * bgBias);
        result = mix(result, accentColor, ringMask * beamAmt * 0.78);
        result = mix(result, barColor, barMask * beamAmt * 0.48);
    }

    // Crisp graphic ink edges + subtle diagonal lithograph grain
    if (uPosterGrain > 0.001) {
        float g = clamp(uPosterGrain, 0.0, 1.0);
        result = mix(result, vec3(0.07, 0.07, 0.08), edgeHighlight * g * 0.55);

        vec2 printCoord = rot2(0.52) * (vGlobalUv * aspectScale * 180.0);
        float dotPattern = sin(printCoord.x) * sin(printCoord.y);
        float paperNoise = hash21(floor(vGlobalUv * aspectScale * 320.0)) - 0.5;
        result += (dotPattern * 0.032 + paperNoise * 0.04) * g;
    }

    result = clamp(result, 0.0, 1.0);
    fragColor = vec4(mix(origColor, result, effectMask), 1.0);
}
