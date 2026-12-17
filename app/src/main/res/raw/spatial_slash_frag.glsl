#version 300 es
precision highp float;

const int MAX_SLASHES = 4;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform int uSlashCount;
uniform vec4 uSlashes[MAX_SLASHES]; // xy = P1, zw = P2
uniform float uOffsetAmount;        // 0 .. 1
uniform float uTearOpen;            // 0 .. 1
uniform float uSeamWidth;           // 0 .. 1
uniform float uChromaticFringe;     // 0 .. 1
uniform float uGlowIntensity;       // 0 .. 1
uniform vec3 uSeamColor;
uniform float uEdgeIrregularity;    // 0 .. 1
uniform float uVoidDepth;           // 0 .. 1

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 gUv) {
    if (uUseLocalSource == 0) return clamp(gUv, 0.0, 1.0);
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.0, 1.0);
}

float hash11(float p) {
    p = fract(p * 0.1031);
    p *= p + 33.33;
    p *= p + p;
    return fract(p);
}

float hash21(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

// Piecewise-linear (angular!) 1D fracture noise — produces crisp crystalline facets, never blobby sine waves
float linearNoise1D(float x) {
    float i = floor(x);
    float f = fract(x);
    return mix(hash11(i), hash11(i + 1.0), f);
}

float smoothNoise1D(float x) {
    float i = floor(x);
    float f = fract(x);
    float u = f * f * (3.0 - 2.0 * f);
    return mix(hash11(i), hash11(i + 1.0), u);
}

float noise2D(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

// Ridged 2-octave dimensional filament noise for internal spatial depth inside the void
float ridgedFbm2(vec2 p) {
    float n1 = 1.0 - abs(noise2D(p) * 2.0 - 1.0);
    p = mat2(0.80, -0.60, 0.60, 0.80) * p * 2.25 + vec2(5.3, 1.9);
    float n2 = 1.0 - abs(noise2D(p) * 2.0 - 1.0);
    return 0.62 * n1 * n1 + 0.38 * n2 * n2;
}

// Tight smooth minimum so crossed voids unify into one sharp-cornered rupture without inner seams
float smin(float a, float b, float k) {
    if (k <= 1e-5) return min(a, b);
    float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
    return mix(b, a, h) - k * h * (1.0 - h);
}

// Evaluate one slash's angular crystalline fracture path and exact finite-endpoint SDF
void evalSlash(
    vec2 pos,
    vec2 a,
    vec2 b,
    int idx,
    float tearAmt,
    float irregAmt,
    out float voidSdf,
    out float rawCurveDist,
    out vec2 lipNormal,
    out float tSeg,
    out float segLen,
    out vec2 dir,
    out vec2 norm,
    out float signedDist,
    out float maxLipW,
    out float endpointDist
) {
    vec2 ab = b - a;
    segLen = max(length(ab), 1e-4);
    dir = ab / segLen;
    norm = vec2(-dir.y, dir.x);

    float along = dot(pos - a, dir);
    signedDist = dot(pos - a, norm);
    tSeg = clamp(along / segLen, 0.0, 1.0);
    endpointDist = max(0.0, max(-along, along - segLen));

    float sSeed = float(idx) * 13.73 + dot(a + b, vec2(7.19, 11.43));
    float envSin = sin(tSeg * 3.14159265);

    // Crisp piecewise-linear angular kinks along the cut centerline, strictly pinned to 0 at endpoints
    float kinkCoarse = (linearNoise1D(tSeg * 5.0 + sSeed) - 0.5) * 2.0;
    float kinkFine = (linearNoise1D(tSeg * 14.0 + sSeed * 2.7) - 0.5) * 2.0;
    float centerWander = envSin * (0.68 * kinkCoarse + 0.32 * kinkFine)
                       * (0.002 + 0.013 * irregAmt) * clamp(segLen, 0.25, 1.15);

    // Asymmetric skewed tear profile with razor-sharp needle endpoints
    float peakShift = 0.34 + 0.32 * hash11(sSeed * 2.1);
    float skewT = (tSeg < peakShift)
        ? (0.5 * tSeg / max(peakShift, 0.05))
        : (0.5 + 0.5 * (tSeg - peakShift) / max(1.0 - peakShift, 0.05));
    // Sharper exponent near tips for authentic blade-like slash termination
    float baseProfile = pow(max(sin(skewT * 3.14159265), 0.0), 1.08 + 0.28 * (1.0 - irregAmt));

    float lenScale = clamp(segLen / 0.80, 0.40, 1.12);
    maxLipW = tearAmt * 0.056 * lenScale;

    // Independent angular faceted modulation for each torn lip (breaks mirror symmetry without wavy blobs)
    float jagPos = (linearNoise1D(tSeg * 9.0 + sSeed * 1.4) - 0.5) * 0.65
                 + (linearNoise1D(tSeg * 23.0 + sSeed * 3.3) - 0.5) * 0.35;
    float jagNeg = (linearNoise1D(tSeg * 8.5 + sSeed * 2.6 + 4.2) - 0.5) * 0.65
                 + (linearNoise1D(tSeg * 21.0 + sSeed * 4.1 + 1.7) - 0.5) * 0.35;

    float modPos = clamp(1.0 + irregAmt * jagPos * 0.95, 0.42, 1.55);
    float modNeg = clamp(1.0 + irregAmt * jagNeg * 0.95, 0.42, 1.55);

    vec2 curvePt = a + dir * (tSeg * segLen) + norm * centerWander;
    vec2 toCurve = pos - curvePt;
    rawCurveDist = length(toCurve);

    float warpedSigned = dot(toCurve, norm);
    float lipMod = (warpedSigned >= 0.0) ? modPos : modNeg;
    float lipW = maxLipW * baseProfile * lipMod;

    // Exact finite-segment signed distance (0 on lip, <0 inside void, >0 outside; radial from endpoints)
    voidSdf = rawCurveDist - lipW;
    lipNormal = (rawCurveDist > 1e-5) ? (toCurve / rawCurveDist) : norm;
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
    vec2 pos = vGlobalUv * aspectScale;
    float pxW = max(1.0 / minDim, 0.0008);

    int count = clamp(uSlashCount, 1, MAX_SLASHES);
    float offAmt = clamp(uOffsetAmount, 0.0, 1.0);
    float tearAmt = clamp(uTearOpen, 0.0, 1.0);
    float seamAmt = clamp(uSeamWidth, 0.0, 1.0);
    float fringeAmt = clamp(uChromaticFringe, 0.0, 1.0);
    float glowAmt = clamp(uGlowIntensity, 0.0, 1.0);
    float irregAmt = clamp(uEdgeIrregularity, 0.0, 1.0);
    float voidDepthAmt = clamp(uVoidDepth, 0.0, 1.0);

    // Unified SDF state across all 1..4 slashes
    float unionSdf = 1e9;
    vec2 unionNorm = vec2(0.0, 1.0);
    vec2 domDir = vec2(1.0, 0.0);
    vec2 domCenter = vec2(0.5);
    float domTSeg = 0.5;
    float domEndpointDist = 1e9;
    float domMaxLipW = 0.04;
    float domSeed = 1.0;

    vec2 totalShift = vec2(0.0);
    vec2 edgeWarp = vec2(0.0);
    // Tight smin keeps crossed intersections razor-sharp while unifying the void seamlessly
    float smoothK = mix(0.0008, 0.0042, tearAmt);

    for (int i = 0; i < MAX_SLASHES; ++i) {
        if (i >= count) break;
        vec2 a = uSlashes[i].xy * aspectScale;
        vec2 b = uSlashes[i].zw * aspectScale;

        float vSdf, rDist, tSeg, segLen, sDist, mLipW, epDist;
        vec2 lNorm, dir, norm;
        evalSlash(pos, a, b, i, tearAmt, irregAmt, vSdf, rDist, lNorm, tSeg, segLen, dir, norm, sDist, mLipW, epDist);

        if (vSdf < unionSdf) {
            unionNorm = lNorm;
            domDir = dir;
            domCenter = 0.5 * (a + b);
            domTSeg = tSeg;
            domEndpointDist = epDist;
            domMaxLipW = max(mLipW, 0.012);
            domSeed = float(i) * 13.73 + dot(a + b, vec2(7.19, 11.43));
        }
        unionSdf = (i == 0) ? vSdf : smin(unionSdf, vSdf, smoothK);

        // Seamless endpoint-healed cleave displacement:
        // Razor-sharp ±1 step across the slash itself, smoothly crossing 0 past the endpoints (ZERO trailing seam!)
        float dOut = max(vSdf, 0.0);
        float tipTaper = exp(-epDist * (5.5 + 2.2 / max(segLen, 0.35)));
        float sideRaw = dot(lNorm, norm);
        float smoothSide;
        if (epDist <= 1e-5) {
            smoothSide = (sideRaw >= 0.0) ? 1.0 : -1.0;
        } else {
            // Smoothly heals the cleave discontinuity into continuous space right past each endpoint
            float healW = epDist * 1.45 + 0.002;
            float u = clamp(sDist / healW, -1.0, 1.0);
            smoothSide = u * (1.5 - 0.5 * u * u);
        }

        // Opposite directional cleave along slash tangent (fades gently near endpoints too)
        float segEndEase = smoothstep(0.0, 0.06, tSeg) * smoothstep(1.0, 0.94, tSeg);
        float shearFalloff = exp(-dOut * 3.4) * tipTaper * (0.20 + 0.80 * segEndEase);
        totalShift += dir * (smoothSide * offAmt * 0.066 * shearFalloff);

        // Physical outward parting of the two halves when tear is open
        if (tearAmt > 0.002) {
            float partFalloff = exp(-dOut * 5.6) * tipTaper;
            float localPush = mLipW * (0.65 + 0.35 * sin(tSeg * 3.14159265));
            totalShift -= lNorm * (localPush * partFalloff);
        }

        // Subtle gravitational lensing pull right along the torn lip
        float rimWarpFalloff = exp(-dOut * 20.0) * tipTaper * segEndEase;
        edgeWarp += lNorm * (rimWarpFalloff * (0.006 + 0.011 * tearAmt) * (0.45 + 0.55 * offAmt));
    }

    // Soft-cap combined multi-slash displacement and guard borders against UV clamp-streaking
    vec2 combinedShift = totalShift + edgeWarp;
    float shiftMag = length(combinedShift);
    if (shiftMag > 1e-5) {
        float cappedMag = shiftMag / (1.0 + shiftMag * 5.5);
        combinedShift *= (cappedMag / shiftMag);
    }
    float borderDist = min(min(vGlobalUv.x, 1.0 - vGlobalUv.x), min(vGlobalUv.y, 1.0 - vGlobalUv.y));
    float borderGuard = smoothstep(0.0, 0.045, borderDist);
    vec2 shiftedUv = clamp(vGlobalUv + (combinedShift * borderGuard) / aspectScale, 0.001, 0.999);

    // 1. Sample displaced photograph with strictly localized chromatic fringe near the fracture
    float dOutside = max(unionSdf, 0.0);
    float tipFadeAll = exp(-domEndpointDist * 18.0);
    float fringeZone = exp(-dOutside * 22.0) * tipFadeAll;
    float disp = fringeAmt * (0.0010 + 0.0095 * fringeZone) * (0.35 + 0.65 * max(offAmt, tearAmt));
    vec2 dispStep = (unionNorm * disp * borderGuard) / aspectScale;

    vec3 cleavedCol = vec3(
        texture(uSourceTex, globalToSourceUv(clamp(shiftedUv + dispStep, 0.001, 0.999))).r,
        texture(uSourceTex, globalToSourceUv(shiftedUv)).g,
        texture(uSourceTex, globalToSourceUv(clamp(shiftedUv - dispStep, 0.001, 0.999))).b
    );

    // 2. Unified Dimensional Void Interior (unionSdf < 0)
    //    Layered 3D abyss: recessed refracted photo wall + parallax spatial echo + subtle ridged energy filaments
    float edgeNoise = smoothNoise1D(domTSeg * 34.0 + domSeed * 2.3);
    float fineSpark = smoothNoise1D(domTSeg * 88.0 + domSeed * 5.1);
    float edgeMod = mix(1.0, 0.45 + 0.95 * edgeNoise, irregAmt);

    float voidMask = 0.0;
    if (tearAmt > 0.002 && unionSdf < pxW * 1.5) {
        voidMask = 1.0 - smoothstep(-pxW * 0.55, pxW * 0.75, unionSdf);
    }

    if (voidMask > 0.001) {
        float depthRaw = clamp(-unionSdf / max(domMaxLipW * 0.95, 0.010), 0.0, 1.0);
        float depthCurve = pow(depthRaw, mix(0.68, 1.25, voidDepthAmt));

        // Anisotropic ridged spatial folds inside the dimensional rift
        vec2 slashPerp = vec2(-domDir.y, domDir.x);
        vec2 voidCoord = vec2(dot(pos - domCenter, domDir) * 11.0, dot(pos - domCenter, slashPerp) * 24.0);
        float ridge1 = ridgedFbm2(voidCoord + vec2(domSeed * 0.41, depthRaw * 2.8));
        float ridge2 = ridgedFbm2(voidCoord * 1.85 + vec2(-domSeed * 0.29, 3.7 - depthRaw * 4.2));
        float filaments = pow(clamp(ridge1 * 0.7 + ridge2 * 0.55, 0.0, 1.0), 2.2);

        // Recessed inner-wall refraction: darkened slice of the photograph bending down into the chasm lip
        float wallBand = exp(-max(-unionSdf, 0.0) / max(domMaxLipW * 0.34, 0.008));
        vec2 wallUv = clamp(
            vGlobalUv + (unionNorm * (0.022 * (1.0 - wallBand)) + domDir * (0.014 * depthRaw)) * borderGuard / aspectScale,
            0.001, 0.999
        );
        vec3 wallGhost = texture(uSourceTex, globalToSourceUv(wallUv)).rgb * (0.34 * wallBand * (1.0 - 0.45 * voidDepthAmt));

        // Deep dimensional parallax echo (very faint, shifted/compressed reflection deep inside the rift)
        vec2 echoUv = clamp(
            domCenter / aspectScale + ((pos - domCenter) * (1.35 + 0.35 * depthRaw) + domDir * 0.04) / aspectScale,
            0.001, 0.999
        );
        vec3 echoSample = texture(uSourceTex, globalToSourceUv(echoUv)).rgb;
        float echoLuma = dot(echoSample, vec3(0.299, 0.587, 0.114));
        vec3 echoCol = mix(vec3(echoLuma), echoSample, 0.45) * (0.14 * (1.0 - depthCurve * 0.75) * (1.0 - 0.55 * voidDepthAmt));

        // Deep obsidian abyss base + subtle dimensional energy veins (scales cleanly with uSeamColor & uVoidDepth)
        vec3 abyssCore = mix(vec3(0.026, 0.028, 0.042), vec3(0.008, 0.010, 0.018), voidDepthAmt);
        vec3 innerGlow = uSeamColor * (
            0.28 * wallBand * (0.45 + 0.55 * glowAmt)
            + 0.24 * filaments * (0.30 + 0.70 * glowAmt) * (1.0 - depthCurve * 0.52)
        );
        vec3 voidCol = abyssCore + innerGlow + wallGhost + echoCol;
        // Deepest center of crossed intersections drops darker for strong 3D chasm depth
        voidCol *= mix(1.0, 0.38, smoothstep(0.45, 1.35, depthRaw) * voidDepthAmt);

        cleavedCol = mix(cleavedCol, voidCol, voidMask);
    }

    // 3. Layered Dimensional Fracture Edges (evaluated ONCE on the unified SDF — ZERO lines inside overlapping voids!)
    //    Strictly finite at endpoints (ZERO infinite glowing tails!)
    float endTaper = 1.0 - smoothstep(0.0, max(0.018, 0.042 * seamAmt), domEndpointDist);
    float tipPinch = smoothstep(0.0, 0.09, domTSeg) * smoothstep(1.0, 0.91, domTSeg);
    float seamVis = endTaper * mix(0.18, 1.0, tipPinch);

    float coreBaseW = mix(pxW * 0.95, pxW * 3.8, seamAmt) * (0.68 + 0.58 * edgeMod);
    float haloBaseW = mix(pxW * 4.5, pxW * 22.0, seamAmt) * (0.50 + 0.50 * glowAmt);
    float dLip = abs(unionSdf);

    // 3a. Crisp contact shadow just outside the torn lip (grounds the cut in 3D without muddying bright backgrounds)
    float shadowW = mix(pxW * 3.5, pxW * 11.0, 0.30 + 0.70 * tearAmt);
    float lipShadow = (1.0 - smoothstep(0.0, shadowW, dOutside)) * (1.0 - voidMask) * endTaper * tipPinch * (0.22 + 0.22 * voidDepthAmt);
    cleavedCol *= (1.0 - lipShadow);

    // 3b. Directional, varied energy rim (breaks uniform neon-tube look!)
    vec2 lightDir2D = normalize(vec2(-0.55, -0.83));
    float sideLit = 0.45 + 0.55 * clamp(dot(unionNorm, lightDir2D) * 0.5 + 0.5, 0.0, 1.0);
    float energyVar = mix(1.0, 0.42 + 0.88 * pow(fineSpark, 1.35), irregAmt);

    // Thin incandescent core strictly at unionSdf == 0
    float coreMask = (1.0 - smoothstep(coreBaseW * 0.15, coreBaseW, dLip)) * seamVis;
    // Directional luminous rim hugging the exposed lip
    float rimMask = (1.0 - smoothstep(0.0, coreBaseW * 2.5, dLip)) * seamVis * sideLit;
    // Soft outer atmospheric energy glow (strictly bounded at endpoints, never washes out the photo)
    float outerHalo = exp(-dOutside / max(haloBaseW, 0.002)) * (1.0 - voidMask * 0.85) * endTaper * tipPinch;

    // Color-preserving energy compositing: only the slash core/rim/halo carry uSeamColor
    vec3 hotCoreCol = mix(uSeamColor, min(uSeamColor * 1.20 + vec3(0.62), vec3(1.0)), 0.30 + 0.70 * glowAmt * energyVar);
    vec3 rimCol = mix(uSeamColor * 0.90, hotCoreCol, 0.30);

    // Dark recessed micro-fissure right on closed cuts when glow is low
    if (tearAmt < 0.05) {
        cleavedCol = mix(cleavedCol, cleavedCol * 0.18, coreMask * (1.0 - glowAmt * 0.75));
    }

    cleavedCol += uSeamColor * outerHalo * glowAmt * 0.34 * sideLit;
    cleavedCol += rimCol * rimMask * (0.24 + 0.54 * glowAmt) * energyVar;
    cleavedCol = mix(cleavedCol, hotCoreCol, clamp(coreMask * (0.48 + 0.48 * glowAmt) * energyVar, 0.0, 0.96));

    cleavedCol = clamp(cleavedCol, 0.0, 1.0);
    fragColor = vec4(mix(origColor, cleavedCol, effectMask), 1.0);
}
