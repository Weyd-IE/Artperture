#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform int uShapeMode;         // 0 = MASK_REGION (inside mask sharp, outside ripples), 1 = RECT_FRAME, 2 = CIRCLE_FRAME
uniform int uRippleMode;        // 0 = LIQUID_RINGS, 1 = DOMAIN_SWIRL
uniform vec2 uCenter;
uniform vec2 uFrameSize;        // width, height in UV
uniform float uRippleFrequency; // 0 .. 1
uniform float uWarpStrength;    // 0 .. 1
uniform float uRefraction;      // 0 .. 1
uniform float uEdgeRimGlow;     // 0 .. 1
uniform int uInvertPortal;      // 0 = Warp Inside frame/mask (default), 1 = Warp Outside frame/mask

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 gUv) {
    if (uUseLocalSource == 0) return clamp(gUv, 0.0, 1.0);
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.0, 1.0);
}

float sdBox(vec2 p, vec2 b) {
    vec2 d = abs(p) - b;
    return length(max(d, 0.0)) + min(max(d.x, d.y), 0.0);
}

void main() {
    vec3 origColor = texture(uSourceTex, globalToSourceUv(vGlobalUv)).rgb;
    float opacity = clamp(uOpacity, 0.0, 1.0);
    if (opacity <= 0.001) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    float minDim = max(min(uResolution.x, uResolution.y), 1.0);
    vec2 aspectScale = uResolution / minDim;
    vec2 pos = vGlobalUv * aspectScale;
    vec2 center = uCenter * aspectScale;

    float rippleDist = 0.0;
    float warpAlpha = 0.0;
    vec2 outDir = vec2(1.0, 0.0);

    if (uShapeMode == 0) {
        // MASK_REGION: Warps inside active mask by default; uInvertPortal=1 keeps inside sharp & warps exterior
        float m = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
        float regionM = (uInvertPortal == 0) ? m : (1.0 - m);
        warpAlpha = smoothstep(0.08, 0.55, regionM);
        vec2 rel = pos - center;
        float r = max(length(rel), 1e-4);
        outDir = rel / r;

        vec2 stepUv = vec2(0.015) / aspectScale;
        float gx = texture(uMaskTex, clamp(vGlobalUv + vec2(stepUv.x, 0.0), 0.0, 1.0)).r
                 - texture(uMaskTex, clamp(vGlobalUv - vec2(stepUv.x, 0.0), 0.0, 1.0)).r;
        float gy = texture(uMaskTex, clamp(vGlobalUv + vec2(0.0, stepUv.y), 0.0, 1.0)).r
                 - texture(uMaskTex, clamp(vGlobalUv - vec2(0.0, stepUv.y), 0.0, 1.0)).r;
        vec2 grad = vec2(gx, gy);
        if (length(grad) > 0.02) {
            outDir = normalize(mix(outDir, normalize(grad), 0.65));
        }
        rippleDist = r * 0.55 + (1.0 - regionM) * 0.25;
    } else if (uShapeMode == 1) {
        // RECT_FRAME: Warps inside frame by default; uInvertPortal=1 warps outside frame
        vec2 halfSize = max(uFrameSize * 0.5, vec2(0.08)) * aspectScale;
        float d = sdBox(pos - center, halfSize);
        if (uInvertPortal == 0) {
            rippleDist = max(-d, 0.0);
            warpAlpha = 1.0 - smoothstep(-0.012, 0.0, d);
        } else {
            rippleDist = max(d, 0.0);
            warpAlpha = smoothstep(0.0, 0.012, d);
        }
        vec2 rel = pos - center;
        vec2 q = abs(rel) - halfSize;
        vec2 edgeNormal = (q.x > q.y) ? vec2(sign(rel.x), 0.0) : vec2(0.0, sign(rel.y));
        outDir = normalize(mix(normalize(rel + vec2(1e-4)), edgeNormal, 0.55));
    } else {
        // CIRCLE_FRAME: Warps inside circle by default; uInvertPortal=1 warps outside circle
        float rad = max(min(uFrameSize.x, uFrameSize.y) * 0.5, 0.08);
        vec2 rel = pos - center;
        float r = length(rel);
        float d = r - rad;
        if (uInvertPortal == 0) {
            rippleDist = max(-d, 0.0);
            warpAlpha = 1.0 - smoothstep(-0.012, 0.0, d);
        } else {
            rippleDist = max(d, 0.0);
            warpAlpha = smoothstep(0.0, 0.012, d);
        }
        outDir = (r > 1e-4) ? (rel / r) : vec2(1.0, 0.0);
    }

    if (warpAlpha <= 0.001) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    float freq = mix(10.0, 42.0, clamp(uRippleFrequency, 0.0, 1.0));
    float warpAmt = clamp(uWarpStrength, 0.0, 1.0);
    float refrAmt = clamp(uRefraction, 0.0, 1.0);
    float rimAmt = clamp(uEdgeRimGlow, 0.0, 1.0);

    vec2 tangDir = vec2(-outDir.y, outDir.x);
    vec2 dispAsp = vec2(0.0);
    float waveSlope = 0.0;

    if (uRippleMode == 0) {
        // LIQUID_RINGS: Concentric water/glass ripples radiating from the portal boundary
        float phase = rippleDist * freq;
        float wave = sin(phase) * exp(-rippleDist * 1.4);
        waveSlope = cos(phase) * exp(-rippleDist * 1.4);
        float secondary = sin(phase * 1.85 + dot(pos, tangDir) * 8.0) * 0.35 * exp(-rippleDist * 1.8);
        dispAsp = outDir * ((wave + secondary) * 0.042 * warpAmt) + tangDir * (secondary * 0.018 * warpAmt);
    } else {
        // DOMAIN_SWIRL: Smooth domain-warped liquid swirls
        float w1 = sin(pos.x * freq * 0.45 + cos(pos.y * freq * 0.35));
        float w2 = cos(pos.y * freq * 0.45 - sin(pos.x * freq * 0.35));
        waveSlope = (w1 + w2) * 0.5;
        float swirlEnv = smoothstep(0.0, 0.14, rippleDist + 0.04);
        dispAsp = vec2(w1, w2) * (0.048 * warpAmt * swirlEnv) + tangDir * (0.025 * warpAmt * exp(-rippleDist * 2.0));
    }

    vec2 warpedUv = clamp(vGlobalUv + dispAsp / aspectScale, 0.0, 1.0);
    float chromDisp = refrAmt * (0.003 + 0.008 * abs(waveSlope));
    vec2 chromStep = (outDir * chromDisp) / aspectScale;

    float cr = texture(uSourceTex, globalToSourceUv(warpedUv + chromStep)).r;
    float cg = texture(uSourceTex, globalToSourceUv(warpedUv)).g;
    float cb = texture(uSourceTex, globalToSourceUv(warpedUv - chromStep)).b;
    vec3 rippleCol = vec3(cr, cg, cb);

    // Glossy ripple specular + crisp portal frame rim highlight
    float spec = pow(max(waveSlope, 0.0), 3.0) * 0.22 * refrAmt;
    float rimGlow = exp(-rippleDist * 45.0) * rimAmt * 0.55;
    rippleCol = clamp(rippleCol + vec3(0.88, 0.94, 1.0) * (spec + rimGlow), 0.0, 1.0);

    fragColor = vec4(mix(origColor, rippleCol, warpAlpha * opacity), 1.0);
}
