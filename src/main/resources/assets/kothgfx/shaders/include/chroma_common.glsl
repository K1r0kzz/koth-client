#version 330


const float CHROMA_FEATHER = 4.0;

float chromaStrength(float radius, float d) {
    return clamp((radius - d) / CHROMA_FEATHER + 0.5, 0.0, 1.0);
}

float chromaHashf(ivec3 cell) {
    uint h = uint(cell.x) * 0x8da6b343u ^ uint(cell.y) * 0xd8163841u ^ uint(cell.z) * 0xcb1ab31fu;
    h = (h ^ (h >> 16u)) * 0x7feb352du;
    h = (h ^ (h >> 15u)) * 0x846ca68bu;
    h ^= h >> 16u;
    return float(h & 0xFFFFu) / 65535.0;
}

float chromaNoise(ivec3 block, vec3 inBlock, int k, int seed) {
    ivec3 cell;
    vec3 f;
    if (k >= 0) {
        cell = block >> k;
        f = (vec3(block & ((1 << k) - 1)) + inBlock) / float(1 << k);
    } else {
        int m = 1 << (-k);
        vec3 s = inBlock * float(m);
        ivec3 sub = clamp(ivec3(floor(s)), ivec3(0), ivec3(m - 1));
        cell = block * m + sub;
        f = s - vec3(sub);
    }
    f = f * f * (3.0 - 2.0 * f);
    cell += ivec3(seed * 7919, seed * 104729, seed * 12979);
    float c000 = chromaHashf(cell);
    float c100 = chromaHashf(cell + ivec3(1, 0, 0));
    float c010 = chromaHashf(cell + ivec3(0, 1, 0));
    float c110 = chromaHashf(cell + ivec3(1, 1, 0));
    float c001 = chromaHashf(cell + ivec3(0, 0, 1));
    float c101 = chromaHashf(cell + ivec3(1, 0, 1));
    float c011 = chromaHashf(cell + ivec3(0, 1, 1));
    float c111 = chromaHashf(cell + ivec3(1, 1, 1));
    return mix(mix(mix(c000, c100, f.x), mix(c010, c110, f.x), f.y), mix(mix(c001, c101, f.x), mix(c011, c111, f.x), f.y), f.z);
}

float chromaWatercolour(ivec3 block, vec3 inBlock, float footprint) {
    float n = 0.36 * chromaNoise(block, inBlock, 3, 1);
    n += 0.32 * chromaNoise(block, inBlock, 1, 2);
    float frills = smoothstep(0.12, 0.35, footprint);
    n += 0.2 * (frills < 1.0 ? mix(chromaNoise(block, inBlock, -1, 3), 0.5, frills) : 0.5);
    float fringe = smoothstep(0.03, 0.09, footprint);
    n += 0.12 * (fringe < 1.0 ? mix(chromaNoise(block, inBlock, -3, 4), 0.5, fringe) : 0.5);
    return clamp(0.5 + (n - 0.5) * 1.7, 0.0, 1.0);
}

float chromaBand(float dy) {
    return dy > 0.0 ? 1.0 - smoothstep(9.0, 18.0, dy) : 1.0 - smoothstep(4.0, 10.0, -dy);
}

float chromaLuma(vec3 c) {
    return dot(c, vec3(0.299, 0.587, 0.114));
}

vec3 chromaSaturate(vec3 c, float amount) {
    return clamp(mix(vec3(chromaLuma(c)), c, amount), 0.0, 1.0);
}

vec3 chromaTone(vec3 c, vec3 shadow, vec3 mid, vec3 light) {
    float l = clamp(chromaLuma(c), 0.0, 1.0);
    float k = mix(l, l * l * (3.0 - 2.0 * l), 0.3);
    vec3 tone = k < 0.5 ? mix(shadow, mid, k * 2.0) : mix(mid, light, k * 2.0 - 1.0);
    float dark = 1.0 - smoothstep(0.04, 0.32, l);
    return mix(tone, tone * (l / max(chromaLuma(tone), 0.001)), dark);
}

float chromaEdge(float paint, float noise) {
    return paint + (noise - 0.5) * 1.1 * min(4.0 * paint * (1.0 - paint) + 0.1, 1.0);
}

vec3 chromaPaint(vec3 scene, vec3 grey, float t, float aa, float wet) {
    float c = smoothstep(0.5 - aa, 0.5 + aa, t);
    float rim = c * (1.0 - smoothstep(0.5, 0.5 + max(0.07, 3.0 * aa), t));
    float bleed = (1.0 - c) * smoothstep(0.26, 0.5, t);
    vec3 colour = chromaSaturate(scene, 1.0 + 0.55 * rim + 0.22 * wet) * (1.0 - 0.2 * rim) + 0.03 * wet;
    return mix(grey, colour, clamp(c + 0.18 * bleed, 0.0, 1.0));
}
