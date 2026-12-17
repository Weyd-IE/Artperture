#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

const int MAX_CURVE_POINTS = 6;

uniform vec2 uP0;
uniform vec2 uP1;
uniform vec2 uP2;
uniform int uCurveCount;
uniform vec2 uCurvePoints[MAX_CURVE_POINTS];
uniform int uTrailCount;     // 3..14
uniform float uFadeStrength; // 0..1
uniform float uOutlineGlow;  // 0..1
uniform int uLayerOrder;     // 0 = OVER_SUBJECT (duplicates over), 1 = UNDER_SUBJECT (duplicates under)
uniform vec3 uColorStart;
uniform vec3 uColorMid;
uniform vec3 uColorEnd;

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

vec2 evalBezier(float t) {
    int n = clamp(uCurveCount, 3, MAX_CURVE_POINTS);
    float segF = clamp(t, 0.0, 0.9999) * float(n - 1);
    int idx = int(floor(segF));
    float u = fract(segF);

    int i0 = max(idx - 1, 0);
    int i1 = clamp(idx, 0, n - 1);
    int i2 = clamp(idx + 1, 0, n - 1);
    int i3 = min(idx + 2, n - 1);

    vec2 p0 = uCurvePoints[i0];
    vec2 p1 = uCurvePoints[i1];
    vec2 p2 = uCurvePoints[i2];
    vec2 p3 = uCurvePoints[i3];

    // Smooth Catmull-Rom multi-bend spline passing cleanly through all curve waypoints
    float u2 = u * u;
    float u3 = u2 * u;
    return 0.5 * (
        (2.0 * p1) +
        (-p0 + p2) * u +
        (2.0 * p0 - 5.0 * p1 + 4.0 * p2 - p3) * u2 +
        (-p0 + 3.0 * p1 - 3.0 * p2 + p3) * u3
    );
}

vec3 sampleGradient(float t) {
    float tc = clamp(t, 0.0, 1.0);
    return (tc < 0.5)
        ? mix(uColorStart, uColorMid, tc * 2.0)
        : mix(uColorMid, uColorEnd, (tc - 0.5) * 2.0);
}

void main() {
    vec3 origColor = texture(uSourceTex, globalToSourceUv(vGlobalUv)).rgb;
    float opacity = clamp(uOpacity, 0.0, 1.0);
    if (opacity <= 0.001) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    float selfMask = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
    int count = clamp(uTrailCount, 3, 14);
    float fade = clamp(uFadeStrength, 0.0, 1.0);
    float glowAmt = clamp(uOutlineGlow, 0.0, 1.0);
    vec2 texel = 1.5 / max(uResolution, vec2(1.0));

    // Anchor end of curve uP2 at the subject's current position; echoes trail back toward uP0
    vec3 trailAccum = origColor;
    float trailCoverage = 0.0;

    for (int i = 0; i < 14; ++i) {
        if (i >= count) break;
        // t goes from 0.0 (oldest/farthest echo at uP0) to ~0.92 (closest echo near uP2)
        float t = float(i) / float(count);
        vec2 endAnchor = uCurvePoints[clamp(uCurveCount, 3, MAX_CURVE_POINTS) - 1];
        vec2 offset = evalBezier(t) - endAnchor;
        vec2 sampleUv = vGlobalUv - offset;

        if (sampleUv.x < 0.0 || sampleUv.x > 1.0 || sampleUv.y < 0.0 || sampleUv.y > 1.0) continue;

        float echoMask = texture(uMaskTex, sampleUv).r;
        if (echoMask <= 0.04) continue;

        vec3 echoSrc = texture(uSourceTex, globalToSourceUv(sampleUv)).rgb;
        float echoLum = luma(echoSrc);

        // Preserve internal dark linework & cel detail like Edgerunners Sandevistan afterimages
        float ml = texture(uMaskTex, clamp(sampleUv + vec2(texel.x, 0.0), 0.0, 1.0)).r;
        float mr = texture(uMaskTex, clamp(sampleUv - vec2(texel.x, 0.0), 0.0, 1.0)).r;
        float mu = texture(uMaskTex, clamp(sampleUv + vec2(0.0, texel.y), 0.0, 1.0)).r;
        float md = texture(uMaskTex, clamp(sampleUv - vec2(0.0, texel.y), 0.0, 1.0)).r;
        float edgeRim = clamp(abs(ml - mr) + abs(mu - md), 0.0, 1.0);

        vec3 gradCol = sampleGradient(t);
        float shade = smoothstep(0.08, 0.88, echoLum);
        vec3 echoCol = mix(gradCol * 0.24, gradCol * 1.18, shade);
        echoCol += gradCol * edgeRim * glowAmt * 0.95;
        echoCol = clamp(echoCol, 0.0, 1.0);

        float ageAlpha = mix(1.0 - fade * 0.72, 0.94, t) * smoothstep(0.05, 0.35, echoMask);
        trailAccum = mix(trailAccum, echoCol, ageAlpha);
        trailCoverage = max(trailCoverage, ageAlpha);
    }

    vec3 outCol;
    if (uLayerOrder == 1) {
        // UNDER_SUBJECT: Crisp original masked subject stands cleanly in front of the afterimage trail
        outCol = mix(trailAccum, origColor, smoothstep(0.25, 0.65, selfMask));
    } else {
        // OVER_SUBJECT: Afterimage duplicates layer over the subject
        outCol = trailAccum;
    }

    fragColor = vec4(mix(origColor, outCol, opacity), 1.0);
}
