#version 330 core

uniform sampler2D uColorTex;
uniform sampler2D uDepthTex;
uniform mat4 uViewProj;
uniform mat4 uInvViewProj;
uniform vec2 uResolution;
uniform vec3 uCamPos;
uniform float uTime;
uniform float uWetness;
uniform float uPuddleCoverage;
uniform float uReflectionStrength;
uniform float uMaxDist;
uniform float uRippleStrength;
uniform float uRainAmount;
uniform int uRipples;
uniform int uReflectionSteps;

// Live environmental lighting & sky IBL uniforms (from VisualEnvironment)
uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform vec3 uSkyColor;
uniform vec3 uHorizonColor;
uniform float uSkyExposure;

in vec2 vUv;
out vec4 fragColor;

const float PI = 3.14159265359;

vec3 toLinear(vec3 srgb) {
    return pow(max(srgb, vec3(0.0)), vec3(2.2));
}

vec3 toSRGB(vec3 lin) {
    return pow(max(lin, vec3(0.0)), vec3(1.0 / 2.2));
}

vec3 softHighlightRollOff(vec3 lin) {
    vec3 peak = max(lin - vec3(0.82), vec3(0.0));
    return min(lin, vec3(0.82)) + (peak / (vec3(1.0) + peak * 1.15)) * 0.38;
}

float ign(vec2 p) {
    return fract(52.9829189 * fract(dot(p, vec2(0.06711056, 0.00583715))));
}

float hash21(vec2 p) {
    p = fract(p * vec2(127.1, 311.7));
    p += dot(p, p + 19.19);
    return fract(p.x * p.y);
}

vec2 hash22(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xx + p3.yz) * p3.zy);
}

float valNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float fbmPuddle(vec2 p) {
    vec2 warp = vec2(valNoise(p * 0.55 + vec2(5.2, 1.3)), valNoise(p * 0.55 + vec2(9.1, 6.7))) - 0.5;
    p += warp * 1.25;
    float v = 0.0;
    float a = 0.52;
    mat2 rot = mat2(0.80, -0.60, 0.60, 0.80);
    for (int i = 0; i < 3; i++) {
        v += a * valNoise(p);
        p = rot * p * 2.02 + vec2(13.1, 7.9);
        a *= 0.49;
    }
    return v;
}

vec3 reconstructCamRelPos(vec2 uv, float depth) {
    vec4 clip = vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    vec4 w = uInvViewProj * clip;
    return w.xyz / max(abs(w.w), 1e-6) * sign(w.w);
}

float ggxSpecular(vec3 N, vec3 Vdir, vec3 L, float roughness) {
    float ndotl = max(dot(N, L), 0.0);
    float ndotv = max(dot(N, Vdir), 0.001);
    if (ndotl <= 0.001) return 0.0;
    vec3 H = normalize(L + Vdir);
    float ndoth = max(dot(N, H), 0.0);
    float vdoth = max(dot(Vdir, H), 0.0);
    float a = max(0.035, roughness * roughness);
    float a2 = a * a;
    float denom = ndoth * ndoth * (a2 - 1.0) + 1.0;
    float D = a2 / (PI * denom * denom + 1e-5);
    float k = (roughness + 1.0);
    k = (k * k) * 0.125;
    float G = (ndotv / (ndotv * (1.0 - k) + k)) * (ndotl / (ndotl * (1.0 - k) + k));
    float F = 0.022 + 0.978 * pow(1.0 - vdoth, 5.0);
    return min(4.2, (D * G * F) / (4.0 * ndotv * ndotl + 1e-4) * ndotl);
}

vec3 evalSkyIbl(vec3 dir) {
    float h = clamp(dir.y, 0.0, 1.0);
    vec3 col = mix(toLinear(uHorizonColor), toLinear(uSkyColor), pow(h, 0.58));
    float sunAlign = max(dot(normalize(dir), normalize(uSunDir)), 0.0);
    col += toLinear(uSunColor) * (pow(sunAlign, 42.0) * 0.55 + pow(sunAlign, 8.0) * 0.10);
    return col * clamp(uSkyExposure, 0.08, 1.0);
}

vec2 puddleRippleGrad(vec2 worldXZ, float t, float rate) {
    vec2 grad = vec2(0.0);
    for (int layer = 0; layer < 2; layer++) {
        float freq = (layer == 0) ? 1.55 : 2.55;
        vec2 p = worldXZ * freq + vec2(float(layer) * 14.3, float(layer) * 8.1);
        vec2 cell = floor(p);
        vec2 f = fract(p);
        for (int ox = -1; ox <= 1; ox++) {
            for (int oy = -1; oy <= 1; oy++) {
                vec2 nb = cell + vec2(float(ox), float(oy));
                vec2 rnd = hash22(nb);
                float phase = fract(t * (0.70 + 0.44 * rnd.x) * rate + rnd.y * 6.2831);
                vec2 center = vec2(float(ox), float(oy)) + 0.18 + 0.64 * rnd;
                vec2 d = f - center;
                float dist = length(d);
                float ring = dist - phase * 0.78;
                float env = exp(-abs(ring) * 14.5) * (1.0 - phase) * (1.0 - phase * 0.35) * smoothstep(0.0, 0.07, phase);
                float wave = (sin(ring * 35.0) + 0.30 * sin(ring * 58.0 + 0.9)) * env;
                grad += (d / max(dist, 0.001)) * wave;
            }
        }
    }
    return grad;
}

vec3 sampleBlurredLinear(vec2 uv, float spreadPx, float rotAngle) {
    if (spreadPx <= 0.35) {
        return toLinear(texture(uColorTex, uv).rgb);
    }
    vec2 px = spreadPx / uResolution;
    mat2 rot = mat2(cos(rotAngle), -sin(rotAngle), sin(rotAngle), cos(rotAngle));
    vec3 sum = toLinear(texture(uColorTex, uv).rgb) * 0.28;
    const vec2 taps[6] = vec2[6](
        vec2( 0.50,  0.15), vec2(-0.35,  0.42),
        vec2(-0.42, -0.35), vec2( 0.85, -0.32),
        vec2(-0.18,  0.90), vec2(-0.88, -0.14)
    );
    for (int i = 0; i < 6; i++) {
        vec2 off = (rot * taps[i]) * px;
        sum += toLinear(texture(uColorTex, clamp(uv + off, vec2(0.002), vec2(0.998))).rgb) * 0.12;
    }
    return sum;
}

void main() {
    float depth = texture(uDepthTex, vUv).r;
    if (depth >= 0.99985) {
        discard;
    }

    vec3 P = reconstructCamRelPos(vUv, depth);
    float dist = length(P);
    if (dist < 0.38 || dist > uMaxDist) {
        discard;
    }

    vec2 texel = 1.0 / uResolution;
    vec2 uvR = min(vUv + vec2(texel.x, 0.0), vec2(0.9995));
    vec2 uvL = max(vUv - vec2(texel.x, 0.0), vec2(0.0005));
    vec2 uvU = min(vUv + vec2(0.0, texel.y), vec2(0.9995));
    vec2 uvD = max(vUv - vec2(0.0, texel.y), vec2(0.0005));

    float dR = texture(uDepthTex, uvR).r;
    float dL = texture(uDepthTex, uvL).r;
    float dU = texture(uDepthTex, uvU).r;
    float dD = texture(uDepthTex, uvD).r;

    vec3 dPdx = (abs(dR - depth) < abs(depth - dL))
        ? (reconstructCamRelPos(uvR, dR) - P)
        : (P - reconstructCamRelPos(uvL, dL));
    vec3 dPdy = (abs(dU - depth) < abs(depth - dD))
        ? (reconstructCamRelPos(uvU, dU) - P)
        : (P - reconstructCamRelPos(uvD, dD));

    vec3 N = cross(dPdx, dPdy);
    float nLen = length(N);
    if (nLen < 1e-6) {
        discard;
    }
    N /= nLen;

    vec3 V = P / dist;
    vec3 Vdir = -V;
    if (dot(N, Vdir) < 0.0) {
        N = -N;
    }

    float floorMask = smoothstep(0.74, 0.92, N.y);
    if (floorMask <= 0.005) {
        discard;
    }

    float distFade = 1.0 - smoothstep(uMaxDist * 0.55, uMaxDist, dist);
    if (distFade <= 0.005) {
        discard;
    }

    vec2 worldXZ = P.xz + uCamPos.xz;
    float puddleNoise = fbmPuddle(worldXZ * 0.16);
    float threshold = mix(0.82, 0.24, clamp(uPuddleCoverage, 0.0, 1.0));
    float puddleMask = smoothstep(threshold - 0.10, threshold + 0.08, puddleNoise);
    float dampMask = smoothstep(threshold - 0.28, threshold + 0.05, puddleNoise);
    float roughness = mix(0.30, 0.03, puddleMask);

    vec3 baseLin = toLinear(texture(uColorTex, vUv).rgb);
    float darkFactor = clamp(uWetness * 0.30 * (0.45 * dampMask + 0.55 * puddleMask) * floorMask * distFade, 0.0, 0.70);
    vec3 wetLin = pow(max(baseLin, vec3(1e-4)), vec3(1.0 + darkFactor * 0.65)) * (1.0 - darkFactor * 0.26);

    vec3 reflN = N;
    float rippleEnergy = 0.0;
    if (uRipples != 0 && puddleMask > 0.04 && uRippleStrength > 0.01) {
        float rate = clamp(0.75 + uRainAmount * 0.45, 0.6, 1.8);
        vec2 g = puddleRippleGrad(worldXZ, uTime, rate);
        float amp = 0.036 * uRippleStrength * puddleMask;
        reflN = normalize(vec3(N.x + g.x * amp, N.y, N.z + g.y * amp));
        rippleEnergy = clamp(length(g) * 0.85 * uRippleStrength * puddleMask, 0.0, 1.0);
    }

    float noiseJitter = ign(gl_FragCoord.xy);
    float reflectMask = clamp((0.20 * dampMask + 0.80 * puddleMask) * floorMask * distFade, 0.0, 1.0);
    if (reflectMask > 0.02 && uReflectionStrength > 0.01) {
        vec3 R = reflect(V, reflN);
        if (R.y > 0.002) {
            int steps = clamp(uReflectionSteps * 2, 10, 44);
            vec4 clipP = uViewProj * vec4(P, 1.0);
            vec4 clipR = uViewProj * vec4(R, 0.0);

            float stepSize = 0.11;
            float t = 0.055 + noiseJitter * stepSize * 0.85;
            float prevT = 0.0;
            vec2 hitUv = vec2(-1.0);
            float hitDist = 18.0;
            float hitConf = 0.0;
            bool hit = false;

            for (int i = 0; i < 44; i++) {
                if (i >= steps) break;
                vec4 clipS = clipP + clipR * t;
                if (clipS.w <= 1e-4) break;
                vec3 scr = (clipS.xyz / clipS.w) * 0.5 + 0.5;
                if (scr.x < 0.001 || scr.x > 0.999 || scr.y < 0.001 || scr.y > 0.999 || scr.z <= 0.0 || scr.z >= 1.0) break;
                float sceneDepth = texture(uDepthTex, scr.xy).r;
                if (sceneDepth < 0.99985 && scr.z > sceneDepth) {
                    vec3 samplePos = P + R * t;
                    vec3 scenePos = reconstructCamRelPos(scr.xy, sceneDepth);
                    float rayDist = length(samplePos);
                    float sceneDist = length(scenePos);
                    float diff = rayDist - sceneDist;
                    float thickness = max(0.30, stepSize * 2.05 + rayDist * 0.025);
                    if (diff > 0.0 && diff < thickness) {
                        float lo = prevT;
                        float hi = t;
                        vec2 bestUv = scr.xy;
                        for (int b = 0; b < 5; b++) {
                            float mid = 0.5 * (lo + hi);
                            vec4 mClip = clipP + clipR * mid;
                            if (mClip.w <= 1e-4) { lo = mid; continue; }
                            vec3 mScr = (mClip.xyz / mClip.w) * 0.5 + 0.5;
                            if (mScr.x < 0.001 || mScr.x > 0.999 || mScr.y < 0.001 || mScr.y > 0.999) { lo = mid; continue; }
                            if (mScr.z > texture(uDepthTex, mScr.xy).r) {
                                hi = mid;
                                bestUv = mScr.xy;
                            } else {
                                lo = mid;
                            }
                        }
                        hitUv = bestUv;
                        hitDist = hi;
                        hitConf = 1.0;
                        hit = true;
                        break;
                    }
                }
                prevT = t;
                t += stepSize;
                stepSize = min(stepSize * 1.11, 2.3);
            }

            vec3 skyIbl = evalSkyIbl(R);
            vec3 reflLin = skyIbl;
            float reflWeight = 0.34 * clamp(uSkyExposure, 0.10, 1.0);

            if (hit) {
                vec2 edgeV = smoothstep(vec2(0.0), vec2(0.08), hitUv) * smoothstep(vec2(1.0), vec2(0.92), hitUv);
                float edgeFade = edgeV.x * edgeV.y;
                float blurPx = clamp(hitDist * 0.08 + roughness * 6.5, 0.0, 3.0);
                vec3 ssrLin = sampleBlurredLinear(hitUv, blurPx, noiseJitter * 6.28318);
                reflLin = mix(skyIbl, ssrLin, edgeFade * hitConf);
                reflWeight = mix(reflWeight, 1.0, edgeFade * hitConf);
            }

            float ndotv = clamp(dot(reflN, Vdir), 0.0, 1.0);
            float schlick = 0.024 + 0.976 * pow(1.0 - ndotv, 4.0);
            float mixAmt = clamp(uReflectionStrength * 0.52 * schlick * reflWeight * reflectMask, 0.0, 0.88);
            wetLin = mix(wetLin, reflLin, mixAmt);
        }
    }

    float specGGX = ggxSpecular(reflN, Vdir, normalize(uSunDir), mix(roughness, 0.05, rippleEnergy * 0.6));
    vec3 skyTintLin = mix(toLinear(uHorizonColor), toLinear(uSkyColor), 0.50);
    wetLin += toLinear(uSunColor) * (specGGX * 0.32 * puddleMask * clamp(uSkyExposure, 0.08, 1.0) * distFade);
    wetLin += skyTintLin * (rippleEnergy * 0.14 * distFade * clamp(uSkyExposure, 0.15, 1.0));

    vec3 outSrgb = toSRGB(softHighlightRollOff(wetLin));
    outSrgb = clamp(outSrgb + (noiseJitter - 0.5) / 255.0, 0.0, 1.0);
    float outAlpha = clamp(max(darkFactor * 1.35, puddleMask * floorMask * distFade * 0.94), 0.0, 1.0);
    fragColor = vec4(outSrgb, outAlpha);
}
