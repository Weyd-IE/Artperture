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
uniform float uSeamWidth;           // 0 .. 1
uniform float uChromaticFringe;     // 0 .. 1
uniform float uGlowIntensity;       // 0 .. 1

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

    int count = clamp(uSlashCount, 1, MAX_SLASHES);
    float offAmt = clamp(uOffsetAmount, 0.0, 1.0) * 0.075;
    float seamBase = mix(0.002, 0.014, clamp(uSeamWidth, 0.0, 1.0));
    float fringeAmt = clamp(uChromaticFringe, 0.0, 1.0);
    float glowAmt = clamp(uGlowIntensity, 0.0, 1.0);

    vec2 totalShift = vec2(0.0);
    float seamCore = 0.0;
    float seamHalo = 0.0;
    vec2 seamNormal = vec2(0.0, 1.0);

    for (int i = 0; i < MAX_SLASHES; ++i) {
        if (i >= count) break;
        vec2 a = uSlashes[i].xy * aspectScale;
        vec2 b = uSlashes[i].zw * aspectScale;
        vec2 ab = b - a;
        float abLen = max(length(ab), 1e-4);
        vec2 dir = ab / abLen;
        vec2 norm = vec2(-dir.y, dir.x);

        float signedDist = dot(pos - a, norm);
        float along = dot(pos - a, dir);
        float absDist = abs(signedDist);

        // Cleave extends across the plane along the line direction; soft taper past endpoints
        float sideSign = (signedDist >= 0.0) ? 1.0 : -1.0;
        float influence = exp(-absDist * 2.2);
        totalShift += dir * (sideSign * offAmt * (0.55 + 0.45 * influence));

        float pxW = max(1.5 / minDim, 0.0015);
        float lineCore = 1.0 - smoothstep(seamBase * 0.3, seamBase + pxW, absDist);
        float lineHalo = 1.0 - smoothstep(seamBase, seamBase * 5.0 + pxW * 3.0, absDist);

        // Slight taper far outside segment endpoints
        float segPad = 0.35;
        float segEnv = smoothstep(-segPad, 0.05, along) * (1.0 - smoothstep(abLen - 0.05, abLen + segPad, along));
        lineCore *= (0.45 + 0.55 * segEnv);
        lineHalo *= (0.35 + 0.65 * segEnv);

        if (lineCore + lineHalo > seamCore + seamHalo) {
            seamNormal = norm;
        }
        seamCore = max(seamCore, lineCore);
        seamHalo = max(seamHalo, lineHalo);
    }

    vec2 shiftedUv = clamp(vGlobalUv + totalShift / aspectScale, 0.0, 1.0);
    float disp = fringeAmt * (0.003 + 0.012 * seamHalo);
    vec2 dispStep = (seamNormal * disp) / aspectScale;

    float cr = texture(uSourceTex, globalToSourceUv(shiftedUv + dispStep)).r;
    float cg = texture(uSourceTex, globalToSourceUv(shiftedUv)).g;
    float cb = texture(uSourceTex, globalToSourceUv(shiftedUv - dispStep)).b;
    vec3 cleavedCol = vec3(cr, cg, cb);

    // Chromatic fracture seam + bright slash core
    vec3 seamTint = mix(vec3(0.45, 0.82, 1.0), vec3(1.0, 0.98, 1.0), seamCore);
    cleavedCol += seamTint * seamHalo * glowAmt * 0.48;
    cleavedCol = mix(cleavedCol, vec3(1.0, 0.99, 1.0), seamCore * (0.55 + 0.45 * glowAmt));
    cleavedCol = clamp(cleavedCol, 0.0, 1.0);

    fragColor = vec4(mix(origColor, cleavedCol, effectMask), 1.0);
}
