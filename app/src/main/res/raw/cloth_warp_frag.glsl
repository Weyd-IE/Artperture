#version 300 es
precision highp float;

const int MAX_CLOTH_POINTS = 6;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform int uMode;          // 0 = PULL_SWATH, 1 = RADIAL, 2 = BEZIER_CURVE
uniform int uLayerOrder;    // 0 = OVER_UNMASKED, 1 = UNDER_UNMASKED
uniform int uPointCount;    // 1..6
uniform vec4 uClothPoints[MAX_CLOTH_POINTS]; // xy = grab, zw = pull
uniform vec2 uClothScales[MAX_CLOTH_POINTS]; // x = radiusScale, y = strengthScale
uniform vec2 uClothCtrl[MAX_CLOTH_POINTS];   // xy = cubic bezier control point 1
uniform vec2 uClothCtrl2[MAX_CLOTH_POINTS];  // xy = cubic bezier control point 2
uniform float uPullStrength; // 0.0 .. 1.2
uniform float uClothRadius;  // 0.15 .. 0.75
uniform float uFoldCount;    // 3.0 .. 12.0
uniform float uFoldSheen;    // 0.0 .. 1.0
uniform float uRefraction;   // 0.0 .. 1.0
uniform float uRadialTwist;  // 0.0 .. 1.0

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 gUv) {
    if (uUseLocalSource == 0) return clamp(gUv, 0.0, 1.0);
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.0, 1.0);
}

void main() {
    vec3 origColor = texture(uSourceTex, globalToSourceUv(vGlobalUv)).rgb;
    float opacity = clamp(uOpacity, 0.0, 1.0);
    int ptCount = clamp(uPointCount, 0, MAX_CLOTH_POINTS);

    if (opacity <= 0.001 || uPullStrength <= 0.001 || ptCount == 0) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    float maskVal = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
    if (uLayerOrder == 1 && maskVal <= 0.001) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    float minDim = max(min(uResolution.x, uResolution.y), 1.0);
    vec2 aspectScale = uResolution / minDim;
    vec2 pos = vGlobalUv * aspectScale;
    float baseStrength = clamp(uPullStrength, 0.0, 1.2);

    vec2 totalDispAsp = vec2(0.0);
    vec2 primaryChromDir = vec2(1.0, 0.0);
    vec2 primarySourceSeekDir = vec2(0.0);
    float maxClothEnv = 0.0;
    float maxShadowHalo = 0.0;
    float weightSum = 0.0;
    float accFoldWave = 0.0;
    float accFoldSlope = 0.0;
    float accPinchDark = 0.0;

    for (int i = 0; i < MAX_CLOTH_POINTS; ++i) {
        if (i >= ptCount) break;
        vec4 pt = uClothPoints[i];
        vec2 sc = uClothScales[i];
        float rScale = clamp(sc.x, 0.35, 2.0);
        float sScale = clamp(sc.y, 0.25, 2.0);
        float localRadius = clamp(uClothRadius * rScale, 0.08, 0.95);
        float localStrength = baseStrength * sScale;

        vec2 grab = pt.xy * aspectScale;
        vec2 rel = pos - grab;

        float clothEnv = 0.0;
        float shadowEnv = 0.0;
        float foldWave = 0.0;
        float foldSlope = 0.0;
        float pinchDark = 0.0;
        vec2 dispAsp = vec2(0.0);
        vec2 chromDir = vec2(1.0, 0.0);
        vec2 seekDir = vec2(0.0);

        if (uMode == 0) {
            // PULL_SWATH: Asymmetric flaring silk swath pinched at grab and pulled toward pull
            vec2 pull = pt.zw * aspectScale;
            vec2 delta = pull - grab;
            float pullLen = max(length(delta), 0.05);
            vec2 pullDir = delta / pullLen;
            vec2 perpDir = vec2(-pullDir.y, pullDir.x);

            float along = dot(rel, pullDir);
            float across = dot(rel, perpDir);

            float span = max(pullLen * 1.30, localRadius * 0.9);
            float tAlong = clamp(along / span, 0.0, 1.4);

            float pinchT = smoothstep(-0.08, 0.88, along / pullLen);
            float rippleBorder = 1.0 + 0.14 * sin(tAlong * 9.0 + across * 7.0);
            float swathHalfWidth = mix(localRadius * 0.14, localRadius * 1.15, pinchT) * rippleBorder;

            float radialSpread = abs(across) / max(swathHalfWidth, 0.02);
            float startEnv = smoothstep(-0.08 * pullLen, 0.09 * pullLen, along);
            float endEnv = 1.0 - smoothstep(span * 0.72, span * 1.15, along);
            float sideEnv = 1.0 - smoothstep(0.45, 1.02, radialSpread);
            clothEnv = clamp(startEnv * endEnv * sideEnv, 0.0, 1.0);

            // Soft outer shadow envelope slightly offset down-right for OVER_UNMASKED depth
            float shSide = 1.0 - smoothstep(0.82, 1.24, radialSpread);
            float shEnd = 1.0 - smoothstep(span * 0.78, span * 1.25, along);
            float shStart = smoothstep(-0.14 * pullLen, 0.05 * pullLen, along);
            shadowEnv = clamp(shStart * shEnd * shSide * (1.0 - clothEnv), 0.0, 1.0);

            if (clothEnv > 0.001) {
                float fanCoord = across / mix(0.28, 1.0, pinchT);
                float phase = fanCoord * uFoldCount * 6.28318 * (0.28 / max(localRadius, 0.12))
                            + sin(tAlong * 7.0) * 1.5
                            + 0.75 * cos(fanCoord * 3.5);
                foldWave = sin(phase) * 0.72 + 0.28 * sin(phase * 1.9 + 0.8);
                foldSlope = cos(phase) * 0.72 + 0.53 * cos(phase * 1.9 + 0.8);

                float pullOffset = (0.22 + 0.34 * foldWave + 0.14 * (1.0 - radialSpread)) * pullLen * 0.58 * localStrength;
                float gatherDir = (across >= 0.0) ? -1.0 : 1.0;
                float lateralPinch = gatherDir * smoothstep(0.0, 0.7, radialSpread) * (1.0 - pinchT * 0.62) * localRadius * 0.22 * localStrength;
                float foldShift = foldSlope * localRadius * 0.065 * localStrength;

                dispAsp = -pullDir * pullOffset + perpDir * (lateralPinch + foldShift);
                pinchDark = (1.0 - pinchT) * 0.22;
                chromDir = perpDir;
                seekDir = pullDir;
            }
        } else if (uMode == 1) {
            // RADIAL MODE: Star-pleated radial space-fabric pinch + optional silk spiral twist
            float dist = length(rel);
            float ang = (abs(rel.x) + abs(rel.y) > 1e-6) ? atan(rel.y, rel.x) : 0.0;
            vec2 radialDir = (dist > 1e-4) ? (rel / dist) : vec2(1.0, 0.0);
            vec2 tangDir = vec2(-radialDir.y, radialDir.x);

            float waveEdge = 1.0 + 0.14 * sin(ang * max(floor(uFoldCount), 3.0) + float(i) * 1.7);
            float outerR = localRadius * 1.15 * waveEdge;
            float rNorm = dist / max(outerR, 0.03);
            clothEnv = 1.0 - smoothstep(0.50, 1.02, rNorm);
            shadowEnv = (1.0 - smoothstep(0.85, 1.25, rNorm)) * (1.0 - clothEnv);

            if (clothEnv > 0.001) {
                float twistAmt = clamp(uRadialTwist, 0.0, 1.0);
                float twistAngle = twistAmt * 2.6 * exp(-rNorm * 1.85) * localStrength;
                float pleatedAng = ang + twistAngle;
                float pleats = max(floor(uFoldCount + 0.5), 3.0);

                float phase = pleatedAng * pleats + sin(rNorm * 9.0) * 1.15;
                foldWave = sin(phase) * 0.72 + 0.28 * sin(phase * 2.0 + rNorm * 5.0);
                foldSlope = cos(phase) * 0.72 + 0.56 * cos(phase * 2.0 + rNorm * 5.0);

                // Pull surrounding space fabric inward toward pinched center + optional spiral twist
                float pinchPull = (0.28 + 0.26 * foldWave) * (1.0 - rNorm * 0.55) * localRadius * 0.52 * localStrength;
                float swirlShift = twistAngle * dist * 0.65 + foldSlope * localRadius * 0.055 * localStrength;
                dispAsp = radialDir * pinchPull + tangDir * swirlShift;
                pinchDark = exp(-rNorm * 3.5) * 0.26;
                chromDir = tangDir;
                seekDir = radialDir;
            }
        } else {
            // BEZIER_CURVE MODE: Cubic Bezier cloth swath (S-curves / multi-bend) draped along P0 -> P1 -> P2 -> P3
            vec2 p0 = grab;
            vec2 p1 = uClothCtrl[i] * aspectScale;
            vec2 p2 = uClothCtrl2[i] * aspectScale;
            vec2 p3 = pt.zw * aspectScale;

            float bestD2 = 999.0;
            float bestT = 0.0;
            vec2 bestPt = p0;
            vec2 bestTang = normalize(p3 - p0 + vec2(1e-4, 0.0));
            const int SEGMENTS = 12;
            vec2 prevB = p0;
            for (int s = 1; s <= SEGMENTS; ++s) {
                float t1 = float(s) / float(SEGMENTS);
                float omt = 1.0 - t1;
                vec2 curB = omt * omt * omt * p0
                    + 3.0 * omt * omt * t1 * p1
                    + 3.0 * omt * t1 * t1 * p2
                    + t1 * t1 * t1 * p3;
                vec2 seg = curB - prevB;
                float segLen2 = max(dot(seg, seg), 1e-6);
                float localU = clamp(dot(pos - prevB, seg) / segLen2, 0.0, 1.0);
                vec2 proj = prevB + seg * localU;
                vec2 diff = pos - proj;
                float d2 = dot(diff, diff);
                if (d2 < bestD2) {
                    bestD2 = d2;
                    bestT = (float(s - 1) + localU) / float(SEGMENTS);
                    bestPt = proj;
                    bestTang = seg / sqrt(segLen2);
                }
                prevB = curB;
            }

            vec2 perpDir = vec2(-bestTang.y, bestTang.x);
            float across = dot(pos - bestPt, perpDir);
            float curveLen = max(length(p1 - p0) + length(p2 - p1) + length(p3 - p2), 0.12);

            float pinchT = smoothstep(0.0, 0.85, bestT);
            float rippleBorder = 1.0 + 0.14 * sin(bestT * 10.0 + across * 7.0);
            float swathHalfWidth = mix(localRadius * 0.18, localRadius * 0.95, pinchT) * rippleBorder;
            float radialSpread = abs(across) / max(swathHalfWidth, 0.02);

            float startEnv = smoothstep(0.0, 0.08, bestT);
            float endEnv = 1.0 - smoothstep(0.84, 1.0, bestT);
            float sideEnv = 1.0 - smoothstep(0.45, 1.02, radialSpread);
            clothEnv = clamp(startEnv * endEnv * sideEnv, 0.0, 1.0);

            float shSide = 1.0 - smoothstep(0.82, 1.26, radialSpread);
            shadowEnv = clamp(startEnv * endEnv * shSide * (1.0 - clothEnv), 0.0, 1.0);

            if (clothEnv > 0.001) {
                float fanCoord = across / mix(0.32, 1.0, pinchT);
                float phase = fanCoord * uFoldCount * 6.28318 * (0.28 / max(localRadius, 0.12))
                            + sin(bestT * 8.0) * 1.6;
                foldWave = sin(phase) * 0.72 + 0.28 * sin(phase * 1.9 + 0.8);
                foldSlope = cos(phase) * 0.72 + 0.53 * cos(phase * 1.9 + 0.8);

                float pullOffset = (0.22 + 0.34 * foldWave + 0.14 * (1.0 - radialSpread)) * curveLen * 0.42 * localStrength;
                float gatherDir = (across >= 0.0) ? -1.0 : 1.0;
                float lateralPinch = gatherDir * smoothstep(0.0, 0.7, radialSpread) * (1.0 - pinchT * 0.55) * localRadius * 0.20 * localStrength;
                float foldShift = foldSlope * localRadius * 0.065 * localStrength;

                dispAsp = -bestTang * pullOffset + perpDir * (lateralPinch + foldShift);
                pinchDark = (1.0 - pinchT) * 0.22;
                chromDir = perpDir;
                seekDir = bestTang;
            }
        }

        if (clothEnv > maxClothEnv) {
            primaryChromDir = chromDir;
            primarySourceSeekDir = seekDir;
        }
        maxClothEnv = max(maxClothEnv, clothEnv);
        maxShadowHalo = max(maxShadowHalo, shadowEnv);
        totalDispAsp += dispAsp * clothEnv;
        accFoldWave += foldWave * clothEnv;
        accFoldSlope += foldSlope * clothEnv;
        accPinchDark += pinchDark * clothEnv;
        weightSum += clothEnv;
    }

    float localMask = (uLayerOrder == 0)
        ? (maxClothEnv * opacity)
        : (maxClothEnv * maskVal * opacity);

    // Subtle cast drop shadow onto unmasked subject right outside cloth hem when draped OVER
    vec3 baseOut = origColor;
    if (uLayerOrder == 0 && maxShadowHalo > 0.001) {
        float overUnmaskedShadow = maxShadowHalo * (1.0 - maskVal) * opacity * clamp(uFoldSheen, 0.25, 1.0) * 0.36;
        baseOut *= (1.0 - overUnmaskedShadow);
    }

    if (localMask <= 0.001) {
        fragColor = vec4(clamp(baseOut, 0.0, 1.0), 1.0);
        return;
    }

    float normW = max(weightSum, 1e-4);
    float foldWave = accFoldWave / normW;
    float foldSlope = accFoldSlope / normW;
    float pinchDark = accPinchDark / normW;

    vec2 warpedGlobalUv = clamp(vGlobalUv + totalDispAsp / aspectScale, 0.0, 1.0);

    // In OVER_UNMASKED mode, pull texture from the masked background/sky across the unmasked subject
    if (uLayerOrder == 0) {
        float srcMask = texture(uMaskTex, warpedGlobalUv).r;
        if (srcMask < 0.45) {
            vec2 seekStep = (primarySourceSeekDir * max(uClothRadius * 0.28, 0.06)) / aspectScale;
            for (int stepIdx = 1; stepIdx <= 4; ++stepIdx) {
                vec2 candA = clamp(warpedGlobalUv + seekStep * float(stepIdx), 0.0, 1.0);
                if (texture(uMaskTex, candA).r >= 0.50) {
                    warpedGlobalUv = candA;
                    break;
                }
                vec2 candB = clamp(warpedGlobalUv - seekStep * float(stepIdx), 0.0, 1.0);
                if (texture(uMaskTex, candB).r >= 0.50) {
                    warpedGlobalUv = candB;
                    break;
                }
            }
        }
    }

    // Chromatic glass dispersion on steep fold ridges
    float dispScale = clamp(uRefraction, 0.0, 1.0) * foldSlope * 0.009 * localMask;
    vec2 chromStep = (primaryChromDir * dispScale) / aspectScale;
    float colR = texture(uSourceTex, globalToSourceUv(warpedGlobalUv + chromStep)).r;
    float colG = texture(uSourceTex, globalToSourceUv(warpedGlobalUv)).g;
    float colB = texture(uSourceTex, globalToSourceUv(warpedGlobalUv - chromStep)).b;
    vec3 clothCol = vec3(colR, colG, colB);

    // Glossy silk / refracted space-fabric highlights & crease depth shadows
    float sheenAmt = clamp(uFoldSheen, 0.0, 1.0) * localMask;
    float creaseShadow = max(0.0, -foldWave) * 0.52 * sheenAmt;
    float crestSpec = pow(clamp(foldWave * 0.55 + foldSlope * 0.45, 0.0, 1.0), 3.0) * 0.62 * sheenAmt;

    clothCol *= (1.0 - creaseShadow - pinchDark * sheenAmt);
    clothCol += vec3(0.95, 0.94, 0.98) * crestSpec;
    clothCol = clamp(clothCol, 0.0, 1.0);

    fragColor = vec4(mix(baseOut, clothCol, localMask), 1.0);
}

