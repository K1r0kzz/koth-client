#version 330 core

uniform sampler2D uColorTex;
uniform sampler2D uDepthTex;
uniform mat4 uViewProj;
uniform mat4 uInvViewProj;
uniform vec2 uResolution;
uniform vec3 uCamPos;
uniform float uTime;
uniform float uStrength;
uniform float uMaxDist;
uniform float uBlur;
uniform float uFresnel;
uniform float uRipple;
uniform vec3 uTint;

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

vec3 toLinear(vec3 srgb) {
    return pow(max(srgb, vec3(0.0)), vec3(2.2));
}

vec3 toSRGB(vec3 lin) {
    return pow(max(lin, vec3(0.0)), vec3(1.0 / 2.2));
}

vec3 softHighlightRollOff(vec3 lin) {
    vec3 peak = max(lin - vec3(0.84), vec3(0.0));
    return min(lin, vec3(0.84)) + (peak / (vec3(1.0) + peak * 1.10)) * 0.36;
}

// Interleaved gradient noise (eliminates raymarch stairstepping & 8-bit banding)
float ign(vec2 p) {
    return fract(52.9829189 * fract(dot(p, vec2(0.06711056, 0.00583715))));
}

float hash21(vec2 p) {
    p = fract(p * vec2(127.1, 311.7));
    p += dot(p, p + 19.19);
    return fract(p.x * p.y);
}

float valNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    return mix(
        mix(hash21(i), hash21(i + vec2(1.0, 0.0)), u.x),
        mix(hash21(i + vec2(0.0, 1.0)), hash21(i + vec2(1.0, 1.0)), u.x),
        u.y
    );
}

// Organic curl-inspired micro-ripple perturbation (eliminates periodic sine-grid look)
vec2 organicRippleGrad(vec2 wxz, float t) {
    vec2 p1 = wxz * 1.85 + vec2(t * 0.38, -t * 0.27);
    vec2 p2 = wxz * 3.40 + vec2(-t * 0.52, t * 0.44);
    float eps = 0.08;
    float n0 = valNoise(p1) * 0.65 + valNoise(p2) * 0.35;
    float nx = valNoise(p1 + vec2(eps, 0.0)) * 0.65 + valNoise(p2 + vec2(eps, 0.0)) * 0.35;
    float nz = valNoise(p1 + vec2(0.0, eps)) * 0.65 + valNoise(p2 + vec2(0.0, eps)) * 0.35;
    return vec2(nx - n0, nz - n0) / eps;
}

vec3 reconstructCamRelPos(vec2 uv, float depth) {
    vec4 clip = vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    vec4 w = uInvViewProj * clip;
    return w.xyz / max(abs(w.w), 1e-6) * sign(w.w);
}

vec3 evalSkyIbl(vec3 dir) {
    float h = clamp(dir.y, 0.0, 1.0);
    vec3 col = mix(toLinear(uHorizonColor), toLinear(uSkyColor), pow(h, 0.58));
    float sunAlign = max(dot(normalize(dir), normalize(uSunDir)), 0.0);
    col += toLinear(uSunColor) * (pow(sunAlign, 46.0) * 0.60 + pow(sunAlign, 8.0) * 0.12);
    return col * clamp(uSkyExposure, 0.10, 1.0);
}

float ggxClearcoat(vec3 N, vec3 Vdir, vec3 L, float rough) {
    float ndotl = max(dot(N, L), 0.0);
    float ndotv = max(dot(N, Vdir), 0.001);
    if (ndotl <= 0.001) return 0.0;
    vec3 H = normalize(L + Vdir);
    float ndoth = max(dot(N, H), 0.0);
    float a = max(0.03, rough * rough);
    float a2 = a * a;
    float d = ndoth * ndoth * (a2 - 1.0) + 1.0;
    float D = a2 / (PI * d * d + 1e-5);
    float F = 0.04 + 0.96 * pow(1.0 - max(dot(Vdir, H), 0.0), 5.0);
    return min(3.2, D * F * 0.25 * ndotl);
}

// 9-tap IGN-rotated Vogel-disc contact-hardening blur computed in linear color space
vec3 sampleBlurredLinear(vec2 uv, float spreadPx, float rotAngle) {
    if (spreadPx <= 0.30) {
        return toLinear(texture(uColorTex, uv).rgb);
    }
    vec2 px = spreadPx / uResolution;
    mat2 rot = mat2(cos(rotAngle), -sin(rotAngle), sin(rotAngle), cos(rotAngle));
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
    if (dist < 0.42 || dist > uMaxDist) {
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

    float floorMask = smoothstep(0.76, 0.93, N.y);
    if (floorMask <= 0.005) {
        discard;
    }

    // Organic curl-inspired wet-floor micro-ripple perturbation in world XZ space
    vec3 reflN = N;
    if (uRipple > 0.005) {
        vec2 wxz = P.xz + uCamPos.xz;
        vec2 rg = organicRippleGrad(wxz, uTime);
        float amp = uRipple * 0.018;
        reflN = normalize(vec3(N.x + rg.x * amp, N.y, N.z + rg.y * amp));
    }

    vec3 R = reflect(V, reflN);
    if (R.y <= 0.002) {
        discard;
    }

    vec4 clipP = uViewProj * vec4(P, 1.0);
    vec4 clipR = uViewProj * vec4(R, 0.0);

    vec2 hitUv = vec2(-1.0);
    float hitDist = 14.0;
    float hitConf = 0.0;

    vec2 r2Shift = fract(float(uFrameIndex) * vec2(0.75487766, 0.56984029)) * 64.0;
    float jitter = ign(gl_FragCoord.xy + ((uHasHistory != 0) ? r2Shift : vec2(0.0)));
    float stepSize = 0.075;
    float t = 0.045 + jitter * stepSize * 0.85;
    float prevT = 0.0;
    bool hit = false;

    for (int i = 0; i < 48; i++) {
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
            float thickness = max(0.28, stepSize * 2.05 + rayDist * 0.024);

            if (diff > 0.0 && diff < thickness) {
                float lo = prevT;
                float hi = t;
                vec2 bestUv = scr.xy;
                for (int b = 0; b < 7; b++) {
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
        stepSize = min(stepSize * 1.095, 2.0);
    }

    vec3 skyIbl = evalSkyIbl(R);
    vec3 reflLin = skyIbl;
    float effConf = 0.52 * clamp(uSkyExposure, 0.12, 1.0);

    if (hit) {
        vec2 edgeV = smoothstep(vec2(0.0), vec2(0.065), hitUv) * smoothstep(vec2(1.0), vec2(0.935), hitUv);
        float edgeFade = edgeV.x * edgeV.y;
        float spreadPx = uBlur * 3.8 * mix(0.16, 1.0, clamp(hitDist / 13.0, 0.0, 1.0));
        vec3 ssrLin = sampleBlurredLinear(hitUv, spreadPx, jitter * 6.28318);
        reflLin = mix(skyIbl, ssrLin, edgeFade * hitConf);
        effConf = mix(effConf, 1.0, edgeFade * hitConf);
    }

    // Energy-conserving tint + GGX clearcoat sun shimmer
    vec3 tintLin = toLinear(uTint);
    float spec = ggxClearcoat(reflN, Vdir, normalize(uSunDir), clamp(0.06 + uBlur * 0.28, 0.04, 0.38));
    reflLin = reflLin * tintLin + toLinear(uSunColor) * (spec * 0.26 * clamp(uSkyExposure, 0.08, 1.0));

    float distFade = 1.0 - smoothstep(uMaxDist * 0.60, uMaxDist, dist);
    float ndotv = clamp(dot(reflN, Vdir), 0.0, 1.0);
    float schlick = mix(0.08, 1.0, pow(1.0 - ndotv, 2.8) * uFresnel);
    float fresnel = mix(0.42, 1.0, clamp(schlick, 0.0, 1.0));

    float alpha = clamp(uStrength * floorMask * fresnel * distFade * effConf, 0.0, 0.88);
    if (alpha <= 0.005) {
        discard;
    }

    vec3 outSrgb = toSRGB(softHighlightRollOff(reflLin));

    // Temporal SSR Reprojection + Motion-Adaptive Rejection + Variance Clamping
    if (uHasHistory != 0) {
        vec4 prevClip = uPrevViewProj * vec4(P + uCamDelta, 1.0);
        if (prevClip.w > 1e-4) {
            vec2 prevUv = (prevClip.xyz / prevClip.w).xy * 0.5 + 0.5;
            if (prevUv.x > 0.003 && prevUv.x < 0.997 && prevUv.y > 0.003 && prevUv.y < 0.997) {
                vec4 hist = texture(uHistoryTex, prevUv);
                if (hist.a > 0.04) {
                    float velPx = length((prevUv - vUv) * uResolution);
                    float alphaDiff = abs(hist.a - alpha);
                    vec3 clampLo = max(vec3(0.0), outSrgb - vec3(0.12));
                    vec3 clampHi = min(vec3(1.0), outSrgb + vec3(0.12));
                    vec3 clampedHist = clamp(hist.rgb, clampLo, clampHi);
                    float motionAtten = exp(-velPx * 0.14) * exp(-alphaDiff * 7.0);
                    float histWeight = clamp(0.78 * motionAtten, 0.0, 0.80);
                    outSrgb = mix(outSrgb, clampedHist, histWeight);
                    alpha = mix(alpha, hist.a, histWeight * 0.45);
                }
            }
        }
    }

    outSrgb = clamp(outSrgb + (ign(gl_FragCoord.xy) - 0.5) / 255.0, 0.0, 1.0);
    fragColor = vec4(outSrgb, alpha);
}
