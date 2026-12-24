#version 330


const float FIELD_NOISE = 0.3;
const float TEXEL_JITTER = 0.12;
const float NOISE_SCALE = 3.1;

uint afterglowHash(ivec3 c, uint seed) {
    uint h = uint(c.x) * 0x8DA6B343u + uint(c.y) * 0xD8163841u + uint(c.z) * 0xCB1AB31Fu + seed * 0x9E3779B9u;
    h ^= h >> 16;
    h *= 0x7FEB352Du;
    h ^= h >> 15;
    h *= 0x846CA68Bu;
    h ^= h >> 16;
    return h;
}

float afterglowRandom(ivec3 c, uint seed) {
    return float(afterglowHash(c, seed) >> 8) / 16777215.0;
}

float afterglowNoise(vec3 p, uint seed) {
    vec3 i = floor(p);
    vec3 f = p - i;
    vec3 u = f * f * (3.0 - 2.0 * f);
    ivec3 c = ivec3(i);
    float x00 = mix(afterglowRandom(c, seed), afterglowRandom(c + ivec3(1, 0, 0), seed), u.x);
    float x10 = mix(afterglowRandom(c + ivec3(0, 1, 0), seed), afterglowRandom(c + ivec3(1, 1, 0), seed), u.x);
    float x01 = mix(afterglowRandom(c + ivec3(0, 0, 1), seed), afterglowRandom(c + ivec3(1, 0, 1), seed), u.x);
    float x11 = mix(afterglowRandom(c + ivec3(0, 1, 1), seed), afterglowRandom(c + ivec3(1, 1, 1), seed), u.x);
    return mix(mix(x00, x10, u.y), mix(x01, x11, u.y), u.z);
}

vec3 afterglowBody(vec3 local, float yaw, float flip) {
    float cy = cos(yaw), sy = sin(yaw);
    vec3 p = vec3(local.x * cy - local.z * sy, local.y, local.x * sy + local.z * cy);
    float cf = cos(flip), sf = sin(flip);
    return vec3(p.x * cf + p.y * sf, -p.x * sf + p.y * cf, p.z);
}

float afterglowField(vec3 body, float bottom, float height, uint seed) {
    float h = clamp((body.y - bottom) / max(height, 0.1), 0.0, 1.0);
    float n = afterglowNoise(body * NOISE_SCALE, seed);
    return clamp((1.0 - h) * (1.0 - FIELD_NOISE) + n * FIELD_NOISE, 0.0, 1.0);
}

uint afterglowInt(float value) {
    return uint(round(value));
}

vec3 afterglowColor(float rgb) {
    uint c = afterglowInt(rgb);
    return vec3(float((c >> 16) & 255u), float((c >> 8) & 255u), float(c & 255u)) / 255.0;
}
