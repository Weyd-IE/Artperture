#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform sampler2D uTensorTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform float uBrushRadius;     // 2.0 .. 7.5
uniform float uEdgeCrispness;   // 0 .. 1
uniform float uCanvasGrain;     // 0 .. 1
uniform float uRimLight;        // 0 .. 1
uniform float uTealOrangeGrade; // 0 .. 1 (0.0 default = preserve original colors)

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

float hash21(vec2 p) {
    p = fract(p * vec2(127.1, 311.7));
    p += dot(p, p + 34.5);
    return fract(p.x * p.y);
}

void main() {
    vec3 origColor = texture(uSourceTex, globalToSourceUv(vGlobalUv)).rgb;
    float maskVal = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
    float effectMask = maskVal * clamp(uOpacity, 0.0, 1.0);

    if (effectMask <= 0.001) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    // Extract local eigenvector orientation & anisotropy from shared structure tensor
    vec4 tSample = texture(uTensorTex, clamp(vLocalUv, 0.0, 1.0));
    float E = tSample.r;
    float G = tSample.g;
    float F = tSample.b;
    float disc = sqrt(max((E - G) * (E - G) + 4.0 * F * F, 0.0));
    float lam1 = 0.5 * (E + G + disc);
    float lam2 = 0.5 * (E + G - disc);
    float aniso = clamp((lam1 - lam2) / max(lam1 + lam2 + 1e-4, 1e-4), 0.0, 1.0);

    vec2 tang = vec2(lam1 - E, -F);
    float tLen = length(tang);
    tang = (tLen > 1e-4) ? (tang / tLen) : vec2(1.0, 0.0);
    vec2 norm = vec2(-tang.y, tang.x);

    float minDim = max(min(uResolution.x, uResolution.y), 1.0);
    float resScale = max(minDim / 900.0, 0.65);
    float radius = clamp(uBrushRadius, 2.0, 7.5) * resScale;
    vec2 texel = 1.0 / max(uResolution, vec2(1.0));

    // 4-sector edge-aligned Anisotropic Kuwahara oil-paint smoothing (Fortiche / Arcane clean planes)
    float a = radius * (1.0 + 0.65 * aniso);
    float b = radius / (1.0 + 0.65 * aniso);
    float sharp = mix(6.0, 14.0, clamp(uEdgeCrispness, 0.0, 1.0));

    vec3 m0 = vec3(0.0), m1 = vec3(0.0), m2 = vec3(0.0), m3 = vec3(0.0);
    vec3 s0 = vec3(0.0), s1 = vec3(0.0), s2 = vec3(0.0), s3 = vec3(0.0);
    float w0 = 0.0, w1 = 0.0, w2 = 0.0, w3 = 0.0;

    for (int iy = -2; iy <= 2; ++iy) {
        for (int ix = -2; ix <= 2; ++ix) {
            vec2 off = vec2(float(ix), float(iy)) * 0.5;
            vec2 worldOff = (tang * (off.x * a) + norm * (off.y * b)) * texel;
            vec3 c = texture(uSourceTex, globalToSourceUv(vGlobalUv + worldOff)).rgb;
            vec3 c2 = c * c;
            if (ix <= 0 && iy <= 0) { m0 += c; s0 += c2; w0 += 1.0; }
            if (ix >= 0 && iy <= 0) { m1 += c; s1 += c2; w1 += 1.0; }
            if (ix <= 0 && iy >= 0) { m2 += c; s2 += c2; w2 += 1.0; }
            if (ix >= 0 && iy >= 0) { m3 += c; s3 += c2; w3 += 1.0; }
        }
    }

    m0 /= max(w0, 1.0); s0 = abs(s0 / max(w0, 1.0) - m0 * m0);
    m1 /= max(w1, 1.0); s1 = abs(s1 / max(w1, 1.0) - m1 * m1);
    m2 /= max(w2, 1.0); s2 = abs(s2 / max(w2, 1.0) - m2 * m2);
    m3 /= max(w3, 1.0); s3 = abs(s3 / max(w3, 1.0) - m3 * m3);

    float v0 = s0.r + s0.g + s0.b;
    float v1 = s1.r + s1.g + s1.b;
    float v2 = s2.r + s2.g + s2.b;
    float v3 = s3.r + s3.g + s3.b;

    float k0 = pow(1.0 / (1.0 + v0 * 24.0), sharp * 0.35);
    float k1 = pow(1.0 / (1.0 + v1 * 24.0), sharp * 0.35);
    float k2 = pow(1.0 / (1.0 + v2 * 24.0), sharp * 0.35);
    float k3 = pow(1.0 / (1.0 + v3 * 24.0), sharp * 0.35);

    vec3 painted = (m0 * k0 + m1 * k1 + m2 * k2 + m3 * k3) / max(k0 + k1 + k2 + k3, 1e-4);

    // Subtle hand-painted directional canvas brushstroke grain
    vec2 px = vGlobalUv * uResolution;
    float along = dot(px, tang) * 0.08;
    float across = dot(px, norm) * 0.35;
    float brushTooth = (hash21(floor(vec2(along, across))) - 0.5) * 0.085 * clamp(uCanvasGrain, 0.0, 1.0);
    painted = clamp(painted + vec3(brushTooth), 0.0, 1.0);

    // Crisp painterly rim highlight & subtle hand-inked shadow edge
    float edgeStrength = smoothstep(0.18, 0.65, aniso);
    float lum = luma(painted);
    float rim = edgeStrength * smoothstep(0.55, 0.90, lum) * clamp(uRimLight, 0.0, 1.0);
    float darkCrease = edgeStrength * (1.0 - smoothstep(0.15, 0.42, lum)) * clamp(uEdgeCrispness, 0.0, 1.0) * 0.28;
    painted = clamp(painted * (1.0 - darkCrease) + vec3(0.95, 0.96, 1.0) * rim * 0.24, 0.0, 1.0);

    // Explicit optional Teal & Orange Arcane contrast grade (0.0 by default to preserve original colors)
    float gradeAmt = clamp(uTealOrangeGrade, 0.0, 1.0);
    if (gradeAmt > 0.001) {
        float gLum = luma(painted);
        vec3 shadowTint = vec3(0.06, 0.36, 0.46);
        vec3 highlightTint = vec3(1.0, 0.62, 0.30);
        vec3 graded = mix(
            mix(painted, painted * shadowTint * 1.45, (1.0 - smoothstep(0.10, 0.55, gLum)) * 0.65),
            mix(painted, painted * highlightTint * 1.18, smoothstep(0.45, 0.90, gLum) * 0.55),
            smoothstep(0.30, 0.70, gLum)
        );
        // Gentle S-curve contrast lift
        graded = clamp((graded - 0.5) * 1.14 + 0.5, 0.0, 1.0);
        painted = mix(painted, graded, gradeAmt);
    }

    fragColor = vec4(mix(origColor, clamp(painted, 0.0, 1.0), effectMask), 1.0);
}
