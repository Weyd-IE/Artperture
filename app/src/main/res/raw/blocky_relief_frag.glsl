#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform int uHeightMode;      // 0 = LUMINANCE_RELIEF, 1 = RANDOM_TILES
uniform float uGridDensity;   // 6.0 .. 38.0
uniform float uElevation;     // 0.0 .. 1.0
uniform float uShadowDepth;   // 0.0 .. 1.0
uniform float uBevelStrength; // 0.0 .. 1.0
uniform float uHeightJitter;  // 0.0 .. 1.0
uniform float uLightAngleRad;
uniform float uSeed;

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
    p = fract(p * vec2(127.1, 311.7) + vec2(uSeed * 0.37, uSeed * 0.71));
    p += dot(p, p + 34.5);
    return fract(p.x * p.y);
}

float blockHeight(vec2 cellId, vec2 aspectScale, float density) {
    vec2 centerUv = clamp((cellId + 0.5) / (aspectScale * density), 0.0, 1.0);
    float lum = luma(texture(uSourceTex, globalToSourceUv(centerUv)).rgb);
    float rnd = hash21(cellId);
    float jitter = clamp(uHeightJitter, 0.0, 1.0);

    float h = (uHeightMode == 0)
        ? mix(lum, rnd, jitter * 0.62)
        : mix(rnd, lum, (1.0 - jitter) * 0.30);

    // Subtle 5-step terrace pull enhances crisp physical block height separation
    float stepped = floor(h * 5.0 + 0.5) / 5.0;
    return mix(h, stepped, 0.45);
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
    float density = clamp(uGridDensity, 6.0, 38.0);
    float elevAmt = clamp(uElevation, 0.0, 1.0);
    float shadowAmt = clamp(uShadowDepth, 0.0, 1.0);
    float bevelAmt = clamp(uBevelStrength, 0.0, 1.0);

    vec2 p = vGlobalUv * aspectScale * density;
    vec2 cell = floor(p);
    vec2 fp = fract(p);

    float myH = blockHeight(cell, aspectScale, density);
    float signedH = (myH - 0.5) * 2.0; // -1 (recessed) .. +1 (elevated)

    vec2 lightDir = vec2(cos(uLightAngleRad), sin(uLightAngleRad));

    // 3D parallax extrusion & subtle per-block elevation scale preserving original photo colors
    vec2 cellCenterUv = (cell + 0.5) / (aspectScale * density);
    vec2 relFromCenter = vGlobalUv - cellCenterUv;
    float zoom = 1.0 - signedH * 0.08 * elevAmt;
    vec2 parallaxShift = -lightDir * (signedH * 0.011 * elevAmt) / aspectScale;
    vec2 sampleUv = clamp(cellCenterUv + relFromCenter * zoom + parallaxShift, 0.0, 1.0);
    vec3 blockColor = texture(uSourceTex, globalToSourceUv(sampleUv)).rgb;

    // 1. Directional cast shadow ray-march across taller neighboring blocks
    float castShadow = 0.0;
    float shadowReach = mix(0.18, 0.72, elevAmt);
    for (int s = 1; s <= 6; ++s) {
        float t = float(s) / 6.0;
        vec2 probeP = p + lightDir * (shadowReach * t);
        vec2 nbCell = floor(probeP);
        if (abs(nbCell.x - cell.x) < 0.5 && abs(nbCell.y - cell.y) < 0.5) continue;
        float nbH = blockHeight(nbCell, aspectScale, density);
        float dh = (nbH - myH) * elevAmt;
        if (dh > 0.04) {
            float hitStrength = clamp((dh * 2.6 - t * 0.65), 0.0, 1.0) * (1.0 - t * 0.45);
            castShadow = max(castShadow, hitStrength);
        }
    }

    // 2. Contact ambient occlusion from immediately adjacent taller orthogonal walls
    float hL = blockHeight(cell + vec2(-1.0, 0.0), aspectScale, density);
    float hR = blockHeight(cell + vec2(1.0, 0.0), aspectScale, density);
    float hU = blockHeight(cell + vec2(0.0, -1.0), aspectScale, density);
    float hD = blockHeight(cell + vec2(0.0, 1.0), aspectScale, density);

    float ao = 0.0;
    ao = max(ao, max(hL - myH, 0.0) * (1.0 - smoothstep(0.0, 0.24, fp.x)));
    ao = max(ao, max(hR - myH, 0.0) * (1.0 - smoothstep(0.0, 0.24, 1.0 - fp.x)));
    ao = max(ao, max(hU - myH, 0.0) * (1.0 - smoothstep(0.0, 0.24, fp.y)));
    ao = max(ao, max(hD - myH, 0.0) * (1.0 - smoothstep(0.0, 0.24, 1.0 - fp.y)));
    ao = clamp(ao * 2.2 * elevAmt, 0.0, 1.0);

    // 3. Chamfered 3D block bevel highlight & shadow edges
    float edgeDistX = min(fp.x, 1.0 - fp.x);
    float edgeDistY = min(fp.y, 1.0 - fp.y);
    float edgeDist = min(edgeDistX, edgeDistY);
    float bevelWidth = 0.11;
    float inBevel = 1.0 - smoothstep(0.01, bevelWidth, edgeDist);

    vec2 bevelNormal = (edgeDistX < edgeDistY)
        ? vec2((fp.x < 0.5) ? -1.0 : 1.0, 0.0)
        : vec2(0.0, (fp.y < 0.5) ? -1.0 : 1.0);
    float bevelDot = dot(bevelNormal, lightDir);
    float bevelLight = bevelDot * inBevel * bevelAmt * (0.45 + 0.55 * elevAmt);

    // 4. Elevation ambient lighting (elevated blocks pop slightly brighter, recessed blocks sit deeper)
    float heightAmbient = signedH * 0.11 * elevAmt;

    // 5. Crisp anti-aliased inter-block grid groove
    float pxGrid = max(length(fwidth(p)), 0.012);
    float seam = 1.0 - smoothstep(pxGrid * 0.4, pxGrid * 1.6, edgeDist);

    float totalShadow = clamp(max(castShadow * 0.72, ao * 0.55) * shadowAmt, 0.0, 0.82);
    blockColor *= (1.0 - totalShadow + heightAmbient);
    blockColor += vec3(0.95, 0.96, 1.0) * max(bevelLight, 0.0) * 0.24;
    blockColor *= (1.0 - max(-bevelLight, 0.0) * 0.30);
    blockColor = mix(blockColor, blockColor * 0.28, seam * (0.45 + 0.45 * shadowAmt));

    blockColor = clamp(blockColor, 0.0, 1.0);
    fragColor = vec4(mix(origColor, blockColor, effectMask), 1.0);
}
