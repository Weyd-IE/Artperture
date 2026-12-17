#version 300 es
precision highp float;

const int MAX_ANCHORS = 6;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform int uAnchorCount;
uniform vec4 uAnchors[MAX_ANCHORS]; // xy = uv, z = radius, w = strength
uniform float uPullStrength;        // 0 .. 1
uniform float uTwistStrength;       // 0 .. 1
uniform float uEventHorizon;        // 0 .. 1
uniform float uEinsteinRing;        // 0 .. 1
uniform float uChromaticFringe;     // 0 .. 1

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 gUv) {
    if (uUseLocalSource == 0) return clamp(gUv, 0.0, 1.0);
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.0, 1.0);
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

    int count = clamp(uAnchorCount, 1, MAX_ANCHORS);
    float pullAmt = clamp(uPullStrength, 0.0, 1.0);
    float twistAmt = clamp(uTwistStrength, 0.0, 1.0);
    float ehRatio = clamp(uEventHorizon, 0.0, 1.0);
    float ringAmt = clamp(uEinsteinRing, 0.0, 1.0);
    float chromaAmt = clamp(uChromaticFringe, 0.0, 1.0);

    vec2 warpedPos = pos;
    float horizonDark = 0.0;
    float ringGlow = 0.0;
    vec2 ringDir = vec2(1.0, 0.0);

    for (int i = 0; i < MAX_ANCHORS; ++i) {
        if (i >= count) break;
        vec2 center = uAnchors[i].xy * aspectScale;
        float radius = max(uAnchors[i].z, 0.06);
        float str = max(uAnchors[i].w, 0.1);

        vec2 rel = warpedPos - center;
        float r = length(rel);
        float rNorm = r / radius;

        if (rNorm < 2.2) {
            float falloff = exp(-rNorm * rNorm * 1.45);
            // Kamui / Black-Hole inward spiral twist + gravitational lensing magnification
            float angle = twistAmt * 4.2 * str * exp(-rNorm * 1.75);
            float ca = cos(angle);
            float sa = sin(angle);
            vec2 rotated = vec2(ca * rel.x - sa * rel.y, sa * rel.x + ca * rel.y);

            // Pull surrounding UVs outward in sample space (visually sucks image inward toward center)
            float radialStretch = 1.0 + pullAmt * 0.85 * str * falloff;
            warpedPos = center + rotated * radialStretch;

            float ehR = radius * (0.04 + 0.34 * ehRatio);
            if (ehRatio > 0.01) {
                float ehMask = 1.0 - smoothstep(ehR * 0.72, ehR * 1.08, r);
                horizonDark = max(horizonDark, ehMask);
            }

            // Bright chromatic Einstein-ring lensing fringe just outside the event horizon
            float ringR = max(ehR * 1.24, radius * 0.14);
            float ringWidth = max(radius * 0.11, 0.012);
            float ringBand = exp(-pow((r - ringR) / ringWidth, 2.0));
            if (ringBand > ringGlow) {
                ringGlow = ringBand;
                ringDir = (r > 1e-4) ? (rel / r) : vec2(1.0, 0.0);
            }
        }
    }

    vec2 sampleUv = clamp(warpedPos / aspectScale, 0.0, 1.0);
    float disp = chromaAmt * (0.002 + 0.014 * ringGlow);
    vec2 dispStep = (ringDir * disp) / aspectScale;

    float cr = texture(uSourceTex, globalToSourceUv(sampleUv + dispStep)).r;
    float cg = texture(uSourceTex, globalToSourceUv(sampleUv)).g;
    float cb = texture(uSourceTex, globalToSourceUv(sampleUv - dispStep)).b;
    vec3 lensedCol = vec3(cr, cg, cb);

    // Subtle Einstein ring luminance & spectral prism highlight
    vec3 ringTint = mix(vec3(0.62, 0.86, 1.0), vec3(1.0, 0.82, 0.56), 0.5 + 0.5 * ringDir.x);
    lensedCol += ringTint * ringGlow * ringAmt * 0.65;
    lensedCol = mix(lensedCol, vec3(0.01, 0.01, 0.02), horizonDark);
    lensedCol = clamp(lensedCol, 0.0, 1.0);

    fragColor = vec4(mix(origColor, lensedCol, effectMask), 1.0);
}
