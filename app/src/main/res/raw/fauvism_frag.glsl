#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform sampler2D uPlanesTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform float uBrushScale;
uniform float uContourStrength;
uniform float uCanvasTexture;
uniform float uColorWildness;
uniform float uHueShiftRad;

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 gUv) {
    if (uUseLocalSource == 0) return clamp(gUv, 0.0, 1.0);
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.0, 1.0);
}

vec2 globalToPlanesUv(vec2 gUv) {
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.0, 1.0);
}

vec2 hash22(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xx + p3.yz) * p3.zy);
}

float luma(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

vec3 rgb2hsv(vec3 c) {
    vec4 K = vec4(0.0, -1.0 / 3.0, 2.0 / 3.0, -1.0);
    vec4 p = mix(vec4(c.bg, K.wz), vec4(c.gb, K.xy), step(c.b, c.g));
    vec4 q = mix(vec4(p.xyw, c.r), vec4(c.r, p.yzx), step(p.x, c.r));
    float d = q.x - min(q.w, q.y);
    float e = 1.0e-10;
    return vec3(abs(q.z + (q.w - q.y) / (6.0 * d + e)), d / (q.x + e), q.x);
}

vec3 hsv2rgb(vec3 c) {
    vec4 K = vec4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0);
    vec3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
    return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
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

    // 1. Broad, chunky flat-bristle paint patches (distinct from Post-Impressionist narrow swirls)
    float bScale = clamp(uBrushScale, 0.1, 1.0);
    float patchFreq = mix(65.0, 22.0, bScale);

    // Slight diagonal orientation for expressive hand-brushed Fauvist strokes
    float ang = 0.42;
    mat2 rot = mat2(cos(ang), -sin(ang), sin(ang), cos(ang));
    vec2 p = (rot * (vGlobalUv * aspectScale)) * vec2(patchFreq * 0.72, patchFreq);
    vec2 ip = floor(p);
    vec2 fp = fract(p);

    float d1 = 8.0;
    float d2 = 8.0;
    vec2 bestCell = ip;
    vec2 bestRnd = vec2(0.5);

    for (int y = -1; y <= 1; ++y) {
        for (int x = -1; x <= 1; ++x) {
            vec2 nb = vec2(float(x), float(y));
            vec2 cell = ip + nb;
            vec2 rnd = hash22(cell);
            vec2 diff = nb + (0.15 + 0.70 * rnd) - fp;
            // Rectangular Chebyshev/L2 blend creates chunky flat-bristle paint dabs
            float d = mix(length(diff), max(abs(diff.x) * 0.85, abs(diff.y) * 1.15), 0.55);
            if (d < d1) {
                d2 = d1;
                d1 = d;
                bestCell = cell;
                bestRnd = rnd;
            } else if (d < d2) {
                d2 = d;
            }
        }
    }

    // Sample simplified plane color at dab center, softened toward local plane to prevent blockiness
    vec2 dabCenterGlobal = (transpose(rot) * ((bestCell + 0.15 + 0.70 * bestRnd) / vec2(patchFreq * 0.72, patchFreq))) / aspectScale;
    vec3 localPlane = texture(uPlanesTex, globalToPlanesUv(vGlobalUv)).rgb;
    vec3 dabPlane = texture(uPlanesTex, globalToPlanesUv(dabCenterGlobal)).rgb;
    float sameForm = exp(-dot(dabPlane - localPlane, dabPlane - localPlane) * 14.0);
    vec3 painted = mix(localPlane, dabPlane, 0.75 * sameForm);

    // Subtle flat-bristle texture inside each paint stroke
    float edgeGap = smoothstep(0.0, 0.10, d2 - d1);
    float bristle = sin((fp.y + bestRnd.x) * 22.0) * 0.025 * clamp(uCanvasTexture, 0.0, 1.0);
    painted *= (0.97 + 0.04 * edgeGap + bristle);

    // 2. Expressive painted contours derived from the photo's own darkened local hue (no forced purple)
    vec2 stepUv = (2.0 * max(minDim / 900.0, 0.7)) / max(uResolution, vec2(1.0));
    vec3 cL = texture(uPlanesTex, globalToPlanesUv(vGlobalUv - vec2(stepUv.x, 0.0))).rgb;
    vec3 cR = texture(uPlanesTex, globalToPlanesUv(vGlobalUv + vec2(stepUv.x, 0.0))).rgb;
    vec3 cU = texture(uPlanesTex, globalToPlanesUv(vGlobalUv - vec2(0.0, stepUv.y))).rgb;
    vec3 cD = texture(uPlanesTex, globalToPlanesUv(vGlobalUv + vec2(0.0, stepUv.y))).rgb;
    float edgeMag = length(cR - cL) + length(cD - cU);
    float contour = smoothstep(0.14, 0.45, edgeMag) * clamp(uContourStrength, 0.0, 1.0);
    vec3 darkContourColor = painted * 0.22;
    painted = mix(painted, darkContourColor, contour * 0.85);

    // 3. Canvas weave tooth
    if (uCanvasTexture > 0.001) {
        float weave = sin(vGlobalUv.x * aspectScale.x * 220.0) * sin(vGlobalUv.y * aspectScale.y * 220.0);
        painted += weave * 0.028 * clamp(uCanvasTexture, 0.0, 1.0);
    }

    // 4. Opt-in Fauvist non-naturalistic chromatic remapping (0 by default -> original colors preserved!)
    float wild = clamp(uColorWildness, 0.0, 1.0);
    if (wild > 0.001 || abs(uHueShiftRad) > 0.001) {
        vec3 hsv = rgb2hsv(clamp(painted, 0.0, 1.0));
        float lum = luma(painted);
        float targetHue = mix(0.66, 0.06, smoothstep(0.18, 0.82, lum));
        float lowSatBlend = (1.0 - smoothstep(0.08, 0.45, hsv.y)) * wild * 0.65;
        hsv.x = fract(mix(hsv.x, targetHue, lowSatBlend) + (uHueShiftRad / 6.2831853) + sin(hsv.x * 6.2831853) * 0.08 * wild);
        hsv.y = clamp(mix(hsv.y, max(hsv.y * 1.45, 0.52), wild * 0.85), 0.0, 1.0);
        hsv.z = clamp(mix(hsv.z, smoothstep(0.04, 0.92, hsv.z), 0.30 * wild), 0.0, 1.0);
        painted = hsv2rgb(hsv);
    }

    fragColor = vec4(mix(origColor, clamp(painted, 0.0, 1.0), effectMask), 1.0);
}
