#version 300 es
precision highp float;

const int MAX_IMPACTS = 6;

uniform sampler2D uSourceTex;
uniform sampler2D uMaskTex;
uniform sampler2D uSecondaryTex;
uniform vec2 uResolution;
uniform vec4 uTileUvRect;
uniform float uOpacity;
uniform int uUseLocalSource;

uniform int uMode;                // 0 = RADIAL, 1 = FLAT
uniform float uShardDensity;
uniform float uShiftStrength;
uniform float uCrackHighlight;
uniform float uFragmentVariation;
uniform float uDepthRefraction;
uniform float uSecondaryFracture; // 0.0 .. 1.0
uniform float uDispersion;        // 0.0 .. 1.0
uniform float uSeed;
uniform vec2 uImpactPoint;
uniform int uImpactCount;
uniform vec4 uImpactPoints[MAX_IMPACTS]; // xy = uv, z = radiusScale
uniform float uImpactRadius;      // 0.14 .. 1.25
uniform float uGapSpread;         // 0.0 .. 1.0
uniform vec3 uBackdropColor;
uniform int uHasBackdropTex;

in vec2 vGlobalUv;
in vec2 vLocalUv;

out vec4 fragColor;

vec2 globalToSourceUv(vec2 gUv) {
    if (uUseLocalSource == 0) return clamp(gUv, 0.0, 1.0);
    return clamp((gUv - uTileUvRect.xy) / max(uTileUvRect.zw, vec2(1e-5)), 0.0, 1.0);
}

float hash11(float p) {
    p = fract(p * 0.1031);
    p *= p + 33.33;
    p *= p + p;
    return fract(p);
}

float hash21(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

vec2 hash22(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xx + p3.yz) * p3.zy);
}

vec3 hash23(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yxz + 33.33);
    return fract((p3.xxy + p3.yzz) * p3.zyx);
}

float valueNoise1D(float x) {
    float i = floor(x);
    float f = fract(x);
    float u = f * f * (3.0 - 2.0 * f);
    return mix(hash11(i), hash11(i + 1.0), u);
}

mat2 rot2(float a) {
    float c = cos(a);
    float s = sin(a);
    return mat2(c, -s, s, c);
}

// Organic low-frequency angular envelope so the shatter footprint is asymmetrical, never a circle
float irregularReach(float ang, float seedOff) {
    float p1 = hash11(seedOff * 3.17 + 1.1) * 6.2831853;
    float p2 = hash11(seedOff * 5.43 + 2.3) * 6.2831853;
    float p3 = hash11(seedOff * 8.91 + 4.7) * 6.2831853;
    float w = 0.22 * sin(ang * 2.0 + p1)
            + 0.16 * sin(ang * 3.0 + p2)
            + 0.10 * sin(ang * 5.0 + p3);
    return clamp(0.88 + w, 0.56, 1.24);
}

struct VoronoiHit {
    vec2 cellId;
    vec2 neighborId;
    vec2 cellCenter;    // In Voronoi lattice space
    float edgeDist;     // Exact perpendicular distance to nearest bisector (lattice space)
    float edgeDist2;    // Distance to 2nd nearest bisector (corner detection)
    vec2 edgeNormal;    // Outward unit normal pointing toward nearest neighbor (lattice space)
};

// Register-cached exact straight-edge Euclidean Voronoi (9 hashes total)
VoronoiHit evalVoronoi(vec2 p, float jitter, float seedOff) {
    vec2 base = floor(p);
    vec2 f = fract(p);

    vec2 pts[9];
    vec2 ids[9];
    int minIdx = 0;
    float minD2 = 1e9;

    int idx = 0;
    for (int dy = -1; dy <= 1; ++dy) {
        for (int dx = -1; dx <= 1; ++dx) {
            vec2 g = vec2(float(dx), float(dy));
            vec2 cid = base + g;
            vec2 rnd = hash22(cid + vec2(seedOff * 1.37, seedOff * 2.71));
            vec2 o = mix(vec2(0.5), 0.05 + 0.90 * rnd, jitter);
            vec2 r = g + o - f;
            float d2 = dot(r, r);
            pts[idx] = r;
            ids[idx] = cid;
            if (d2 < minD2) {
                minD2 = d2;
                minIdx = idx;
            }
            idx++;
        }
    }

    vec2 mr = pts[minIdx];
    vec2 bestId = ids[minIdx];
    vec2 bestNId = bestId;
    float dEdge1 = 1e9;
    float dEdge2 = 1e9;
    vec2 bestN = vec2(0.0, 1.0);

    for (int i = 0; i < 9; ++i) {
        if (i == minIdx) continue;
        vec2 diff = pts[i] - mr;
        float len = length(diff);
        if (len > 1e-5) {
            vec2 n = diff / len;
            float d = dot(0.5 * (mr + pts[i]), n);
            if (d < dEdge1) {
                dEdge2 = dEdge1;
                dEdge1 = d;
                bestN = n;
                bestNId = ids[i];
            } else if (d < dEdge2) {
                dEdge2 = d;
            }
        }
    }

    VoronoiHit h;
    h.cellId = bestId;
    h.neighborId = bestNId;
    h.cellCenter = p + mr;
    h.edgeDist = max(dEdge1, 0.0);
    h.edgeDist2 = max(dEdge2, 0.0);
    h.edgeNormal = bestN;
    return h;
}

// Convert Voronoi lattice edge normal & distance to exact isotropic world-space units under linear transform M
void toWorldEdge(mat2 mForward, float dLattice, vec2 nLattice, out float dWorld, out vec2 nWorld) {
    vec2 nRaw = transpose(mForward) * nLattice;
    float len = max(length(nRaw), 1e-5);
    dWorld = dLattice / len;
    nWorld = nRaw / len;
}

struct ShardPhysics {
    vec2 tilt2D;     // 3D surface slope
    float depth;     // -1.0 (recessed) .. +1.0 (raised)
    float rotSign;   // -1.0 .. +1.0 apparent in-plane rotation
    float sheenRnd;  // 0.0 .. 1.0 deterministic shard scalar
};

ShardPhysics getShardPhysics(vec2 shardId, float stress, vec2 radialDir, float varAmt) {
    vec3 r1 = hash23(shardId * vec2(17.31, 29.17) + vec2(uSeed * 0.41, 7.13));
    vec2 r2 = hash22(shardId * vec2(43.11, 11.73) + vec2(3.19, uSeed * 0.67));

    vec2 randTilt = (r1.xy - 0.5) * 2.0;
    float buckle = (r2.x - 0.40) * 0.78;
    vec2 tilt = mix(radialDir * buckle, randTilt, 0.60 + 0.32 * varAmt) + radialDir * (0.26 * stress);

    ShardPhysics sp;
    sp.tilt2D = tilt;
    sp.depth = (r1.z - 0.5) * 2.0 * (0.58 + 0.42 * varAmt) + (stress - 0.45) * 0.32;
    sp.rotSign = (r2.y - 0.5) * 2.0;
    sp.sheenRnd = r2.x;
    return sp;
}

// Evaluate one piecewise-kinked primary radial fault ray (continuous bisector side test)
void evalSingleRay(
    vec2 delta,
    float slot,
    float numRays,
    float maxR,
    float varAmt,
    float seedOff,
    out float signedD,
    out float along,
    out float rayLen,
    out vec2 segNrm
) {
    float sectorW = 6.2831853 / numRays;
    vec3 rr = hash23(vec2(slot * 7.13 + seedOff * 3.1, seedOff * 5.7 + 1.9));

    // Bounded jitter keeps rays strictly ordered while allowing wide sweeping slabs next to narrow wedges
    float rayAng = (slot + 0.5 + (rr.x - 0.5) * (0.56 + 0.16 * varAmt)) * sectorW;
    vec2 dir1 = vec2(cos(rayAng), sin(rayAng));
    vec2 nrm1 = vec2(-dir1.y, dir1.x);

    float kinkR = maxR * (0.24 + 0.30 * rr.y);
    float kinkBend = (rr.z - 0.5) * sectorW * (0.22 + 0.10 * varAmt);
    float ang2 = rayAng + kinkBend;
    vec2 dir2 = vec2(cos(ang2), sin(ang2));
    vec2 nrm2 = vec2(-dir2.y, dir2.x);

    // Every primary ray reaches past the active shatter footprint so splits never terminate mid-shard
    rayLen = maxR * (1.16 + 0.46 * hash11(slot * 19.3 + seedOff * 7.3));
    vec2 kinkPt = dir1 * kinkR;

    vec2 bisector = normalize(dir1 + dir2);
    if (dot(delta - kinkPt, bisector) <= 0.0) {
        along = dot(delta, dir1);
        signedD = dot(delta, nrm1);
        segNrm = nrm1;
    } else {
        vec2 rel2 = delta - kinkPt;
        along = kinkR + dot(rel2, dir2);
        signedD = dot(rel2, nrm2);
        segNrm = nrm2;
    }
}

// Exact sector-continuous primary radial fractures:
// sectorId changes ONLY across an actual ray crack (zero mid-shard seams!)
void evalPrimaryRays(
    vec2 delta,
    float maxR,
    float numRays,
    float varAmt,
    float seedOff,
    out float bestRayDist,
    out vec2 bestRayNormal,
    out float bestRayTipFade,
    out float sectorId,
    out float neighborSectorId
) {
    bestRayDist = 1e9;
    bestRayNormal = vec2(0.0, 1.0);
    bestRayTipFade = 0.0;
    sectorId = 0.0;
    neighborSectorId = 0.0;

    float r = length(delta);
    if (r > maxR * 1.68) return;

    float sectorW = 6.2831853 / numRays;
    float ang = (r > 1e-5) ? atan(delta.y, delta.x) : 0.0;
    if (ang < 0.0) ang += 6.2831853;
    float approxSlot = floor(ang / sectorW);

    float sM = mod(approxSlot - 1.0 + numRays, numRays);
    float s0 = mod(approxSlot + numRays, numRays);
    float sP = mod(approxSlot + 1.0 + numRays, numRays);

    float sdM, alM, lenM; vec2 nM;
    float sd0, al0, len0; vec2 n0;
    float sdP, alP, lenP; vec2 nP;

    evalSingleRay(delta, sM, numRays, maxR, varAmt, seedOff, sdM, alM, lenM, nM);
    evalSingleRay(delta, s0, numRays, maxR, varAmt, seedOff, sd0, al0, len0, n0);
    evalSingleRay(delta, sP, numRays, maxR, varAmt, seedOff, sdP, alP, lenP, nP);

    // Exact monotonic angular sector ID (continuous across approxSlot boundaries!)
    if (sd0 >= 0.0) {
        sectorId = (sdP >= 0.0) ? sP : s0;
    } else {
        sectorId = (sdM < 0.0) ? mod(sM - 1.0 + numRays, numRays) : sM;
    }

    // Nearest active ray crack and its opposite sector
    float slots[3] = float[3](sM, s0, sP);
    float sds[3] = float[3](sdM, sd0, sdP);
    float als[3] = float[3](alM, al0, alP);
    float lens[3] = float[3](lenM, len0, lenP);
    vec2 nrms[3] = vec2[3](nM, n0, nP);

    for (int k = 0; k < 3; ++k) {
        if (als[k] >= 0.0 && als[k] <= lens[k]) {
            float d = abs(sds[k]);
            if (d < bestRayDist) {
                bestRayDist = d;
                bestRayNormal = (sds[k] >= 0.0) ? -nrms[k] : nrms[k];
                bestRayTipFade = 1.0 - smoothstep(0.62, 1.0, als[k] / max(lens[k], 1e-4));
                neighborSectorId = (sds[k] >= 0.0)
                    ? mod(slots[k] - 1.0 + numRays, numRays)
                    : slots[k];
            }
        }
    }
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

vec2 flatGridVertex(vec2 id, float seedOff, float varAmt) {
    vec2 rnd = hash22(id + vec2(seedOff * 1.37, seedOff * 2.19));
    return id + mix(vec2(0.5), 0.06 + 0.88 * rnd, 0.55 + 0.45 * varAmt);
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
    float pxWorld = 1.0 / minDim;

    float varAmt = clamp(uFragmentVariation, 0.0, 1.0);
    float depthAmt = clamp(uDepthRefraction, 0.0, 1.0);
    float shiftAmt = clamp(uShiftStrength, 0.0, 1.0);
    float highlight = clamp(uCrackHighlight, 0.0, 1.0);
    float secAmt = clamp(uSecondaryFracture, 0.0, 1.0);
    float dispAmt = clamp(uDispersion, 0.0, 1.0);

    vec3 backdropCol = (uHasBackdropTex == 1)
        ? texture(uSecondaryTex, clamp(vGlobalUv, 0.0, 1.0)).rgb
        : uBackdropColor;

    vec3 keyLight3D = normalize(vec3(-0.46, -0.62, 0.64));
    vec3 rimLight3D = normalize(vec3(0.54, 0.44, 0.72));
    vec2 keyLight2D = normalize(vec2(-0.54, -0.84));

    // =========================================================================
    // MODE 1: FLAT SHATTER (Preserved watertight full-frame glass fracture with refined optics)
    // =========================================================================
    if (uMode == 1) {
        float freq = clamp(uShardDensity, 4.0, 28.0) * 0.42;
        float a = fract(uSeed * 0.173) * 3.14159 + 0.37;
        mat2 rot = rot2(a);
        mat2 invRot = rot2(-a);
        vec2 stretch = vec2(1.0, 1.24);
        vec2 p = (rot * (vGlobalUv * aspectScale)) * stretch * freq;
        vec2 baseCell = floor(p);

        float crackGrid = 1.0;
        vec2 bevelGrad = vec2(0.0, 1.0);
        vec2 shardRnd = vec2(0.5);
        vec2 triCenter = p;
        bool found = false;

        for (int dy = -1; dy <= 1 && !found; ++dy) {
            for (int dx = -1; dx <= 1 && !found; ++dx) {
                vec2 cid = baseCell + vec2(float(dx), float(dy));
                vec2 v00 = flatGridVertex(cid, uSeed, varAmt);
                vec2 v10 = flatGridVertex(cid + vec2(1.0, 0.0), uSeed, varAmt);
                vec2 v01 = flatGridVertex(cid + vec2(0.0, 1.0), uSeed, varAmt);
                vec2 v11 = flatGridVertex(cid + vec2(1.0, 1.0), uSeed, varAmt);

                bool splitMain = hash22(cid * 4.3 + vec2(uSeed * 0.51, 9.1)).x > 0.5;
                vec2 t0a = v00;
                vec2 t0b = v10;
                vec2 t0c = splitMain ? v11 : v01;
                vec2 t1a = splitMain ? v00 : v10;
                vec2 t1b = v11;
                vec2 t1c = v01;

                float dE;
                vec2 nE;
                if (testTriangle(p, t0a, t0b, t0c, dE, nE)) {
                    crackGrid = dE;
                    bevelGrad = normalize(invRot * nE);
                    triCenter = (t0a + t0b + t0c) / 3.0;
                    shardRnd = hash22(cid * 13.1 + vec2(3.7, uSeed * 0.23));
                    found = true;
                } else if (testTriangle(p, t1a, t1b, t1c, dE, nE)) {
                    crackGrid = dE;
                    bevelGrad = normalize(invRot * nE);
                    triCenter = (t1a + t1b + t1c) / 3.0;
                    shardRnd = hash22(cid * 13.1 + vec2(31.7, uSeed * 0.23));
                    found = true;
                }
            }
        }

        float crackWorld = crackGrid / max(freq * 1.10, 1.0);
        vec2 tiltNormal = (shardRnd - 0.5) * 2.0;
        vec2 centerUv = (invRot * (triCenter / (stretch * freq))) / aspectScale;
        vec2 rel = (vGlobalUv - centerUv) * aspectScale;
        float rAng = (shardRnd.y - 0.5) * 0.14 * shiftAmt * depthAmt;
        float bevelW = pxWorld * mix(1.8, 4.6, depthAmt);
        float bevelBand = 1.0 - smoothstep(0.0, bevelW, crackWorld);
        vec2 shardOffset = tiltNormal * 0.032 * shiftAmt * (0.45 + 0.55 * depthAmt)
                         + bevelGrad * (bevelBand * bevelBand * 0.011 * depthAmt);
        vec2 refractedUv = clamp(centerUv + (rot2(rAng) * rel + shardOffset) / aspectScale, 0.001, 0.999);

        float disp = (0.0010 * shiftAmt + 0.0038 * bevelBand) * dispAmt * depthAmt;
        vec2 dispStep = (bevelGrad * disp) / aspectScale;
        vec3 shardColor = vec3(
            texture(uSourceTex, globalToSourceUv(clamp(refractedUv + dispStep, 0.001, 0.999))).r,
            texture(uSourceTex, globalToSourceUv(refractedUv)).g,
            texture(uSourceTex, globalToSourceUv(clamp(refractedUv - dispStep, 0.001, 0.999))).b
        );

        vec3 glassN = normalize(vec3(tiltNormal * depthAmt * 0.80, 1.0));
        vec3 H1 = normalize(keyLight3D + vec3(0.0, 0.0, 1.0));
        float spec = pow(max(dot(glassN, H1), 0.0), 10.0) * 0.12 + pow(max(dot(glassN, H1), 0.0), 36.0) * 0.16;
        shardColor += vec3(spec) * depthAmt;
        shardColor *= (0.95 + 0.10 * shardRnd.x * depthAmt);

        float lineW = pxWorld * 1.15;
        float crackCore = 1.0 - smoothstep(lineW * 0.25, lineW * 1.25, crackWorld);
        float lightFacing = dot(bevelGrad, keyLight2D);
        float bevelLit = pow(max(lightFacing, 0.0), 2.8) * 0.90 + pow(max(-lightFacing, 0.0), 3.6) * 0.18;
        float glint = (1.0 - smoothstep(0.0, lineW * 1.6, abs(crackWorld - lineW * 1.1))) * bevelLit;
        float edgeShadow = (1.0 - smoothstep(0.0, pxWorld * 4.5, crackWorld)) * clamp(-lightFacing, 0.0, 1.0) * 0.28 * depthAmt;

        vec3 finalCol = shardColor * (1.0 - edgeShadow);
        finalCol = mix(finalCol, finalCol * 0.22, crackCore * (0.45 + 0.38 * highlight));
        finalCol += vec3(0.98, 0.99, 1.0) * glint * highlight * 0.88;
        fragColor = vec4(mix(origColor, clamp(finalCol, 0.0, 1.0), effectMask), 1.0);
        return;
    }

    // =========================================================================
    // MODE 0: DIMENSIONAL RADIAL SHATTERED GLASS (Mirror-Dimension Fractured Reality)
    // =========================================================================
    int impCount = clamp(uImpactCount, 1, MAX_IMPACTS);
    float baseRadius = clamp(uImpactRadius, 0.14, 1.30);
    float spread = clamp(uGapSpread, 0.0, 1.0);
    bool breakawayActive = spread > 0.005;
    float densT = clamp((uShardDensity - 4.0) / 22.0, 0.0, 1.0);

    vec2 worldPos = vGlobalUv * aspectScale;

    // 1. Strongly Anisotropic Architectural Macro Voronoi (dramatic sweeping slabs, NOT uniform hexagons)
    float macroFreq = mix(2.0, 5.6, densT);
    float macroAngle = fract(uSeed * 0.1731) * 3.1415926 + 0.42;
    vec2 macroStretch = vec2(1.0, 1.56 + 0.24 * varAmt);
    mat2 macroM = mat2(macroStretch.x, 0.0, 0.0, macroStretch.y) * rot2(macroAngle) * macroFreq;
    mat2 macroInvM = inverse(macroM);

    VoronoiHit macroV = evalVoronoi(macroM * worldPos, 0.78 + 0.20 * varAmt, uSeed * 0.31);
    float macroEdgeW;
    vec2 macroNormW;
    toWorldEdge(macroM, macroV.edgeDist, macroV.edgeNormal, macroEdgeW, macroNormW);
    float macroEdge2W = macroV.edgeDist2 / max(macroFreq * 1.25, 1.0);
    vec2 macroCenterW = macroInvM * macroV.cellCenter;

    // 2. Unified Multi-Impact Radial Stress Field & Sector-Continuous Primary Rays
    float macroStress = 0.0;
    float secondStress = 0.0;
    float minImpDistNorm = 999.0;
    vec2 blastDirAccum = vec2(0.0);

    // Dominant impact for seamless sector splitting + nearest primary ray across all impacts
    int domImpIdx = 0;
    float domImpScore = -1.0;
    float domSectorId = 0.0;
    float domNeighborSector = 0.0;
    float domRayDist = 1e9;
    vec2 domRayNorm = vec2(0.0, 1.0);
    float domRayTipFade = 0.0;

    float anyRayDist = 1e9;
    vec2 anyRayNorm = vec2(0.0, 1.0);
    float anyRayTipFade = 0.0;

    float numRays = floor(mix(7.0, 13.0, densT) + 0.5);

    for (int i = 0; i < MAX_IMPACTS; ++i) {
        if (i >= impCount) break;
        vec2 impW = uImpactPoints[i].xy * aspectScale;
        float maxR = baseRadius * max(uImpactPoints[i].z, 0.35);

        vec2 cDelta = macroCenterW - impW;
        float cDist = length(cDelta);
        float cAng = (cDist > 1e-5) ? atan(cDelta.y, cDelta.x) : 0.0;
        float cReach = irregularReach(cAng, uSeed * 0.19 + float(i) * 4.37);
        float cNorm = cDist / max(maxR * cReach, 1e-4);
        float sMacro = clamp(1.0 - cNorm, 0.0, 1.0);

        if (sMacro > macroStress) {
            secondStress = macroStress;
            macroStress = sMacro;
        } else if (sMacro > secondStress) {
            secondStress = sMacro;
        }

        vec2 pDelta = worldPos - impW;
        float pDist = length(pDelta);
        float pNorm = pDist / max(maxR, 1e-4);
        minImpDistNorm = min(minImpDistNorm, pNorm);

        float wDir = clamp(1.25 - pNorm, 0.0, 1.25);
        if (pDist > 1e-5 && wDir > 0.0) {
            blastDirAccum += (pDelta / pDist) * wDir;
        }

        float rDist, rTip, secId, nSecId;
        vec2 rNorm;
        evalPrimaryRays(pDelta, maxR, numRays, varAmt, uSeed * 0.23 + float(i) * 6.13, rDist, rNorm, rTip, secId, nSecId);

        if (rDist < anyRayDist) {
            anyRayDist = rDist;
            anyRayNorm = rNorm;
            anyRayTipFade = rTip;
        }
        // Choose dominant impact by macro-shard centroid stress so every pixel in a macro shard agrees!
        if (sMacro > domImpScore) {
            domImpScore = sMacro;
            domImpIdx = i;
            domSectorId = secId;
            domNeighborSector = nSecId;
            domRayDist = rDist;
            domRayNorm = rNorm;
            domRayTipFade = rTip;
        }
    }

    float combinedStress = clamp(macroStress + 0.35 * secondStress, 0.0, 1.0);
    float bLen = length(blastDirAccum);
    vec2 blastDir = (bLen > 1e-4) ? (blastDirAccum / bLen) : vec2(0.0, -1.0);

    // 3. Outside fractured macro slabs: crisp tapering shooting radial cracks into intact photo
    if (combinedStress <= 0.002) {
        if (anyRayTipFade > 0.01 && anyRayDist < pxWorld * 12.0) {
            float edgeAlong = dot(worldPos, vec2(-anyRayNorm.y, anyRayNorm.x));
            float chip = 0.65 + 0.65 * valueNoise1D(edgeAlong * 95.0 + uSeed);
            float shootVis = anyRayTipFade * anyRayTipFade;

            float pinchBand = (1.0 - smoothstep(0.0, pxWorld * 5.0, anyRayDist)) * shootVis;
            vec2 pinchUv = clamp(vGlobalUv + (anyRayNorm * pinchBand * 0.004 * shiftAmt * depthAmt) / aspectScale, 0.001, 0.999);
            vec3 cCol = texture(uSourceTex, globalToSourceUv(pinchUv)).rgb;

            float lineW = pxWorld * mix(0.50, 1.25, shootVis) * chip;
            float core = (1.0 - smoothstep(lineW * 0.20, lineW * 1.15, anyRayDist)) * shootVis;
            float lightFace = dot(anyRayNorm, keyLight2D);
            float lit = pow(max(lightFace, 0.0), 3.2) * 0.90 + pow(max(-lightFace, 0.0), 4.8) * 0.20;
            float glint = (1.0 - smoothstep(0.0, lineW * 1.6, abs(anyRayDist - lineW * 0.95))) * lit * shootVis * chip;

            cCol = mix(cCol, cCol * 0.24, core * (0.42 + 0.40 * highlight));
            cCol += vec3(0.98, 0.99, 1.0) * glint * highlight * 0.82;
            fragColor = vec4(mix(origColor, clamp(cCol, 0.0, 1.0), effectMask), 1.0);
            return;
        }
        fragColor = vec4(origColor, 1.0);
        return;
    }

    // 4. Hierarchical Multi-Scale Crystal Shard Assembly (ZERO mid-shard seams, ZERO circular cutoffs)
    vec2 finalShardId = macroV.cellId;
    vec2 finalNeighborId = macroV.neighborId;
    vec2 finalCenterW = macroCenterW;
    float bestEdgeW = macroEdgeW;
    float bestEdge2W = macroEdge2W;
    vec2 bestEdgeNorm = macroNormW;
    float crackRank = 1.0;

    // 4a. Primary radial fault splitting using continuous sectorId (changes ONLY on ray cracks!)
    if (domImpScore > 0.06) {
        vec2 secTag = vec2(domSectorId * 0.193 + float(domImpIdx) * 3.11, domSectorId * 0.071);
        vec2 nSecTag = vec2(domNeighborSector * 0.193 + float(domImpIdx) * 3.11, domNeighborSector * 0.071);
        finalShardId = macroV.cellId + secTag;
        finalNeighborId = macroV.neighborId + secTag;

        if (domRayDist < bestEdgeW) {
            bestEdge2W = bestEdgeW;
            bestEdgeW = domRayDist;
            bestEdgeNorm = domRayNorm;
            finalNeighborId = macroV.cellId + nSecTag;
            crackRank = 1.28;
        } else if (domRayDist < bestEdge2W) {
            bestEdge2W = domRayDist;
        }
    } else if (domRayDist < bestEdgeW && domRayTipFade > 0.01) {
        // Keep primary ray line continuous across low-stress outermost macro slabs into the shooting tip
        bestEdge2W = bestEdgeW;
        bestEdgeW = domRayDist;
        bestEdgeNorm = domRayNorm;
        crackRank = 1.15;
    }
    // Secondary impacts' primary rays also draw sharp fracture lines where impacts overlap
    if (impCount > 1 && anyRayDist < bestEdgeW && anyRayTipFade > 0.08) {
        bestEdge2W = bestEdgeW;
        bestEdgeW = anyRayDist;
        bestEdgeNorm = anyRayNorm;
        crackRank = max(crackRank, 1.15);
    }

    // 4b. Selective Cleavage Split & Sharp Anisotropic Sub-Shatter
    // Outer slabs stay large & architectural; inner/stressed slabs fracture into razor-sharp crystal wedges!
    vec3 macroRnd = hash23(macroV.cellId * 13.7 + vec2(uSeed * 0.53, 5.1));
    float subProb = mix(0.04, 0.62, secAmt) * smoothstep(0.22, 0.85, combinedStress);
    bool doSubShatter = (combinedStress > 0.64) || (combinedStress > 0.28 && macroRnd.x < subProb);
    bool doCleavage = (!doSubShatter) && (macroRnd.y < (0.35 + 0.35 * varAmt)) && (combinedStress > 0.10);
    bool doInternalHairline = (!doSubShatter) && (secAmt > 0.15) && (combinedStress > 0.16) && (macroRnd.z < 0.42 * secAmt);

    float hairlineMask = 0.0;
    vec2 hairlineNorm = vec2(0.0, 1.0);

    // Sharp single straight cleavage cut across ~50% of large macro slabs (breaks Voronoi honeycomb look!)
    if (doCleavage) {
        float cAng = macroRnd.z * 3.1415926;
        vec2 cNrm = vec2(-sin(cAng), cos(cAng));
        vec2 cOff = (macroRnd.xy - 0.5) * (0.25 / max(macroFreq, 1.0));
        float cSigned = dot((worldPos - macroCenterW) - cOff, cNrm);
        float cDist = abs(cSigned);
        float cSide = (cSigned >= 0.0) ? 1.0 : -1.0;

        vec2 origId = finalShardId;
        finalShardId = origId + vec2(cSide * 0.37, cSide * 0.19);
        finalNeighborId = finalNeighborId + vec2(cSide * 0.37, cSide * 0.19);
        if (cDist < bestEdgeW) {
            bestEdge2W = bestEdgeW;
            bestEdgeW = cDist;
            bestEdgeNorm = (cSigned >= 0.0) ? -cNrm : cNrm;
            finalNeighborId = origId - vec2(cSide * 0.37, cSide * 0.19);
            crackRank = 0.92;
        } else if (cDist < bestEdge2W) {
            bestEdge2W = cDist;
        }
    }

    if (doSubShatter || doInternalHairline) {
        // Per-slab fracture orientation & scale variation so adjacent clusters never share a uniform grain
        float subFreq = macroFreq * (1.75 + 0.95 * macroRnd.y + 0.45 * varAmt);
        float subAng = macroAngle + 0.55 + macroRnd.z * 2.20;
        vec2 subStretch = vec2(1.0, 1.75 + 0.45 * macroRnd.x);
        mat2 subM = mat2(subStretch.x, 0.0, 0.0, subStretch.y) * rot2(subAng) * subFreq;
        mat2 subInvM = inverse(subM);

        VoronoiHit subV = evalVoronoi(subM * worldPos, 0.84 + 0.14 * varAmt, uSeed * 0.73 + 11.3);
        float subEdgeW;
        vec2 subNormW;
        toWorldEdge(subM, subV.edgeDist, subV.edgeNormal, subEdgeW, subNormW);
        vec2 subCenterW = subInvM * subV.cellCenter;

        if (doSubShatter) {
            finalShardId = finalShardId * 0.29 + subV.cellId * vec2(1.73, 2.41);
            finalCenterW = subCenterW;
            if (subEdgeW < bestEdgeW) {
                bestEdge2W = bestEdgeW;
                bestEdgeW = subEdgeW;
                bestEdgeNorm = subNormW;
                finalNeighborId = finalShardId - subV.cellId * vec2(1.73, 2.41) + subV.neighborId * vec2(1.73, 2.41);
                crackRank = 0.68;
            } else if (subEdgeW < bestEdge2W) {
                bestEdge2W = subEdgeW;
            }

            // Crushed micro-faceted impact core: decided by SUB-SHARD CENTROID distance (100% polygonal, zero curved arc!)
            float subImpDistNorm = 999.0;
            for (int i = 0; i < MAX_IMPACTS; ++i) {
                if (i >= impCount) break;
                vec2 impW = uImpactPoints[i].xy * aspectScale;
                float maxR = baseRadius * max(uImpactPoints[i].z, 0.35);
                subImpDistNorm = min(subImpDistNorm, length(subCenterW - impW) / max(maxR, 1e-4));
            }
            if (subImpDistNorm < (0.17 + 0.07 * secAmt)) {
                float coreFreq = macroFreq * 4.4;
                mat2 coreM = mat2(1.0, 0.0, 0.0, 1.55) * rot2(macroAngle - 0.58) * coreFreq;
                mat2 coreInvM = inverse(coreM);
                VoronoiHit coreV = evalVoronoi(coreM * worldPos, 0.88, uSeed * 1.17 + 29.1);
                float coreEdgeW;
                vec2 coreNormW;
                toWorldEdge(coreM, coreV.edgeDist, coreV.edgeNormal, coreEdgeW, coreNormW);

                finalShardId = coreV.cellId * vec2(3.17, 5.13) + vec2(91.0, 17.0);
                finalCenterW = coreInvM * coreV.cellCenter;
                if (coreEdgeW < bestEdgeW) {
                    bestEdge2W = bestEdgeW;
                    bestEdgeW = coreEdgeW;
                    bestEdgeNorm = coreNormW;
                    finalNeighborId = coreV.neighborId * vec2(3.17, 5.13) + vec2(91.0, 17.0);
                    crackRank = 0.54;
                } else if (coreEdgeW < bestEdge2W) {
                    bestEdge2W = coreEdgeW;
                }
            }
        } else {
            // Delicate internal branching hairline clipped cleanly inside parent slab
            float innerFade = smoothstep(pxWorld * 3.0, pxWorld * 14.0, bestEdgeW);
            float hW = pxWorld * 0.95;
            hairlineMask = (1.0 - smoothstep(hW * 0.20, hW * 1.25, subEdgeW)) * innerFade * secAmt * combinedStress;
            hairlineNorm = subNormW;
        }
    }

    // 5. Compute Exact Per-Shard Stress (from final shard centroid so outer & inner shards vary cleanly)
    float shardStress = combinedStress;
    float finalImpDistNorm = 999.0;
    for (int i = 0; i < MAX_IMPACTS; ++i) {
        if (i >= impCount) break;
        vec2 impW = uImpactPoints[i].xy * aspectScale;
        float maxR = baseRadius * max(uImpactPoints[i].z, 0.35);
        finalImpDistNorm = min(finalImpDistNorm, length(finalCenterW - impW) / max(maxR, 1e-4));
    }
    float localStress = clamp(1.0 - finalImpDistNorm, 0.0, 1.0);
    // Smooth outward falloff so outermost slabs blend gently into intact glass
    float stressCurve = smoothstep(0.0, 0.38, combinedStress) * (0.35 + 0.65 * max(combinedStress, localStress));

    ShardPhysics sp = getShardPhysics(finalShardId, combinedStress, blastDir, varAmt);
    ShardPhysics spN = getShardPhysics(finalNeighborId, combinedStress, blastDir, varAmt);

    // 6. Breakaway / Floating Fragment Separation (gapSpread > 0)
    float edgeAlong = dot(worldPos, vec2(-bestEdgeNorm.y, bestEdgeNorm.x));
    float chipNoise = valueNoise1D(edgeAlong * 95.0 + uSeed * 2.1);

    if (breakawayActive) {
        // Use fine shard centroid distance (finalImpDistNorm) so cavities have jagged, realistic shattered teeth!
        float holeR = 0.10 + 0.38 * spread;
        float looseR = holeR + 0.24 * spread;
        bool detached = (finalImpDistNorm < holeR)
            || (finalImpDistNorm < looseR && sp.sheenRnd < (0.22 + 0.56 * spread));

        if (detached) {
            // Only cast drop shadows from SOLID perimeter shards right across the edge
            float shadowReach = pxWorld * (7.0 + 22.0 * spread * (0.4 + 0.6 * depthAmt));
            float dropShadow = 0.0;
            if (bestEdgeW < shadowReach) {
                float nImpDistNorm = finalImpDistNorm;
                // Only re-measure centroid distance across true Voronoi cell boundaries (internal ray/cleavage splits share the same centroid)
                if (crackRank < 0.90 || (crackRank > 0.95 && crackRank < 1.10)) {
                    vec2 acrossEdgeW = worldPos + bestEdgeNorm * (bestEdgeW + 0.008);
                    nImpDistNorm = 999.0;
                    for (int i = 0; i < MAX_IMPACTS; ++i) {
                        if (i >= impCount) break;
                        vec2 impW = uImpactPoints[i].xy * aspectScale;
                        float maxR = baseRadius * max(uImpactPoints[i].z, 0.35);
                        nImpDistNorm = min(nImpDistNorm, length(acrossEdgeW - impW) / max(maxR, 1e-4));
                    }
                }
                bool neighborDetached = (nImpDistNorm < holeR)
                    || (nImpDistNorm < looseR && spN.sheenRnd < (0.22 + 0.56 * spread));
                if (!neighborDetached) {
                    float lightShadowSide = clamp(-dot(bestEdgeNorm, keyLight2D) * 0.85 + 0.28, 0.0, 1.0);
                    dropShadow = (1.0 - smoothstep(0.0, shadowReach, bestEdgeW))
                               * lightShadowSide * (0.45 + 0.45 * depthAmt);
                }
            }
            vec3 shadowedBg = backdropCol * (1.0 - dropShadow * 0.72);
            fragColor = vec4(mix(origColor, shadowedBg, effectMask), 1.0);
            return;
        }
    }

    // Progressive breakaway gap width: wider near the ripped center, tight/closed on outer slabs (never stained-glass grout!)
    float gapW = 0.0;
    if (breakawayActive) {
        float gapStress = smoothstep(0.18, 0.85, max(combinedStress, localStress));
        float gapVar = 0.55 + 0.90 * sp.sheenRnd;
        gapW = pxWorld * (0.3 + 5.8 * spread * gapStress * (0.50 + 0.50 * crackRank) * gapVar);
    }

    float shardEdgeDist = max(bestEdgeW - gapW, 0.0);

    // 7. Optical 3D Glass Refraction Transform (Noticeable, Dimensional, Recognizable)
    vec2 relW = worldPos - finalCenterW;

    float rotStrength = shiftAmt * (0.40 + 0.60 * depthAmt) * stressCurve * (1.0 + 0.65 * spread);
    float rotAng = sp.rotSign * 0.16 * rotStrength;
    float paneScale = 1.0 - sp.depth * 0.08 * rotStrength;

    vec2 refrShiftW = sp.tilt2D * (0.048 * shiftAmt * (0.45 + 0.55 * depthAmt) * stressCurve);
    if (breakawayActive) {
        vec2 scatter = normalize(blastDir + sp.tilt2D * 0.48 + vec2(1e-4));
        refrShiftW += scatter * (0.042 * spread * stressCurve * (0.55 + 0.55 * abs(sp.depth)));
    }

    // Thick-glass cut-edge bevel refraction (transparent 45-deg prism bend inside edge thickness!)
    float bevelW = pxWorld * mix(1.8, 5.4, depthAmt) * (0.50 + 0.50 * crackRank) * (1.0 + 0.30 * spread);
    float bevelBand = (1.0 - smoothstep(0.0, bevelW, shardEdgeDist)) * smoothstep(0.0, 0.22, combinedStress);
    vec2 bevelRefractW = bestEdgeNorm * (bevelBand * bevelBand) * (0.019 * (0.35 + 0.65 * depthAmt) * (0.45 + 0.55 * shiftAmt));

    vec2 warpedWorld = finalCenterW + rot2(rotAng) * (relW * paneScale) + refrShiftW + bevelRefractW;
    vec2 refractedUv = clamp(warpedWorld / aspectScale, 0.001, 0.999);

    // Controlled prismatic dispersion: ultra-clean across pane face, crisp inside beveled glass thickness
    float faceDisp = 0.0009 * dispAmt * shiftAmt * depthAmt * stressCurve;
    float edgeDisp = 0.0048 * dispAmt * bevelBand * (0.35 + 0.65 * depthAmt);
    vec2 dispVecUv = (bestEdgeNorm * (faceDisp + edgeDisp)) / aspectScale;

    vec3 shardColor = vec3(
        texture(uSourceTex, globalToSourceUv(clamp(refractedUv + dispVecUv, 0.001, 0.999))).r,
        texture(uSourceTex, globalToSourceUv(refractedUv)).g,
        texture(uSourceTex, globalToSourceUv(clamp(refractedUv - dispVecUv, 0.001, 0.999))).b
    );

    // 8. Physical 3D Glass Surface Shading & Color-Preserving Mirror Reflections
    vec3 paneN = normalize(vec3(
        sp.tilt2D * (0.50 + 0.82 * depthAmt) * stressCurve + relW * (0.55 * depthAmt),
        1.0
    ));

    // Fresnel angle-dependent self-reflection of the real scene (pure photo colors, zero artificial tint)
    float fresnel = pow(1.0 - clamp(paneN.z, 0.0, 1.0), 1.85);
    vec2 reflUv = clamp(vGlobalUv + (paneN.xy * 0.13 + blastDir * 0.025) / aspectScale, 0.001, 0.999);
    vec3 sceneRefl = texture(uSourceTex, globalToSourceUv(reflUv)).rgb;
    float reflMix = clamp(fresnel * (0.30 + 0.16 * highlight) * depthAmt * stressCurve, 0.0, 0.25);
    shardColor = mix(shardColor, max(shardColor, sceneRefl * 1.10), reflMix);

    // Directional grazing sheen across each tilted glass plane (makes facets unmistakable even on plain backgrounds!)
    vec3 H1 = normalize(keyLight3D + vec3(0.0, 0.0, 1.0));
    vec3 H2 = normalize(rimLight3D + vec3(0.0, 0.0, 1.0));
    float specBroad = pow(max(dot(paneN, H1), 0.0), 6.5) * 0.12 + pow(max(dot(paneN, H2), 0.0), 9.0) * 0.05;
    float specTight = pow(max(dot(paneN, H1), 0.0), 38.0) * 0.24;
    float planeSheen = (dot(paneN.xy, keyLight2D) * 0.11 + dot(relW, sp.tilt2D) * 0.16) * depthAmt * stressCurve;
    shardColor = shardColor * (1.0 + clamp(planeSheen, -0.14, 0.16))
               + vec3(specBroad + specTight) * depthAmt * (0.40 + 0.60 * stressCurve);

    // 9. Depth-Aware Cast Shadows Between Shards (3D Elevation & Step Separation)
    float lightFacing = dot(bestEdgeNorm, keyLight2D);
    float depthStep = spN.depth - sp.depth;
    float shadowSide = clamp(-lightFacing * 0.72 + 0.28, 0.0, 1.0);
    float stepFactor = clamp(depthStep * 0.80 + 0.35, 0.0, 1.35);
    float shadowW = pxWorld * mix(2.8, 10.5, depthAmt) * (0.42 + 0.58 * crackRank) * stepFactor;
    float edgeShadow = (1.0 - smoothstep(0.0, shadowW, shardEdgeDist))
                     * shadowSide * (0.22 + 0.44 * clamp(depthStep + 0.35, 0.0, 1.0))
                     * depthAmt * stressCurve;
    shardColor *= (1.0 - edgeShadow);

    // 10. Crisp, Directional, Non-Wireframe Layered Fracture Boundaries
    float edgeVis = smoothstep(0.0, 0.28, combinedStress);
    // Keep primary radiating rays continuous across outer low-stress shards into the shooting tips
    if (crackRank > 1.10) {
        float rayVis = max(domRayTipFade, anyRayTipFade);
        edgeVis = max(edgeVis, rayVis * rayVis);
    }
    float edgeSparkle = 0.42 + 0.85 * chipNoise;
    // Sharper directional falloff: ONLY edges catching the key/rim light glint brightly; dark edges stay dark!
    float bevelLit = pow(max(lightFacing, 0.0), 3.2);
    float bevelRimCatch = pow(max(-lightFacing, 0.0), 4.8) * 0.24;

    float coreW = pxWorld * mix(0.55, 1.25, clamp(crackRank * 0.70, 0.0, 1.0)) * (0.72 + 0.52 * chipNoise);
    float crackCore = (1.0 - smoothstep(coreW * 0.20, coreW * 1.15, shardEdgeDist)) * edgeVis;

    // Razor-crisp specular rim (1.2-2.0px, NOT a thick white neon bar!)
    float rimW = pxWorld * mix(1.0, 2.2, depthAmt) * (0.65 + 0.35 * crackRank);
    float rimLine = 1.0 - smoothstep(0.0, rimW, abs(shardEdgeDist - coreW * 1.05));
    // Subtle translucent glass-body catch strictly on lit bevels (modulated by scene brightness!)
    float sceneLuma = dot(shardColor, vec3(0.299, 0.587, 0.114));
    float bevelBody = bevelBand * bevelLit * (0.10 + 0.18 * sceneLuma) * depthAmt * highlight * edgeVis;
    float specEdge = rimLine * (bevelLit * 0.96 + bevelRimCatch) * edgeSparkle * highlight * (0.38 + 0.62 * crackRank) * edgeVis;

    // Subtle crisp corner sparkle where fracture lines meet
    float cornerMask = (1.0 - smoothstep(0.0, pxWorld * 3.6, shardEdgeDist))
                     * (1.0 - smoothstep(0.0, pxWorld * 4.4, max(bestEdge2W - gapW, 0.0)));
    float cornerGlint = cornerMask * (0.30 + 0.70 * edgeSparkle) * highlight * depthAmt * 0.48 * edgeVis;

    // Tiny sharp dark impact puncture at exact center
    float corePuncture = exp(-minImpDistNorm * 48.0) * 0.50;

    vec3 finalCol = shardColor;

    // Subtle internal branching hairlines inside large intact slabs
    if (hairlineMask > 0.005) {
        float hLit = pow(max(dot(hairlineNorm, keyLight2D), 0.0), 3.0);
        finalCol = mix(finalCol, finalCol * 0.48, hairlineMask * 0.50);
        finalCol += vec3(0.98, 0.99, 1.0) * hairlineMask * hLit * highlight * 0.42;
    }

    if (breakawayActive) {
        // Separated shards float cleanly over backdrop with crisp lit cut-glass rims & cast drop shadows
        float shardAlpha = smoothstep(max(gapW - pxWorld * 0.6, 0.0), gapW + pxWorld * 0.95, bestEdgeW);

        vec3 litShard = finalCol + vec3(0.97, 0.985, 1.0) * (specEdge * 1.10 + bevelBody * 1.15 + cornerGlint);
        litShard = mix(litShard, litShard * 0.28, crackCore * 0.52);

        float gapShadow = (1.0 - shardAlpha) * clamp(-lightFacing * 0.85 + 0.30, 0.0, 1.0) * (0.45 + 0.35 * depthAmt);
        vec3 gapBg = backdropCol * (1.0 - gapShadow * 0.70);

        finalCol = mix(gapBg, clamp(litShard, 0.0, 1.0), shardAlpha);
    } else {
        finalCol = mix(finalCol, finalCol * 0.18, crackCore * (0.44 + 0.38 * highlight));
        finalCol = mix(finalCol, finalCol * 0.15, corePuncture * 0.65);
        finalCol += vec3(0.98, 0.99, 1.0) * (specEdge + bevelBody + cornerGlint);
    }

    finalCol = clamp(finalCol, 0.0, 1.0);
    fragColor = vec4(mix(origColor, finalCol, effectMask), 1.0);
}
