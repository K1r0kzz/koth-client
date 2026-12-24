#version 330


#define MAX_BODIES 32
#define PARTS 6

#define CAPSULE 0
#define ELLIPSOID 1

#define SKIN 0
#define ARMOUR 1
#define FABRIC 2

layout(std140) uniform KothXRay {
    mat4 XRayViewProj;
    mat4 XRayInverse;
    vec4 XRayScreen;
    vec4 XRayLook;
    vec4 XRayFirst;
    vec4 XRaySecond;
    vec4 XRayAccent;
    vec4 XRayBodies[MAX_BODIES * 2];
    mat4 XRayParts[MAX_BODIES * PARTS];
    vec4 XRayEyes[MAX_BODIES * PARTS];
};

const float BONE_DENSITY = 6.0;
const float FILM_LAYER = 0.55;
const float FABRIC_LAYER = 0.3;
const float ARMOUR_LAYER = 0.85;


uniform sampler2D SceneDepthSampler;
uniform sampler2D TerrainDepthSampler;
uniform sampler2D BodyDepthSampler;
#ifndef DEPTH
uniform sampler2D BodySampler;
#endif

float xrayDistance(sampler2D depthSampler, ivec2 px) {
    float depth = texelFetch(depthSampler, px, 0).r;
    if (depth >= 1.0) {
        return 1.0e6;
    }
    vec2 ndc = (vec2(px) + 0.5) / XRayScreen.xy * 2.0 - 1.0;
    vec4 p = XRayInverse * vec4(ndc, depth * 2.0 - 1.0, 1.0);
    return length(p.xyz / p.w);
}

float xrayLimit(ivec2 px) {
    float scene = xrayDistance(SceneDepthSampler, px);
    if (texelFetch(BodyDepthSampler, px, 0).r >= 1.0) {
        return scene;
    }
    return XRayAccent.w > 0.5 ? max(scene, xrayDistance(TerrainDepthSampler, px)) : 1.0e6;
}

#ifndef DEPTH
float xrayBehind(ivec2 px, int body) {
    int front = int(texelFetch(BodySampler, px, 0).r * 255.0 + 0.5) - 1;
    return front >= 0 && front != body ? 0.3 : 1.0;
}
#endif

float xrayTolerance(float away) {
    return 0.035 + away * 0.0025;
}


float xrayHeight(int body, vec3 world) {
    vec4 b = XRayBodies[body * 2];
    return (world.y - b.y) / b.w;
}

vec2 xrayScan(int body, float h) {
    if (XRayFirst.w < 0.5) {
        return vec2(0.0);
    }
    const float PERIOD = 3.8, SWEEP = 1.15;
    float t = mod(XRayScreen.z + XRayBodies[body * 2 + 1].z, PERIOD);
    if (t > SWEEP) {
        return vec2(0.0);
    }
    float at = 1.08 - 1.16 * (t / SWEEP);
    float d = h - at;
    float line = exp(-d * d / (0.011 * 0.011));
    float after = d > 0.0 ? exp(-d / 0.1) * 0.3 : 0.0;
    return vec2(line, after) * smoothstep(0.0, 0.1, t) * (1.0 - smoothstep(SWEEP - 0.12, SWEEP, t));
}

vec2 xrayAppear(int body, float h) {
    float appear = XRayBodies[body * 2 + 1].y;
    if (appear >= 1.0) {
        return vec2(1.0, 0.0);
    }
    float edge = 1.12 - 1.3 * appear;
    float d = h - edge;
    return vec2(smoothstep(-0.04, 0.04, d), exp(-d * d / (0.02 * 0.02)) * step(0.001, appear));
}


vec2 xraySphere(vec3 o, vec3 d, vec3 c, float r) {
    vec3 oc = o - c;
    float a = dot(d, d);
    float b = dot(oc, d);
    float k = dot(oc, oc) - r * r;
    float disc = b * b - a * k;
    if (disc <= 0.0 || a <= 0.0) {
        return vec2(1.0, 0.0);
    }
    float q = sqrt(disc);
    return vec2(-b - q, -b + q) / a;
}

vec2 xrayCapsule(vec3 o, vec3 d, vec3 pa, vec3 pb, float r) {
    vec2 t = vec2(1.0e20, -1.0e20);
    vec2 s = xraySphere(o, d, pa, r);
    if (s.y > s.x) {
        t = vec2(min(t.x, s.x), max(t.y, s.y));
    }
    s = xraySphere(o, d, pb, r);
    if (s.y > s.x) {
        t = vec2(min(t.x, s.x), max(t.y, s.y));
    }
    vec3 ba = pb - pa;
    float len = length(ba);
    if (len > 1.0e-5) {
        vec3 u = ba / len;
        vec3 oc = o - pa;
        float hd = dot(d, u), h0 = dot(oc, u);
        vec3 pd = d - u * hd, po = oc - u * h0;
        float a = dot(pd, pd), b = dot(po, pd), k = dot(po, po) - r * r;
        float disc = b * b - a * k;
        if (a > 1.0e-10 && disc > 0.0) {
            float q = sqrt(disc);
            vec2 c = vec2(-b - q, -b + q) / a;
            vec2 e = abs(hd) > 1.0e-10 ? vec2(-h0, len - h0) / hd : (h0 >= 0.0 && h0 <= len ? vec2(-1.0e20, 1.0e20) : vec2(1.0, 0.0));
            vec2 k2 = vec2(max(c.x, min(e.x, e.y)), min(c.y, max(e.x, e.y)));
            if (k2.y > k2.x) {
                t = vec2(min(t.x, k2.x), max(t.y, k2.y));
            }
        }
    }
    return t;
}

mat3 xrayRotation(vec4 q) {
    float x = q.x, y = q.y, z = q.z, w = q.w;
    return mat3(
        1.0 - 2.0 * (y * y + z * z), 2.0 * (x * y + z * w), 2.0 * (x * z - y * w),
        2.0 * (x * y - z * w), 1.0 - 2.0 * (x * x + z * z), 2.0 * (y * z + x * w),
        2.0 * (x * z + y * w), 2.0 * (y * z - x * w), 1.0 - 2.0 * (x * x + y * y));
}

vec2 xrayEllipsoid(vec3 o, vec3 d, vec3 c, vec3 r, mat3 m) {
    vec3 lo = ((o - c) * m) / r;
    vec3 ld = (d * m) / r;
    return xraySphere(lo, ld, vec3(0.0), 1.0);
}

vec2 xraySplit(vec2 t, float limit, float away) {
    float a = max(t.x, 0.0), b = t.y;
    if (b <= a) {
        return vec2(0.0);
    }
    return vec2(max(0.0, min(b, limit) - a), max(0.0, b - max(a, limit))) * away;
}

vec3 xrayVivid(vec3 c) {
    float luma = dot(c, vec3(0.299, 0.587, 0.114));
    return clamp(mix(vec3(luma), c, 1.55), 0.0, 1.0);
}
