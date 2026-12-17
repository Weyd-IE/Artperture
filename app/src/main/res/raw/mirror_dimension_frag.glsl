#version 300 es
precision highp float;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform int uMode;              // 0 = SHARD_TESSELLATION (Doctor Strange), 1 = KALEIDOSCOPE
uniform int uLayerOrder;        // 0 = OVER_UNMASKED, 1 = UNDER_UNMASKED
uniform vec2 uCenter;
uniform float uFoldCount;       // 3..16
uniform float uCellDensity;     // 4..20
uniform float uTiltAmount;      // 0..1
uniform float uRefraction;      // 0..1
uniform float uBevelHighlight;  // 0..1
uniform float uSeed;

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 gUv) {
    if (uUseLocalSource == 0) return clamp(gUv, 0.0, 1.0);
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.0, 1.0);
}

vec2 hash22(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xx + p3.yz) * p3.zy);
}

vec2 gridVertex(vec2 id, float seedOff) {
    vec2 rnd = hash22(id + vec2(seedOff * 1.37, seedOff * 2.19));
    return id + 0.06 + 0.88 * rnd;
}

bool testTriangle(
    vec2 p,
    vec2 a,
    vec2 b,
    vec2 c,
    out float edgeDist,
    out vec2 edgeNormal
) {
    vec2 ab = b - a;
    vec2 bc = c - b;
    vec2 ca = a - c;
    float area2 = ab.x * (c.y - a.y) - ab.y * (c.x - a.x);
    float sgn = (area2 >= 0.0) ? 1.0 : -1.0;

    float lenAB = max(length(ab), 1e-5);
    float lenBC = max(length(bc), 1e-5);
    float lenCA = max(length(ca), 1e-5);

    vec2 nAB = vec2(-ab.y, ab.x) * (sgn / lenAB);
    vec2 nBC = vec2(-bc.y, bc.x) * (sgn / lenBC);
    vec2 nCA = vec2(-ca.y, ca.x) * (sgn / lenCA);

    float dAB = dot(p - a, nAB);
    float dBC = dot(p - b, nBC);
    float dCA = dot(p - c, nCA);

    if (dAB >= -1e-4 && dBC >= -1e-4 && dCA >= -1e-4) {
        edgeDist = dAB;
        edgeNormal = nAB;
        if (dBC < edgeDist) {
            edgeDist = dBC;
            edgeNormal = nBC;
        }
        if (dCA < edgeDist) {
            edgeDist = dCA;
            edgeNormal = nCA;
        }
        edgeDist = max(edgeDist, 0.0);
        return true;
    }
    return false;
}

void main() {
    vec3 origColor = texture(uSourceTex, globalToSourceUv(vGlobalUv)).rgb;
    float maskVal = texture(uMaskTex, clamp(vGlobalUv, 0.0, 1.0)).r;
    float opacity = clamp(uOpacity, 0.0, 1.0);

    float effectMask = (uLayerOrder == 0) ? opacity : (maskVal * opacity);
    if (effectMask <= 0.001) {
        fragColor = vec4(origColor, 1.0);
        return;
    }

    float minDim = max(min(uResolution.x, uResolution.y), 1.0);
    vec2 aspectScale = uResolution / minDim;
    float tilt = clamp(uTiltAmount, 0.0, 1.0);
    float refr = clamp(uRefraction, 0.0, 1.0);
    float bevelAmt = clamp(uBevelHighlight, 0.0, 1.0);

    vec2 sampleUv = vGlobalUv;
    float edgeDist = 1.0;
    vec2 edgeNormal = vec2(0.0, 1.0);
    float planeShade = 1.0;

    if (uMode == 0) {
        // SHARD_TESSELLATION: Watertight jittered irregular triangular glass shards
        float freq = clamp(uCellDensity, 4.0, 20.0) * 0.44;
        float ang = fract(uSeed * 0.137) * 3.14159 + 0.41;
        float caR = cos(ang);
        float saR = sin(ang);
        mat2 rot = mat2(caR, -saR, saR, caR);
        mat2 invRot = mat2(caR, saR, -saR, caR);

        vec2 stretch = vec2(1.0, 1.28);
        vec2 p = (rot * (vGlobalUv * aspectScale)) * stretch * freq;
        vec2 baseCell = floor(p);

        vec2 hitCenter = p;
        vec2 hitRnd = vec2(0.5);
        float hitEdge = 1.0;
        vec2 hitNormal = vec2(0.0, 1.0);
        bool found = false;

        for (int dy = -1; dy <= 1 && !found; ++dy) {
            for (int dx = -1; dx <= 1 && !found; ++dx) {
                vec2 cid = baseCell + vec2(float(dx), float(dy));
                vec2 v00 = gridVertex(cid, uSeed);
                vec2 v10 = gridVertex(cid + vec2(1.0, 0.0), uSeed);
                vec2 v01 = gridVertex(cid + vec2(0.0, 1.0), uSeed);
                vec2 v11 = gridVertex(cid + vec2(1.0, 1.0), uSeed);

                vec2 quadHash = hash22(cid * 3.7 + vec2(uSeed * 0.71, 5.3));
                bool splitMain = quadHash.x > 0.5;

                vec2 t0a = v00;
                vec2 t0b = v10;
                vec2 t0c = splitMain ? v11 : v01;

                vec2 t1a = splitMain ? v00 : v10;
                vec2 t1b = v11;
                vec2 t1c = v01;

                float dE;
                vec2 nE;
                if (testTriangle(p, t0a, t0b, t0c, dE, nE)) {
                    hitEdge = dE;
                    hitNormal = nE;
                    hitCenter = (t0a + t0b + t0c) / 3.0;
                    hitRnd = hash22(cid * 11.3 + vec2(1.7, uSeed * 0.31));
                    found = true;
                } else if (testTriangle(p, t1a, t1b, t1c, dE, nE)) {
                    hitEdge = dE;
                    hitNormal = nE;
                    hitCenter = (t1a + t1b + t1c) / 3.0;
                    hitRnd = hash22(cid * 11.3 + vec2(29.3, uSeed * 0.31));
                    found = true;
                }
            }
        }

        // Convert triangle centroid back to UV space for clean per-shard mirror + tilt
        vec2 centerAsp = invRot * (hitCenter / (stretch * freq));
        vec2 cellCenterUv = centerAsp / aspectScale;
        vec2 localRel = (vGlobalUv - cellCenterUv) * aspectScale;
        float rotAng = (hitRnd.x - 0.5) * 1.35 * tilt;
        float ca = cos(rotAng);
        float sa = sin(rotAng);
        vec2 tiltedRel = vec2(ca * localRel.x - sa * localRel.y, sa * localRel.x + ca * localRel.y);
        if (hitRnd.y > 0.46) {
            tiltedRel.x = -tiltedRel.x;
        }
        vec2 shift = (hitRnd - 0.5) * 0.09 * tilt;
        sampleUv = abs(fract((cellCenterUv + (tiltedRel + shift) / aspectScale) * 0.5 + 0.5) * 2.0 - 1.0);

        edgeDist = hitEdge / max(freq * 1.12, 1.0);
        edgeNormal = normalize(invRot * hitNormal);
        planeShade = 0.87 + 0.25 * hitRnd.x;
    } else {
        // KALEIDOSCOPE: Interlocking mirrored geometric planes around draggable uCenter
        float folds = max(floor(clamp(uFoldCount, 3.0, 16.0) + 0.5), 3.0);
        vec2 rel = (vGlobalUv - uCenter) * aspectScale;
        float r = length(rel);
        float ang = (abs(rel.x) + abs(rel.y) > 1e-6) ? atan(rel.y, rel.x) : 0.0;

        float sector = 6.2831853 / folds;
        float folded = mod(ang + 6.2831853, sector);
        float mirrorDist = min(folded, sector - folded) * r;
        if (folded > sector * 0.5) {
            folded = sector - folded;
        }

        float ringScale = mix(2.0, 6.0, tilt);
        float ringStep = floor(r * ringScale);
        float ringFrac = fract(r * ringScale);
        float ringEdge = min(ringFrac, 1.0 - ringFrac) / ringScale;
        float ringRot = mod(ringStep, 2.0) * (sector * 0.25) * tilt;
        float finalAng = folded + ringRot + uSeed * 0.03;

        vec2 foldedRel = vec2(cos(finalAng), sin(finalAng)) * r;
        sampleUv = abs(fract((uCenter + foldedRel / aspectScale) * 0.5 + 0.5) * 2.0 - 1.0);

        edgeDist = min(mirrorDist, ringEdge);
        edgeNormal = normalize(vec2(cos(ang + 1.5708), sin(ang + 1.5708)));
        planeShade = 0.92 + 0.14 * mod(ringStep, 2.0);
    }

    float disp = refr * 0.0045;
    vec2 dispStep = (edgeNormal * disp) / aspectScale;
    float cr = texture(uSourceTex, globalToSourceUv(clamp(sampleUv + dispStep, 0.0, 1.0))).r;
    float cg = texture(uSourceTex, globalToSourceUv(clamp(sampleUv, 0.0, 1.0))).g;
    float cb = texture(uSourceTex, globalToSourceUv(clamp(sampleUv - dispStep, 0.0, 1.0))).b;
    vec3 mirrorCol = vec3(cr, cg, cb) * planeShade;

    // Razor-thin crystalline glass bevel seam (dark refraction edge + thin specular silver glint)
    float pxW = 1.35 / minDim;
    float darkEdge = 1.0 - smoothstep(pxW * 0.35, pxW * 1.4, edgeDist);
    float bevelLit = max(dot(edgeNormal, normalize(vec2(-0.55, -0.83))), 0.0) * 0.75 + 0.25;
    float glint = (1.0 - smoothstep(0.0, pxW * 1.6, abs(edgeDist - pxW * 1.4))) * bevelLit;
    mirrorCol = mix(mirrorCol, mirrorCol * 0.32, darkEdge * (0.45 + 0.40 * bevelAmt));
    mirrorCol += vec3(0.92, 0.96, 1.0) * glint * bevelAmt * 0.85;
    mirrorCol = clamp(mirrorCol, 0.0, 1.0);

    fragColor = vec4(mix(origColor, mirrorCol, effectMask), 1.0);
}
