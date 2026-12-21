#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform int uMode;          // 0 = EXTRUSION, 1 = TIME_SLICE, 2 = ECHO_SLIT
uniform float uAngleRad;    // scan axis angle (0 = vertical slit extruding horizontally)
uniform float uScanOffset;  // 0.05..0.95 slit position along scan axis
uniform float uSlitWidth;   // 0.02..0.75 un-smeared slit band or echo strip width
uniform float uDistortion;  // 0.0..1.0 ribbon drift / displacement strength
uniform float uSliceCount;  // 4..64 strip quantization count
uniform int uExtrudeSide;   // 0 = AFTER_SLIT, 1 = BEFORE_SLIT, 2 = BOTH_SIDES
uniform float uEdgeSoftness;// 0.0..1.0 slit boundary feathering

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 gUv) {
    if (uUseLocalSource == 0) return clamp(gUv, 0.001, 0.999);
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.001, 0.999);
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
    vec2 aspect = uResolution / minDim;

    vec2 axisDir = vec2(cos(uAngleRad), sin(uAngleRad));
    vec2 perpDir = vec2(-axisDir.y, axisDir.x);
    float axisSpan = max(abs(axisDir.x) * aspect.x + abs(axisDir.y) * aspect.y, 1e-4);

    vec2 ap = (vGlobalUv - 0.5) * aspect;
    float s = dot(ap, axisDir) / axisSpan + 0.5;
    float t = dot(ap, perpDir);

    float halfSlit = clamp(uSlitWidth, 0.01, 0.85) * 0.5;
    float dist = clamp(uDistortion, 0.0, 1.0);
    float soft = clamp(uEdgeSoftness, 0.0, 1.0);
    float slices = clamp(uSliceCount, 4.0, 64.0);

    float sSample = s;
    float tSample = t;
    float seamBlend = 0.0;

    if (uMode == 0) {
        // Mode 0: Ribbon Extrusion (freezes pixel band at slit boundary and extrudes outward)
        float lowEdge = clamp(uScanOffset - halfSlit, 0.002, 0.998);
        float highEdge = clamp(uScanOffset + halfSlit, 0.002, 0.998);
        float feather = max(soft * 0.08, 0.0005);

        float extrudeAmt = 0.0;
        float targetS = s;

        if (uExtrudeSide == 0) {
            // AFTER_SLIT: extrude s > highEdge
            float over = s - highEdge;
            if (over > 0.0) {
                extrudeAmt = smoothstep(0.0, feather, over);
                targetS = highEdge;
                // Gentle progressive ribbon drift so long streaks feel organic rather than rigid
                float drift = dist * 0.24 * over * sin(t * 5.2 + over * 4.0);
                tSample = t + drift * extrudeAmt;
                targetS = clamp(highEdge - dist * 0.035 * over * over, 0.002, 0.998);
            }
        } else if (uExtrudeSide == 1) {
            // BEFORE_SLIT: extrude s < lowEdge
            float under = lowEdge - s;
            if (under > 0.0) {
                extrudeAmt = smoothstep(0.0, feather, under);
                targetS = lowEdge;
                float drift = dist * 0.24 * under * sin(t * 5.2 - under * 4.0);
                tSample = t + drift * extrudeAmt;
                targetS = clamp(lowEdge + dist * 0.035 * under * under, 0.002, 0.998);
            }
        } else {
            // BOTH_SIDES: keep central slit band sharp, extrude outward on both sides
            if (s > highEdge) {
                float over = s - highEdge;
                extrudeAmt = smoothstep(0.0, feather, over);
                float drift = dist * 0.22 * over * sin(t * 5.0 + over * 4.0);
                tSample = t + drift * extrudeAmt;
                targetS = clamp(highEdge - dist * 0.03 * over * over, 0.002, 0.998);
            } else if (s < lowEdge) {
                float under = lowEdge - s;
                extrudeAmt = smoothstep(0.0, feather, under);
                float drift = dist * 0.22 * under * sin(t * 5.0 - under * 4.0);
                tSample = t + drift * extrudeAmt;
                targetS = clamp(lowEdge + dist * 0.03 * under * under, 0.002, 0.998);
            }
        }
        sSample = mix(s, targetS, extrudeAmt);
    } else if (uMode == 1) {
        // Mode 1: Time-Slice Strips (chronophotography rolling-shutter strip displacement)
        float relS = s - uScanOffset;
        float sliceIdx = floor(s * slices);
        float sliceFrac = fract(s * slices);
        float quantS = (sliceIdx + 0.5) / slices;

        // Soften strip transitions using uEdgeSoftness
        float stepBlend = mix(0.0, 0.45, soft);
        float smoothFrac = smoothstep(0.5 - stepBlend, 0.5 + stepBlend, sliceFrac);
        float nextQuantS = (sliceIdx + 1.5) / slices;
        float effS = mix(quantS, mix(quantS, nextQuantS, smoothFrac), soft);

        // Rolling-shutter temporal shear + compression along scan axis
        float phase = (effS - uScanOffset);
        float shear = dist * 0.34 * sin(phase * 6.2831853 * (0.5 + uSlitWidth * 2.2));
        float compress = phase * (1.0 - dist * 0.48 * exp(-abs(relS) * 2.2));
        sSample = mix(s, clamp(uScanOffset + compress + (effS - s) * (0.65 * dist), 0.002, 0.998), 0.85);
        tSample = t + shear * (0.45 + 0.55 * abs(phase));
    } else {
        // Mode 2: Symmetric Echo Slit (mirrored & repeating slit bands radiating from scanOffset)
        float period = max(clamp(uSlitWidth, 0.03, 0.65), 1.0 / max(slices * 0.5, 2.0));
        float rel = s - uScanOffset;
        float bandIdx = floor(abs(rel) / period);
        float localPhase = fract(abs(rel) / period);

        // Triangle wave reflection for seamless mirrored slit echoes
        float mirrored = 1.0 - abs(localPhase * 2.0 - 1.0);
        float driftSign = (rel >= 0.0) ? 1.0 : -1.0;
        float echoOffset = bandIdx * dist * 0.035 * driftSign;
        sSample = clamp(uScanOffset + (mirrored - 0.5) * period * (1.0 + dist * 0.35) + echoOffset, 0.002, 0.998);
        tSample = t + driftSign * bandIdx * dist * 0.045 * sin(mirrored * 3.14159);

        // Subtle seam feathering at echo boundaries when softness > 0
        float edgeDist = min(localPhase, 1.0 - localPhase);
        seamBlend = (1.0 - smoothstep(0.0, max(soft * 0.14, 0.001), edgeDist)) * soft * 0.25;
    }

    vec2 sampleAp = axisDir * ((sSample - 0.5) * axisSpan) + perpDir * tSample;
    vec2 sampleUv = clamp(sampleAp / aspect + 0.5, 0.001, 0.999);
    vec3 slitColor = texture(uSourceTex, globalToSourceUv(sampleUv)).rgb;

    if (seamBlend > 0.001) {
        slitColor = mix(slitColor, origColor, seamBlend);
    }

    fragColor = vec4(mix(origColor, slitColor, effectMask), 1.0);
}
