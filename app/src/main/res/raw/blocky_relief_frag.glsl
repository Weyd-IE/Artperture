#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform int uHeightMode;      // 0 = LUMINANCE_RELIEF, 1 = RANDOM_TILES
uniform int uLegoStuds;       // 0 = Voxel Cubes, 1 = LEGO Studs (2x2 big / 1x1 small)
uniform float uGridDensity;   // 6.0 .. 38.0
uniform float uElevation;     // 0.0 .. 1.0
uniform float uShadowDepth;   // 0.0 .. 1.0
uniform float uBevelStrength; // 0.0 .. 1.0 (subtle crisp voxel corner highlight + crevice AO)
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

float blockHeightNorm(vec2 cellId, vec2 aspectScale, float density) {
    vec2 centerUv = clamp((cellId + 0.5) / (aspectScale * density), 0.0, 1.0);
    float lum = luma(texture(uSourceTex, globalToSourceUv(centerUv)).rgb);
    float rnd = hash21(cellId);
    float jitter = clamp(uHeightJitter, 0.0, 1.0);

    float h = (uHeightMode == 0)
        ? mix(lum, rnd, jitter * 0.65)
        : mix(rnd, lum, (1.0 - jitter) * 0.25);

    // Crisp Minecraft-style quantized block elevation tiers
    float stepped = floor(h * 6.0 + 0.5) / 6.0;
    return clamp(mix(h, stepped, 0.65), 0.05, 1.0);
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
    float edgeAmt = clamp(uBevelStrength, 0.0, 1.0);

    vec2 p = vGlobalUv * aspectScale * density;
    float maxH = mix(0.18, 1.25, elevAmt);

    // Slightly angled top-down orthographic camera ray so elevated cubes reveal true 3D side walls
    float tilt = mix(0.14, 0.34, elevAmt);
    vec3 rayDir = normalize(vec3(-0.22 * tilt / 0.34, -0.26 * tilt / 0.34, -1.0));
    if (elevAmt <= 0.01) {
        rayDir = vec3(-0.02, -0.02, -0.9996);
    }

    // Anchor ray so mid-height z = 0.5 * maxH projects directly onto pixel p
    float startZ = maxH + 0.04;
    vec3 ro = vec3(p, 0.5 * maxH) - rayDir * ((startZ - 0.5 * maxH) / (-rayDir.z));

    vec2 cell = floor(ro.xy);
    vec2 stepDir = vec2((rayDir.x < 0.0) ? -1.0 : 1.0, (rayDir.y < 0.0) ? -1.0 : 1.0);
    vec2 invRd = 1.0 / rayDir.xy;
    vec2 tDelta = abs(invRd);
    vec2 nextBoundary = cell + max(stepDir, vec2(0.0));
    vec2 tMax = (nextBoundary - ro.xy) * invRd;

    float tCur = 0.0;
    int lastAxis = -1;
    vec3 hitPos = vec3(p, 0.0);
    vec3 hitNormal = vec3(0.0, 0.0, 1.0);
    vec2 hitCell = floor(p);
    float hitBlockH = 0.0;

    // 1. Exact 3D orthographic voxel-column DDA ray-cast (zero bevel artifacts, true 3D side walls)
    for (int i = 0; i < 10; ++i) {
        float h = blockHeightNorm(cell, aspectScale, density) * maxH;
        float tExit = min(tMax.x, tMax.y);
        float zEnter = ro.z + rayDir.z * tCur;
        float zExit = ro.z + rayDir.z * tExit;

        if (zEnter <= h) {
            hitPos = ro + rayDir * tCur;
            hitNormal = (lastAxis == 0)
                ? vec3(-stepDir.x, 0.0, 0.0)
                : vec3(0.0, -stepDir.y, 0.0);
            hitCell = cell;
            hitBlockH = h;
            break;
        }
        if (zExit <= h) {
            float tTop = (h - ro.z) / rayDir.z;
            hitPos = ro + rayDir * tTop;
            hitNormal = vec3(0.0, 0.0, 1.0);
            hitCell = cell;
            hitBlockH = h;
            break;
        }

        if (tMax.x < tMax.y) {
            tCur = tMax.x;
            tMax.x += tDelta.x;
            cell.x += stepDir.x;
            lastAxis = 0;
        } else {
            tCur = tMax.y;
            tMax.y += tDelta.y;
            cell.y += stepDir.y;
            lastAxis = 1;
        }
    }

    // Sample original photo color cleanly on the hit block face
    vec2 localFp = clamp(hitPos.xy - hitCell, 0.0, 1.0);
    vec2 sampleGridPos = (hitNormal.z > 0.5)
        ? hitPos.xy
        : (hitCell + clamp(localFp, vec2(0.08), vec2(0.92)));
    vec2 sampleUv = clamp(sampleGridPos / (aspectScale * density), 0.0, 1.0);
    vec3 blockColor = texture(uSourceTex, globalToSourceUv(sampleUv)).rgb;

    // 2. Exact 3D DDA sun-cast shadow ray (crisp straight Minecraft shadows, zero staircase banding)
    vec2 sunXY = vec2(cos(uLightAngleRad), sin(uLightAngleRad));
    if (abs(sunXY.x) < 1e-4) sunXY.x = 1e-4;
    if (abs(sunXY.y) < 1e-4) sunXY.y = 1e-4;
    vec3 sunDir = normalize(vec3(sunXY, 0.72));

    float castShadow = 0.0;
    if (shadowAmt > 0.001 && elevAmt > 0.01) {
        vec3 sRo = hitPos + hitNormal * 0.012;
        vec2 sCell = floor(sRo.xy);
        vec2 sStep = vec2((sunDir.x < 0.0) ? -1.0 : 1.0, (sunDir.y < 0.0) ? -1.0 : 1.0);
        vec2 sInv = 1.0 / sunDir.xy;
        vec2 sDelta = abs(sInv);
        vec2 sNext = sCell + max(sStep, vec2(0.0));
        vec2 sTMax = (sNext - sRo.xy) * sInv;

        for (int s = 0; s < 8; ++s) {
            float tStep;
            if (sTMax.x < sTMax.y) {
                tStep = sTMax.x;
                sTMax.x += sDelta.x;
                sCell.x += sStep.x;
            } else {
                tStep = sTMax.y;
                sTMax.y += sDelta.y;
                sCell.y += sStep.y;
            }
            float zRay = sRo.z + sunDir.z * tStep;
            if (zRay > maxH + 0.02) break;

            float nbH = blockHeightNorm(sCell, aspectScale, density) * maxH;
            if (nbH > zRay) {
                castShadow = max(castShadow, smoothstep(0.0, 0.05, nbH - zRay));
                if (castShadow >= 0.98) break;
            }
        }
    }

    // 3. Directional Minecraft / 3D voxel face lighting (flat crisp top face + shaded vertical side walls)
    float ndotl = max(dot(hitNormal, sunDir), 0.0);
    float faceLight;
    if (hitNormal.z > 0.5) {
        // Top face: clean, bright, slight elevation lift so higher blocks pop forward
        float hNorm = hitBlockH / max(maxH, 0.01);
        faceLight = mix(0.84, 1.08, hNorm) * (0.88 + 0.16 * ndotl);

        // Crevice ambient occlusion along walls where an adjacent block rises higher
        if (shadowAmt > 0.001) {
            float hL = blockHeightNorm(hitCell + vec2(-1.0, 0.0), aspectScale, density) * maxH;
            float hR = blockHeightNorm(hitCell + vec2(1.0, 0.0), aspectScale, density) * maxH;
            float hU = blockHeightNorm(hitCell + vec2(0.0, -1.0), aspectScale, density) * maxH;
            float hD = blockHeightNorm(hitCell + vec2(0.0, 1.0), aspectScale, density) * maxH;

            float ao = 0.0;
            ao = max(ao, clamp((hL - hitBlockH) * 2.2, 0.0, 1.0) * (1.0 - smoothstep(0.0, 0.22, localFp.x)));
            ao = max(ao, clamp((hR - hitBlockH) * 2.2, 0.0, 1.0) * (1.0 - smoothstep(0.0, 0.22, 1.0 - localFp.x)));
            ao = max(ao, clamp((hU - hitBlockH) * 2.2, 0.0, 1.0) * (1.0 - smoothstep(0.0, 0.22, localFp.y)));
            ao = max(ao, clamp((hD - hitBlockH) * 2.2, 0.0, 1.0) * (1.0 - smoothstep(0.0, 0.22, 1.0 - localFp.y)));
            faceLight *= (1.0 - ao * shadowAmt * 0.42);
        }

        // Ultra-crisp subtle hairline rim along top cube edge (analytic width avoids divergent fwidth)
        float minEdge = min(min(localFp.x, 1.0 - localFp.x), min(localFp.y, 1.0 - localFp.y));
        float pxG = max(length(aspectScale * density / max(uResolution, vec2(1.0))), 0.015);
        float rim = (1.0 - smoothstep(pxG * 0.4, pxG * 1.6, minEdge)) * edgeAmt;
        faceLight *= (1.0 - rim * 0.16);

        // LEGO mode: raised cylindrical studs on top faces (4 studs on big cubes, 1 on small cubes)
        if (uLegoStuds == 1) {
            float studGrid = (density <= 18.0) ? 2.0 : 1.0;
            vec2 studUv = fract(localFp * studGrid) - 0.5;
            float studR = (studGrid > 1.5) ? 0.30 : 0.32;
            float dStud = length(studUv);

            // Directional micro-shadow cast by the raised cylindrical stud onto the brick top
            vec2 shUv = studUv + sunDir.xy * 0.15;
            float dSh = length(shUv);
            float studShadow = (1.0 - smoothstep(studR * 0.85, studR * 1.18, dSh)) * step(studR * 0.92, dStud);
            faceLight *= (1.0 - studShadow * shadowAmt * 0.48);

            // Cylindrical stud rim + raised top cap shading
            float studMask = 1.0 - smoothstep(studR - pxG * studGrid * 0.9, studR + pxG * studGrid * 0.5, dStud);
            if (studMask > 0.001) {
                vec2 radDir = (dStud > 1e-4) ? (studUv / dStud) : vec2(0.0, 1.0);
                float cylLit = dot(radDir, sunDir.xy);
                float sideWall = smoothstep(studR * 0.68, studR * 0.98, dStud);
                float capBoost = mix(1.07, 0.84 + 0.34 * cylLit, sideWall);
                float specHighlight = pow(max(dot(radDir, normalize(sunDir.xy + vec2(0.0, 0.25))), 0.0), 6.0)
                    * smoothstep(studR * 0.55, studR * 0.85, dStud) * (1.0 - smoothstep(studR * 0.85, studR, dStud));
                faceLight = mix(faceLight, faceLight * capBoost + specHighlight * 0.28, studMask);
            }
        }
    } else {
        // Vertical extruded 3D side wall: distinct shading per face + depth darkening into crevices
        float sideBase = (abs(hitNormal.x) > 0.5) ? 0.66 : 0.52;
        float wallDepth = clamp((hitBlockH - hitPos.z) / max(maxH, 0.1), 0.0, 1.0);
        faceLight = (sideBase + 0.28 * ndotl) * mix(1.0, 0.62, wallDepth * shadowAmt);
    }

    float shadowMult = 1.0 - castShadow * shadowAmt * 0.68;
    vec3 finalCol = clamp(blockColor * faceLight * shadowMult, 0.0, 1.0);

    fragColor = vec4(mix(origColor, finalCol, effectMask), 1.0);
}

