#version 330 core

uniform sampler2D uColorTex;
uniform sampler2D uDepthTex;
uniform mat4 uViewProj;
uniform mat4 uInvViewProj;
uniform vec2 uResolution;
uniform vec3 uCamPos;
uniform float uReflectionStrength;
uniform float uDarkening;
uniform float uTime;
uniform int uQuality;
uniform int uRipples;
uniform float uRippleSpeed;
uniform float uRainGrad;
uniform float uFogStart;
uniform float uFogEnd;
uniform float uFogOverride;
uniform vec4 uFogColor;

// Live environmental lighting & sky IBL uniforms (from VisualEnvironment)
uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform vec3 uSkyColor;
uniform vec3 uHorizonColor;
uniform float uSkyExposure;

// Temporal SSR Reprojection & Denoising uniforms (from SharedSceneCapture.TemporalSsrSlot)
uniform sampler2D uHistoryTex;
uniform mat4 uPrevViewProj;
uniform vec3 uCamDelta;
uniform int uHasHistory;
uniform int uFrameIndex;

in vec2 vUv;
out vec4 fragColor;

const float PI = 3.14159265359;

// ---- Color space & filmic highlight control (exact Linear <-> sRGB, zero double gamma)
vec3 toLinear(vec3 srgb) {
    return pow(max(srgb, vec3(0.0)), vec3(2.2));
}

vec3 toSRGB(vec3 lin) {
    return pow(max(lin, vec3(0.0)), vec3(1.0 / 2.2));
}

// Gentle shoulder only for HDR specular peaks while preserving vanilla midtones identically
vec3 softHighlightRollOff(vec3 lin) {
    vec3 peak = max(lin - vec3(0.82), vec3(0.0));
    return min(lin, vec3(0.82)) + (peak / (vec3(1.0) + peak * 1.15)) * 0.38;
}

// Interleaved Gradient Noise (blue-noise-like screen-space dithering & jitter)
float ign(vec2 p) {
    return fract(52.9829189 * fract(dot(p, vec2(0.06711056, 0.00583715))));
}

float hash21(vec2 p) {
    p = fract(p * vec2(234.34, 435.345));
    p += dot(p, p + 34.23);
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
    // Quintic Hermite interpolation for C2 continuity (zero grid creases)
    vec2 u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

// Domain-warped 3-octave FBM for organic rain-soaked porosity & natural puddle pools
float fbmWet(vec2 p) {
    vec2 warp = vec2(valNoise(p * 0.65 + vec2(3.1, 7.4)), valNoise(p * 0.65 + vec2(11.7, 2.3))) - 0.5;
    p += warp * 1.35;
    float v = 0.0;
    float a = 0.54;
    mat2 rot = mat2(0.80, -0.60, 0.60, 0.80);
    for (int i = 0; i < 3; i++) {
        v += a * valNoise(p);
        p = rot * p * 2.03 + vec2(17.3, 9.2);
        a *= 0.48;
    }
    return v;
}

vec3 reconstructCamRelPos(vec2 uv, float depth) {
    vec4 clip = vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    vec4 w = uInvViewProj * clip;
    return w.xyz / max(abs(w.w), 1e-6) * sign(w.w);
}

// Physically-based Cook-Torrance GGX specular lobe for sun/moon glints on wet films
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
    float gv = ndotv / (ndotv * (1.0 - k) + k);
    float gl = ndotl / (ndotl * (1.0 - k) + k);
    float G = gv * gl;

    float F = 0.02 + 0.98 * pow(1.0 - vdoth, 5.0);
    return min(4.5, (D * G * F) / (4.0 * ndotv * ndotl + 1e-4) * ndotl);
}

// Analytical sky & horizon IBL fallback when SSR ray misses screen bounds
vec3 evalSkyIbl(vec3 dir) {
    float h = clamp(dir.y, 0.0, 1.0);
    vec3 skyLin = toLinear(uSkyColor);
    vec3 horLin = toLinear(uHorizonColor);
    vec3 col = mix(horLin, skyLin, pow(h, 0.58));
    float sunAlign = max(dot(normalize(dir), normalize(uSunDir)), 0.0);
    col += toLinear(uSunColor) * (pow(sunAlign, 48.0) * 0.65 + pow(sunAlign, 8.0) * 0.12);
    return col * clamp(uSkyExposure, 0.08, 1.0);
}

// Multi-layer expanding capillary raindrop ripples in world XZ space
vec2 computeRippleNormalOffset(vec2 worldXZ, float t) {
    vec2 grad = vec2(0.0);
    int layers = (uQuality <= 0) ? 1 : 2;
    for (int layer = 0; layer < 2; layer++) {
        if (layer >= layers) break;
        float scale = (layer == 0) ? 1.40 : 2.30;
        vec2 p = worldXZ * scale + vec2(float(layer) * 19.7, float(layer) * 11.3);
        vec2 cell = floor(p);
        vec2 f = fract(p);
        for (int ox = -1; ox <= 1; ox++) {
            for (int oy = -1; oy <= 1; oy++) {
                vec2 nb = cell + vec2(float(ox), float(oy));
                vec2 rnd = hash22(nb);
                float phase = fract(t * (0.62 + 0.36 * rnd.x) + rnd.y * 6.2831);
                vec2 center = vec2(float(ox), float(oy)) + 0.20 + 0.60 * rnd;
                vec2 d = f - center;
                float dist = length(d);
                float radius = phase * 0.74;
                float ring = dist - radius;
                float env = exp(-abs(ring) * 13.5) * (1.0 - phase) * (1.0 - phase * 0.35) * smoothstep(0.0, 0.07, phase);
                // Primary crest + subtle trailing capillary harmonic
                float wave = (sin(ring * 32.0) + 0.35 * sin(ring * 56.0 + 1.1)) * env;
                grad += (d / max(dist, 0.001)) * wave;
            }
        }
    }
    return grad;
}

// IGN-rotated 9-tap Vogel-disc contact-hardening reflection filter (linear color space!)
vec3 sampleBlurredLinear(vec2 uv, float spreadPx, float rotAngle) {
    if (spreadPx <= 0.35) {
        return toLinear(texture(uColorTex, uv).rgb);
    }
    vec2 px = spreadPx / uResolution;
    float cs = cos(rotAngle);
    float sn = sin(rotAngle);
    mat2 rot = mat2(cs, -sn, sn, cs);

    vec3 sum = toLinear(texture(uColorTex, uv).rgb) * 0.24;
    const vec2 taps[8] = vec2[8](
        vec2( 0.42,  0.14), vec2(-0.18,  0.46),
        vec2(-0.52, -0.16), vec2( 0.24, -0.54),
        vec2( 0.86,  0.34), vec2(-0.36,  0.88),
        vec2(-0.92, -0.32), vec2( 0.38, -0.92)
    );
    for (int i = 0; i < 8; i++) {
        vec2 off = (rot * taps[i]) * px;
        sum += toLinear(texture(uColorTex, clamp(uv + off, vec2(0.002), vec2(0.998))).rgb) * 0.095;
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
    float maxRange = max(24.0, uFogEnd);
    if (dist < 0.35 || dist > maxRange) {
        discard;
    }

    // Edge-aware normal reconstruction + zero-cost depth-crevice micro-AO
    vec2 texel = 1.0 / uResolution;
    vec2 uvR = min(vUv + vec2(texel.x, 0.0), vec2(0.9995));
    vec2 uvL = max(vUv - vec2(texel.x, 0.0), vec2(0.0005));
    vec2 uvU = min(vUv + vec2(0.0, texel.y), vec2(0.9995));
    vec2 uvD = max(vUv - vec2(0.0, texel.y), vec2(0.0005));

    float dR = texture(uDepthTex, uvR).r;
    float dL = texture(uDepthTex, uvL).r;
    float dU = texture(uDepthTex, uvU).r;
    float dD = texture(uDepthTex, uvD).r;

    vec3 pR = reconstructCamRelPos(uvR, dR);
    vec3 pL = reconstructCamRelPos(uvL, dL);
    vec3 pU = reconstructCamRelPos(uvU, dU);
    vec3 pD = reconstructCamRelPos(uvD, dD);

    vec3 dPdx = (abs(dR - depth) < abs(depth - dL)) ? (pR - P) : (P - pL);
    vec3 dPdy = (abs(dU - depth) < abs(depth - dD)) ? (pU - P) : (P - pD);

    vec3 N = cross(dPdx, dPdy);
    float nLen = length(N);
    if (nLen < 1e-6) {
        discard;
    }
    N /= nLen;

    vec3 V = P / dist;      // camera -> surface
    vec3 Vdir = -V;         // surface -> camera
    if (dot(N, Vdir) < 0.0) {
        N = -N;
    }

    // Upward horizontal surfaces pool water; vertical walls receive subtle damp clearcoat sheen
    float upMask = smoothstep(0.58, 0.92, N.y);
    float sideMask = smoothstep(-0.10, 0.25, N.y) * (1.0 - upMask) * 0.26;
    float wetMask = clamp(upMask + sideMask, 0.0, 1.0);
    if (wetMask <= 0.005) {
        discard;
    }

    float fogRange = max(4.0, uFogEnd - uFogStart);
    float distFade = 1.0 - smoothstep(uFogStart * 0.52, uFogEnd, dist);
    if (distFade <= 0.005) {
        discard;
    }

    // Subtle crevice contact occlusion from immediate neighbor height discontinuity
    float avgNbY = 0.25 * (pR.y + pL.y + pU.y + pD.y);
    float crevice = clamp((avgNbY - P.y) * 1.6, 0.0, 0.22) * upMask;

    vec3 baseLin = toLinear(texture(uColorTex, vUv).rgb);
    vec2 worldXZ = P.xz + uCamPos.xz;

    // Domain-warped organic porosity & standing puddle pool mask
    float wetField = fbmWet(worldXZ * 0.16);
    float puddleMask = smoothstep(0.38, 0.62, wetField) * upMask;
    float dampMask = smoothstep(0.18, 0.48, wetField) * wetMask;
    float roughness = mix(0.32, 0.035, puddleMask);

    // Physically-inspired Beer-Lambert internal scattering darkening in linear light space
    // Darkens porous materials naturally AND deepens chroma without artificial muddy gray clipping
    float wetPorosity = clamp(uDarkening * (0.58 * dampMask + 0.42 * puddleMask) * distFade, 0.0, 0.85);
    vec3 wetLin = pow(max(baseLin, vec3(1e-4)), vec3(1.0 + wetPorosity * 0.62)) * (1.0 - wetPorosity * 0.24 - crevice * 0.45);

    // Multi-layer analytical raindrop ripple normals
    vec3 reflN = N;
    float rippleEnergy = 0.0;
    if (uRipples != 0 && upMask > 0.12) {
        float rt = uTime * max(0.05, uRippleSpeed);
        vec2 ripGrad = computeRippleNormalOffset(worldXZ, rt);
        float amp = (0.022 + 0.028 * puddleMask) * upMask * (0.72 + 0.28 * clamp(uRainGrad, 0.0, 1.0));
        reflN = normalize(vec3(N.x + ripGrad.x * amp, N.y, N.z + ripGrad.y * amp));
        rippleEnergy = clamp(length(ripGrad) * upMask, 0.0, 1.0);
    }

    // Temporal R2 golden-ratio IGN jitter: staggers sub-ray offsets cleanly across frames for temporal supersampling
    vec2 r2Shift = fract(float(uFrameIndex) * vec2(0.75487766, 0.56984029)) * 64.0;
    float noiseJitter = ign(gl_FragCoord.xy + ((uHasHistory != 0) ? r2Shift : vec2(0.0)));
    vec3 sunDir = normalize(uSunDir);
    float specGGX = ggxSpecular(reflN, Vdir, sunDir, mix(roughness, 0.06, rippleEnergy * 0.65));
    vec3 sunSpecLin = toLinear(uSunColor) * specGGX * (0.28 + 0.42 * puddleMask) * clamp(uSkyExposure, 0.05, 1.0) * distFade * clamp(uReflectionStrength, 0.15, 1.5);

    vec3 outLin = wetLin;

    // Screen-Space Reflections + Physical Sky/Horizon IBL Fallback
    if (upMask > 0.05 && uReflectionStrength > 0.01) {
        vec3 R = reflect(V, reflN);
        if (R.y > 0.002) {
            int maxSteps = (uQuality <= 0) ? 18 : ((uQuality == 1) ? 30 : ((uQuality == 2) ? 46 : 64));
            int refineSteps = (uQuality <= 0) ? 3 : ((uQuality == 1) ? 5 : 7);

            vec4 clipP = uViewProj * vec4(P, 1.0);
            vec4 clipR = uViewProj * vec4(R, 0.0);

            float stepSize = (uQuality <= 0) ? 0.14 : 0.082;
            float t = 0.048 + noiseJitter * stepSize * 0.85;
            float prevT = 0.0;
            vec2 hitUv = vec2(-1.0);
            float hitDist = 20.0;
            float hitConf = 0.0;
            bool hit = false;

            for (int i = 0; i < 64; i++) {
                if (i >= maxSteps) break;
                vec4 clipS = clipP + clipR * t;
                if (clipS.w <= 1e-4) break;
                vec3 scr = (clipS.xyz / clipS.w) * 0.5 + 0.5;
                if (scr.x < 0.001 || scr.x > 0.999 || scr.y < 0.001 || scr.y > 0.999 || scr.z <= 0.0 || scr.z >= 1.0) {
                    break;
                }
                float sceneDepth = texture(uDepthTex, scr.xy).r;
                if (sceneDepth < 0.99985 && scr.z > sceneDepth) {
                    vec3 samplePos = P + R * t;
                    vec3 scenePos = reconstructCamRelPos(scr.xy, sceneDepth);
                    float rayDist = length(samplePos);
                    float sceneDist = length(scenePos);
                    float diff = rayDist - sceneDist;
                    float thickness = max(0.28, stepSize * 2.10 + rayDist * 0.024);
                    if (diff > 0.0 && diff < thickness) {
                        float lo = prevT;
                        float hi = t;
                        vec2 bestUv = scr.xy;
                        for (int b = 0; b < 7; b++) {
                            if (b >= refineSteps) break;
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
                stepSize = min(stepSize * 1.09, 2.15);
            }

            // Physical sky/horizon IBL baseline so missed rays never produce dark holes or viewport-edge cuts
            vec3 skyIbl = evalSkyIbl(R);
            vec3 reflLin = skyIbl;
            float reflWeight = 0.36 * clamp(uSkyExposure, 0.10, 1.0);

            if (hit) {
                vec2 edgeV = smoothstep(vec2(0.0), vec2(0.075), hitUv) * smoothstep(vec2(1.0), vec2(0.925), hitUv);
                float edgeFade = edgeV.x * edgeV.y;
                float blurPx = (uQuality <= 0) ? 0.0 : clamp((hitDist * 0.09 + roughness * 7.5), 0.0, 3.6);
                vec3 ssrLin = sampleBlurredLinear(hitUv, blurPx, noiseJitter * 6.28318);
                reflLin = mix(skyIbl, ssrLin, edgeFade * hitConf);
                reflWeight = mix(reflWeight, 1.0, edgeFade * hitConf);
            }

            if (uFogOverride > 0.5 && uFogColor.a > 0.01) {
                float fogAmt = clamp((dist - uFogStart) / fogRange, 0.0, 1.0) * uFogColor.a;
                reflLin = mix(reflLin, toLinear(uFogColor.rgb), fogAmt * 0.55);
            }

            // Physical Schlick Fresnel (F0 = 0.02 for pure water film, 0.04 for wet mineral surface)
            float ndotv = clamp(dot(reflN, Vdir), 0.0, 1.0);
            float f0 = mix(0.04, 0.022, puddleMask);
            float schlick = f0 + (1.0 - f0) * pow(1.0 - ndotv, 4.2);
            // Boost specular clarity inside standing puddles while keeping damp stone subtly glossy
            float surfaceSpec = mix(0.32, 1.0, puddleMask);
            float reflMix = clamp(uReflectionStrength * 0.68 * schlick * surfaceSpec * reflWeight * upMask * distFade, 0.0, 0.88);
            outLin = mix(outLin, reflLin, reflMix);
        }
    }

    // Add GGX directional sun/moon glints + subtle sky-lit ripple rim catchlight
    vec3 skyTintLin = mix(toLinear(uHorizonColor), toLinear(uSkyColor), 0.45);
    outLin += sunSpecLin + skyTintLin * (rippleEnergy * 0.11 * distFade * clamp(uSkyExposure, 0.15, 1.0) * clamp(uReflectionStrength, 0.2, 1.5));

    // Gentle HDR specular roll-off -> Linear to sRGB
    vec3 outSrgb = toSRGB(softHighlightRollOff(outLin));
    float finalAlpha = clamp(max(wetPorosity * 1.25, (0.35 * dampMask + 0.65 * puddleMask) * distFade * 0.96), 0.0, 1.0);

    // Temporal SSR Reprojection + Motion-Adaptive Rejection + Variance Clamping (silky noise-free reflections!)
    if (uHasHistory != 0 && finalAlpha > 0.02) {
        vec4 prevClip = uPrevViewProj * vec4(P + uCamDelta, 1.0);
        if (prevClip.w > 1e-4) {
            vec2 prevUv = (prevClip.xyz / prevClip.w).xy * 0.5 + 0.5;
            if (prevUv.x > 0.003 && prevUv.x < 0.997 && prevUv.y > 0.003 && prevUv.y < 0.997) {
                vec4 hist = texture(uHistoryTex, prevUv);
                if (hist.a > 0.04) {
                    float velPx = length((prevUv - vUv) * uResolution);
                    float alphaDiff = abs(hist.a - finalAlpha);
                    // Tight luminance & chromaticity clamp envelope prevents ghosting behind moving entities
                    vec3 clampLo = max(vec3(0.0), outSrgb - vec3(0.11));
                    vec3 clampHi = min(vec3(1.0), outSrgb + vec3(0.11));
                    vec3 clampedHist = clamp(hist.rgb, clampLo, clampHi);
                    float motionAtten = exp(-velPx * 0.14) * exp(-alphaDiff * 7.5);
                    float histWeight = clamp(0.76 * motionAtten, 0.0, 0.78);
                    outSrgb = mix(outSrgb, clampedHist, histWeight);
                    finalAlpha = mix(finalAlpha, hist.a, histWeight * 0.45);
                }
            }
        }
    }

    outSrgb = clamp(outSrgb + (ign(gl_FragCoord.xy) - 0.5) / 255.0, 0.0, 1.0);
    fragColor = vec4(outSrgb, finalAlpha);
}
