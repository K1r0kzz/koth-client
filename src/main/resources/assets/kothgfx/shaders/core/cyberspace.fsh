#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <kothgfx:cyberspace.glsl>
#moj_import <kothgfx:cyberspace_common.glsl>


uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;
#ifdef MASKED
uniform sampler2D HandMaskSampler;
#endif

out vec4 fragColor;

const float TILES = 4.0;
const float DATA_SPEED = 2.2;
const float SCAN_REACH = 72.0;


vec3 scenePoint(ivec2 px) {
    float depth = texelFetch(DepthSampler, px, 0).r;
    vec2 ndc = (vec2(px) + 0.5) / CyScreen.xy * 2.0 - 1.0;
    vec4 p = CyInverse * vec4(ndc, depth * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

vec3 viewRay(vec2 frag) {
    vec2 ndc = frag / CyScreen.xy * 2.0 - 1.0;
    vec4 p = CyInverse * vec4(ndc, 1.0, 1.0);
    return normalize(p.xyz / p.w);
}

vec2 segment(vec2 p, vec2 a, vec2 b) {
    vec2 pa = p - a;
    vec2 ba = b - a;
    float h = clamp(dot(pa, ba) / dot(ba, ba), 0.0, 1.0);
    return vec2(length(pa - ba * h), h);
}

float worldNoise(ivec3 block, vec3 inBlock, float time) {
    ivec3 cell = block >> 3;
    vec3 f = (vec3(block & 7) + inBlock) / 8.0;
    f = f * f * (3.0 - 2.0 * f);
    float slice = floor(time);
    float k = fract(time);
    k = k * k * (3.0 - 2.0 * k);
    float result = 0.0;
    for (int s = 0; s < 2; s++) {
        uvec3 z = uvec3(uint(int(slice) + s) * 2654435761u, 0u, uint(int(slice) + s) * 2246822519u);
        float c000 = hashf(uvec3(cell + ivec3(0, 0, 0)) ^ z);
        float c100 = hashf(uvec3(cell + ivec3(1, 0, 0)) ^ z);
        float c010 = hashf(uvec3(cell + ivec3(0, 1, 0)) ^ z);
        float c110 = hashf(uvec3(cell + ivec3(1, 1, 0)) ^ z);
        float c001 = hashf(uvec3(cell + ivec3(0, 0, 1)) ^ z);
        float c101 = hashf(uvec3(cell + ivec3(1, 0, 1)) ^ z);
        float c011 = hashf(uvec3(cell + ivec3(0, 1, 1)) ^ z);
        float c111 = hashf(uvec3(cell + ivec3(1, 1, 1)) ^ z);
        float v = mix(mix(mix(c000, c100, f.x), mix(c010, c110, f.x), f.y), mix(mix(c001, c101, f.x), mix(c011, c111, f.x), f.y), f.z);
        result += v * (s == 0 ? 1.0 - k : k);
    }
    return result;
}


vec2 portAt(int side) {
    return side == 0 ? vec2(0.0, 0.5) : side == 1 ? vec2(1.0, 0.5) : side == 2 ? vec2(0.5, 0.0) : vec2(0.5, 1.0);
}

vec2 toLeft(vec2 f, int side) {
    return side == 0 ? f : side == 1 ? 1.0 - f : side == 2 ? vec2(f.y, 1.0 - f.x) : vec2(1.0 - f.y, f.x);
}

uint portHash(int axis, int plane, ivec2 at) {
    ivec3 w = axis == 0 ? ivec3(plane, at.y, at.x) : axis == 1 ? ivec3(at.x, plane, at.y) : ivec3(at.x, at.y, plane);
    return hashu(uvec3(w) + uvec3(0x68E31DA4u, 0xB5297A4Du, 0x1B56C4E9u));
}

vec4 circuit(vec2 f, int axis, int plane, ivec2 tile, float tfw) {
    ivec2 o = tile * 4;
    uint h0 = portHash(axis, plane, o + ivec2(0, 2));
    uint h1 = portHash(axis, plane, o + ivec2(4, 2));
    uint h2 = portHash(axis, plane, o + ivec2(2, 0));
    uint h3 = portHash(axis, plane, o + ivec2(2, 4));
    bool on0 = (h0 & 3u) == 0u || (h0 & 3u) == 1u;
    bool on1 = (h1 & 3u) == 0u || (h1 & 3u) == 1u;
    bool on2 = (h2 & 3u) == 0u || (h2 & 3u) == 1u;
    bool on3 = (h3 & 3u) == 0u || (h3 & 3u) == 1u;
    int count = int(on0) + int(on1) + int(on2) + int(on3);
    if (count == 0) {
        return vec4(1.0e3, 0.0, 0.0, 0.0);
    }
    bool corner = count == 2 && !(on0 && on1) && !(on2 && on3);
    float nearest = 1.0e3;
    float g = 0.0;
    for (int side = 0; side < 4; side++) {
        uint h = side == 0 ? h0 : side == 1 ? h1 : side == 2 ? h2 : h3;
        bool on = side == 0 ? on0 : side == 1 ? on1 : side == 2 ? on2 : on3;
        if (!on) {
            continue;
        }
        vec2 p = toLeft(f, side);
        vec2 s;
        if (corner) {
            int other = 0;
            for (int k = 0; k < 4; k++) {
                bool o2 = k == 0 ? on0 : k == 1 ? on1 : k == 2 ? on2 : on3;
                if (o2 && k != side) {
                    other = k;
                }
            }
            if (toLeft(portAt(other), side).y < 0.5) {
                p.y = 1.0 - p.y;
            }
            const float c = 0.3;
            const float l1 = 0.5 - c;
            const float l2 = c * 0.70710678;
            vec2 a = segment(p, vec2(0.0, 0.5), vec2(l1, 0.5));
            vec2 b = segment(p, vec2(l1, 0.5), vec2(0.5 - c * 0.5, 0.5 + c * 0.5));
            s = a.x < b.x ? vec2(a.x, a.y * l1 / (l1 + l2)) : vec2(b.x, (l1 + b.y * l2) / (l1 + l2));
        } else {
            s = segment(p, vec2(0.0, 0.5), vec2(count == 1 ? 0.36 : 0.5, 0.5));
        }
        if (s.x < nearest) {
            nearest = s.x;
            bool bit = ((h >> 1u) & 1u) == 1u;
            bool leaving = side == 1 || side == 3 ? bit : !bit;
            g = leaving ? -s.y : s.y;
        }
    }
    float pad = 0.0;
    float r = length(f - 0.5);
    if (count == 1) {
        pad = line(abs(r - 0.14), 0.035, tfw);
    } else if (count >= 3) {
        pad = clamp((0.1 - r) / tfw + 0.5, 0.0, 1.0);
    }
    return vec4(nearest, g, pad, 1.0);
}


vec3 digitalSky(vec3 ray, float pixelAngle) {
    vec3 color = skyBase(ray);
    float h = ray.y;
    float time = CyCamFract.w;
    float glow = CyScreen.w;
    if (h < 0.0) {
        float camY = float(CyCamFloor.y) + CyCamFract.y;
        float floorY = min(-64.0, camY - 64.0);
        float t = (floorY - camY) / h;
        vec2 hit = ray.xz * t;
        vec2 grid = (vec2(CyCamFloor.xz & 63) + CyCamFract.xz + hit) / 8.0;
        float fw = t * pixelAngle / max(-h, 0.02) / 8.0;
        vec2 d = abs(fract(grid + 0.5) - 0.5);
        float lines = max(line(d.x, 0.01, fw), line(d.y, 0.01, fw));
        float fade = exp(-t / 700.0) * (1.0 - smoothstep(0.05, 0.3, fw));
        color = lightOn(color, CyFirst.rgb, lines * fade * (0.35 + 0.35 * glow));
    } else {
        vec3 a = abs(ray);
        vec2 face;
        uint side;
        if (a.x >= a.y && a.x >= a.z) {
            face = ray.yz / a.x;
            side = ray.x > 0.0 ? 0u : 1u;
        } else if (a.y >= a.z) {
            face = ray.xz / a.y;
            side = ray.y > 0.0 ? 2u : 3u;
        } else {
            face = ray.xy / a.z;
            side = ray.z > 0.0 ? 4u : 5u;
        }
        const float CELLS = 48.0;
        vec2 g = face * CELLS;
        vec2 c = floor(g);
        vec2 f = g - c - 0.5;
        uint hs = hashu(uvec3(uvec2(ivec2(c) + 4096), side));
        float stars = 0.0;
        if ((hs & 255u) < 9u) {
            vec2 offset = (vec2(float((hs >> 8u) & 255u), float((hs >> 16u) & 255u)) / 255.0 - 0.5) * 0.5;
            float size = 0.03 + 0.045 * float(hs >> 24u) / 255.0;
            float cpp = CELLS * pixelAngle * 1.3;
            vec2 q = abs(f - offset);
            float square = line(max(q.x, q.y), size, cpp);
            float twinkle = 0.55 + 0.45 * sin(time * (1.0 + float(hs & 7u) * 0.35) + float(hs >> 20u));
            stars = square * twinkle * smoothstep(0.0, 0.12, h);
        }
        color = lightOn(color, mix(CyFirst.rgb, vec3(1.0), 0.45), stars * 0.8);
        float azimuth = atan(ray.z, ray.x) / 6.2831853 * 24.0 + time * 0.01;
        float elevation = asin(clamp(h, 0.0, 1.0)) / 1.5707963 * 9.0;
        float fwAz = pixelAngle / 6.2831853 * 24.0 / max(sqrt(1.0 - h * h), 0.05);
        float fwEl = pixelAngle / 1.5707963 * 9.0;
        float dome = max(line(abs(fract(azimuth + 0.5) - 0.5), 0.01, fwAz) * (1.0 - smoothstep(0.35, 0.9, h)),
            line(abs(fract(elevation + 0.5) - 0.5), 0.01, fwEl));
        color = lightOn(color, CySecond.rgb, dome * 0.05 * (1.0 - smoothstep(0.5, 1.0, h)));
    }
    if (CySun.w > 0.5) {
        vec3 sun = CySun.xyz;
        float cosA = dot(ray, sun);
        float angle = acos(clamp(cosA, -1.0, 1.0));
        float above = smoothstep(-0.03, 0.02, h);
        float ring = line(abs(angle - 0.07), 0.0035, pixelAngle);
        vec3 side = normalize(cross(sun, abs(sun.y) > 0.99 ? vec3(1.0, 0.0, 0.0) : vec3(0.0, 1.0, 0.0)));
        vec3 up = cross(side, sun);
        vec2 local = vec2(dot(ray, side), dot(ray, up));
        float star = 0.0;
        if (cosA > 0.0) {
            vec2 l = abs(local);
            float spikeX = l.y - 0.0045 * pow(max(1.0 - l.x / 0.052, 0.0), 2.2);
            float spikeY = l.x - 0.0045 * pow(max(1.0 - l.y / 0.052, 0.0), 2.2);
            star = clamp(-min(spikeX, spikeY) / pixelAngle + 0.5, 0.0, 1.0);
        }
        float halo = exp(-angle * 14.0) * 0.3 * glow;
        color = lightOn(color, mix(CyFirst.rgb, vec3(1.0), 0.4), (ring + star * 0.9 + halo) * above);
        vec3 moon = CyMoon.xyz;
        float moonAngle = acos(clamp(dot(ray, moon), -1.0, 1.0));
        float moonRing = line(abs(moonAngle - 0.04), 0.0025, pixelAngle) + line(moonAngle, 0.012, pixelAngle) * 0.35;
        color = lightOn(color, mix(CySecond.rgb, vec3(1.0), 0.3), (moonRing * 0.8 + exp(-moonAngle * 22.0) * 0.15 * glow) * smoothstep(-0.03, 0.02, h));
    }
    return color;
}


float shell(vec3 ray, vec3 c, float r, float sceneDist, float pixelAngle) {
    float grown = smoothstep(4.0, 14.0, r);
    float b = dot(ray, c);
    float cc = dot(c, c) - r * r;
    float disc = b * b - cc;
    if (disc < 0.0 || r <= 0.0) {
        return 0.0;
    }
    float s = sqrt(disc);
    float t = cc < 0.0 ? b + s : b - s;
    if (t <= 0.0 || t > sceneDist) {
        return 0.0;
    }
    vec3 n = normalize(ray * t - c);
    float facing = clamp(abs(dot(n, ray)), 0.0, 1.0);
    const float lines = 36.0;
    float lon = atan(n.z, n.x) / 6.2831853 * lines;
    float lat = asin(clamp(n.y, -1.0, 1.0)) / 3.1415927 * lines * 0.5;
    float stretch = t * pixelAngle / max(facing, 0.08) / r;
    float fwLon = stretch / 6.2831853 * lines / max(sqrt(1.0 - n.y * n.y), 0.05);
    float fwLat = stretch / 3.1415927 * lines * 0.5;
    float wire = max(line(abs(fract(lon + 0.5) - 0.5), 0.014, fwLon) * (1.0 - smoothstep(0.85, 0.97, abs(n.y))),
        line(abs(fract(lat + 0.5) - 0.5), 0.014, fwLat));
    float sheen = pow(1.0 - facing, 5.0);
    return wire * grown * (0.35 + 0.65 * (1.0 - facing)) + sheen * 0.8;
}


ivec2 glitched(ivec2 px, float strength) {
    float seed = CyLook.w;
    float row = floor(float(px.y) / 14.0);
    float r = hashf(uvec3(uint(row), uint(seed), 7u));
    ivec2 at = px;
    if (r < 0.35 * strength) {
        float shift = (hashf(uvec3(uint(row), uint(seed), 11u)) - 0.5) * 90.0 * strength;
        at.x += int(shift);
    }
    vec2 block = floor(vec2(px) / vec2(48.0, 24.0));
    float b = hashf(uvec3(uvec2(block), uint(seed) + 101u));
    if (b < 0.1 * strength) {
        at = ivec2(floor(vec2(at) / 8.0) * 8.0);
    }
    return clamp(at, ivec2(0), ivec2(CyScreen.xy) - 1);
}


void main() {
    ivec2 size = ivec2(CyScreen.xy);
    ivec2 px = ivec2(gl_FragCoord.xy);
    vec3 original = texelFetch(SceneSampler, px, 0).rgb;
#ifdef MASKED
    if (CyCamFloor.w == 1 && texelFetch(HandMaskSampler, px, 0).r > 0.5) {
        fragColor = vec4(original, 1.0);
        return;
    }
#endif
    float glitch = CyLook.z;
    ivec2 src = glitch > 0.001 ? glitched(px, glitch) : px;
    vec3 scene = texelFetch(SceneSampler, src, 0).rgb;
    float depth = texelFetch(DepthSampler, src, 0).r;
    vec3 ray = viewRay(vec2(src) + 0.5);
    float pixelAngle = 2.0 / (CyScreen.z * CyScreen.y);
    float time = CyCamFract.w;
    float glow = CyScreen.w;
    float reality = CyFirst.w;
    vec3 deep = deepColor();

    vec3 color;
    float digital;
    float fronts = 0.0;
    float sceneDist = 1.0e9;
    if (depth >= 1.0) {
        color = mix(scene, digitalSky(ray, pixelAngle), CyAccent.w);
        color = mix(color, scene, reality * 0.35);
        digital = CyFront2.y;
    } else {
        ivec2 edge = size - 1;
        vec3 p = scenePoint(src);
        vec3 right = scenePoint(min(src + ivec2(1, 0), edge));
        vec3 left = scenePoint(max(src - ivec2(1, 0), ivec2(0)));
        vec3 above = scenePoint(min(src + ivec2(0, 1), edge));
        vec3 below = scenePoint(max(src - ivec2(0, 1), ivec2(0)));
        vec3 dx = distance(right, p) < distance(p, left) ? right - p : p - left;
        vec3 dy = distance(above, p) < distance(p, below) ? above - p : p - below;
        vec3 n = normalize(cross(dx, dy));
        if (dot(n, p) > 0.0) {
            n = -n;
        }
        float dist = length(p);
        sceneDist = dist;
        float pixel = dist * pixelAngle;
        float facing = clamp(dot(n, -ray), 0.0, 1.0);

        float noise = 0.003 + dist * dist * 2.5e-6;
        float tolerance = max(0.35 * pixel, noise);
        float gapR = -dot(n, right - p);
        float gapL = -dot(n, left - p);
        float gapA = -dot(n, above - p);
        float gapB = -dot(n, below - p);
        float behind = max(max(gapR, gapL), max(gapA, gapB));
        float silhouette = smoothstep(tolerance, tolerance * 2.0, behind);
        float front = max(max(-gapR, -gapL), max(-gapA, -gapB));
        float clear = 1.0 - 0.8 * smoothstep(tolerance * 2.0, tolerance * 4.0, front);
        if (silhouette > 0.0) {
            ivec2 away = behind == gapR ? ivec2(3, 0) : behind == gapL ? ivec2(-3, 0) : behind == gapA ? ivec2(0, 3) : ivec2(0, -3);
            vec3 beyond = scenePoint(clamp(src + away, ivec2(0), edge));
            silhouette *= smoothstep(tolerance, tolerance * 3.0, abs(dot(n, beyond - p)));
        }

        vec3 an = abs(n);
        int axis = an.x > an.y ? (an.x > an.z ? 0 : 2) : (an.y > an.z ? 1 : 2);
        vec3 q = CyCamFract.xyz + p;
        float along = q[axis];
        float snapped = floor(along * 16.0 + 0.5) / 16.0;
        float off = abs(along - snapped);
        float sixteenth = step(0.94, an[axis]) * (1.0 - smoothstep(noise + 0.002, noise * 2.0 + 0.006, off));
        float block = max(sixteenth, CyTarget2.z > 0.5 ? step(0.9, an[axis]) : step(0.94, n.y));

        float wave = 0.0;
        float waveFront = 0.0;
        for (int i = 0; i < 4; i++) {
            vec4 s = CyScans[i];
            if (s.w < 0.0) {
                continue;
            }
            float x = s.w - distance(p, s.xyz);
            float fade = 1.0 - smoothstep(0.3, 1.0, s.w / SCAN_REACH);
            waveFront += exp(-x * x / 0.05) * fade;
            wave += (x > 0.0 ? exp(-x / 4.0) : 0.0) * fade;
        }
        float d0 = distance(p, CyFront.xyz);
        float inside = CyFront.w >= CyFront2.z ? 1.0
            : 1.0 - smoothstep(CyFront.w - 0.6, CyFront.w + 0.6, d0);
        float outside = CyFront2.x <= 0.0 ? 1.0
            : smoothstep(CyFront2.x - 0.6, CyFront2.x + 0.6, d0);
        digital = inside * outside;
        float toOuter = (d0 - CyFront.w) / 0.4;
        float toInner = (d0 - CyFront2.x) / 0.4;
        fronts = exp(-toOuter * toOuter) + exp(-toInner * toInner);

        float lum = luma(scene);
        float boost = 1.0 + 2.2 * wave;
        float reach = max(length(dx), length(dy));
        float speck = smoothstep(7.0, 10.0, reach / max(pixel, 1.0e-4)) * step(0.08, reach);
        vec3 surface;
        if (speck > 0.5) {
            surface = mix(voidColor() + deep * 0.035, scene, reality);
            silhouette = 0.0;
        } else if (block > 0.5) {
            vec2 uv;
            ivec2 base;
            vec2 du;
            vec2 dv;
            if (axis == 0) {
                uv = q.zy;
                base = CyCamFloor.zy;
                du = dx.zy;
                dv = dy.zy;
            } else if (axis == 1) {
                uv = q.xz;
                base = CyCamFloor.xz;
                du = dx.xz;
                dv = dy.xz;
            } else {
                uv = q.xy;
                base = CyCamFloor.xy;
                du = dx.xy;
                dv = dy.xy;
            }
            vec2 fw = max(abs(du) + abs(dv), vec2(1.0e-5));
            int plane = int(floor(along * 16.0 + 0.5)) + CyCamFloor[axis] * 16;
            if (sixteenth < 0.5 || abs(snapped * 2.0 - floor(snapped * 2.0 + 0.5)) < 0.01) {
                vec2 half2 = abs(fract(uv * 2.0 + 0.5) - 0.5) * 0.5 / fw;
                silhouette *= 1.0 - smoothstep(0.9, 1.5, min(half2.x, half2.y));
            }
            silhouette *= smoothstep(0.07, 0.12, behind) * (1.0 - smoothstep(0.045, 0.1, max(fw.x, fw.y)));
            vec3 inward = vec3(0.0);
            inward[axis] = n[axis] > 0.0 ? -0.01 : 0.01;
            ivec3 cell = CyCamFloor.xyz + ivec3(floor(q + inward));

            float shade = axis == 1 ? (n.y > 0.0 ? 1.0 : 0.45) : (axis == 0 ? 0.66 : 0.8);
            vec3 night = voidColor() + deep * (0.055 + 0.08 * pow(lum, 0.8)) * shade;
            vec3 day = voidColor() * mix(0.74, 1.0, shade) * (0.94 + 0.08 * pow(lum, 0.8));
            surface = mix(night, day, CyLook.x);
            surface = mix(surface, scene, reality);

            vec2 g = abs(fract(uv + 0.5) - 0.5);
            vec2 visible = 1.0 - smoothstep(0.07, 0.22, fw);
            float grid = max(line(g.x, 0.012, fw.x) * visible.x, line(g.y, 0.012, fw.y) * visible.y);
            vec2 haloFade = 1.0 - smoothstep(0.02, 0.09, fw);
            float halo = max(exp(-g.x / 0.045) * haloFade.x, exp(-g.y / 0.045) * haloFade.y) * 0.22 * glow;

            float selected = 0.0;
            if (CyTarget.w == 1 && all(equal(cell, CyTarget.xyz))) {
                float appear = smoothstep(0.0, 0.15, CyTarget2.y);
                selected = appear * (0.8 + 0.2 * sin(time * 5.0));
                vec2 inCell = fract(uv);
                float sweep = CyTarget2.x > 0.0 ? step(inCell.y, CyTarget2.x) : 0.0;
                surface = lightOn(surface, CyFirst.rgb, (0.05 + 0.2 * sweep) * appear);
            }

            float traceLight = 0.0;
            float padLight = 0.0;
            float pulseLight = 0.0;
            float circuitVisible = (1.0 - smoothstep(0.012, 0.03, max(fw.x, fw.y))) * CySecond.w * sixteenth;
            if (circuitVisible > 0.001) {
                vec2 t = uv * TILES;
                vec2 tileFloor = floor(t);
                ivec2 tile = ivec2(tileFloor) + base * int(TILES);
                float tfw = max(fw.x, fw.y) * TILES;
                vec4 c = circuit(t - tileFloor, axis, plane, tile, tfw);
                if (c.w > 0.0) {
                    float trace = line(c.x, 0.045, tfw);
                    traceLight = trace * circuitVisible;
                    padLight = c.z * circuitVisible;
                    if (CyLook.y < 0.5) {
                        float x = fract(c.y * 0.5 - time * DATA_SPEED * 0.5);
                        float pulse = smoothstep(0.7, 0.97, x) * (1.0 - smoothstep(0.97, 1.0, x));
                        if (pulse > 0.0) {
                            float burst = smoothstep(0.62, 0.86, worldNoise(cell, fract(q), time * 0.35));
                            pulseLight = pulse * max(burst, wave * 0.8) * line(c.x, 0.07, tfw) * circuitVisible;
                        }
                    }
                }
            }

            float lines = (grid * 0.62 + halo) * boost * clear;
            traceLight *= clear;
            padLight *= clear;
            pulseLight *= clear;
            vec3 lit = surface;
            lit = lightOn(lit, CySecond.rgb, traceLight * 0.3 * (1.0 + 1.8 * wave));
            lit = lightOn(lit, CyFirst.rgb, padLight * 0.42);
            lit = lightOn(lit, CyFirst.rgb, lines * (1.0 + selected * 1.4) * (1.0 - 0.45 * reality));
            lit = lightOn(lit, mix(CyFirst.rgb, vec3(1.0), 0.45), pulseLight * (0.75 + 0.55 * glow));
            surface = lit;
        } else {
            float rim = pow(1.0 - facing, 2.0);
            vec3 night = mix(deep * 0.15, mix(CyFirst.rgb, vec3(1.0), 0.15), pow(lum, 0.85)) * 0.78 + CyFirst.rgb * rim * 0.55 * (0.5 + glow);
            vec3 day = mix(CySecond.rgb * 0.55, mix(vec3(1.0), CyFirst.rgb, 0.2), pow(lum, 0.85)) - (vec3(1.0) - CyFirst.rgb) * rim * 0.3;
            vec3 holo = mix(night, day, CyLook.x);
            float yfw = abs(dx.y) + abs(dy.y) + 1.0e-5;
            float scan = line(abs(fract(q.y * 10.0 - time * 0.35) - 0.5) * 0.1, 0.012, yfw);
            holo = lightOn(holo, CyFirst.rgb, scan * 0.35 * (1.0 - smoothstep(0.01, 0.05, yfw)));
            surface = mix(holo, scene, max(reality, 0.22));
            silhouette *= smoothstep(0.035, 0.08, behind);
        }

        vec3 edgeLight = mix(CyFirst.rgb, vec3(1.0), 0.25);
        surface = lightOn(surface, edgeLight, silhouette * (0.45 + 0.3 * glow) * boost * (block > 0.5 ? 0.8 : 0.85));
        surface = lightOn(surface, mix(CyFirst.rgb, CyAccent.rgb, 0.3), waveFront * 0.5 + wave * 0.03);

        float fogFar = linear_fog_value(fog_cylindrical_distance(p), FogRenderDistanceStart, FogRenderDistanceEnd);
        float fogNear = linear_fog_value(fog_spherical_distance(p), FogEnvironmentalStart, FogEnvironmentalEnd);
        surface = mix(surface, skyBase(ray), fogFar);
        surface = mix(surface, mix(voidColor(), FogColor.rgb, 0.45), fogNear * FogColor.a);
        color = surface;
    }

    float shells = 0.0;
    for (int i = 0; i < 4; i++) {
        vec4 s = CyScans[i];
        if (s.w > 0.0) {
            shells += shell(ray, s.xyz, s.w, sceneDist, pixelAngle) * (1.0 - smoothstep(0.25, 1.0, s.w / SCAN_REACH)) * 0.22;
        }
    }
    float frontShells = 0.0;
    if (CyFront.w < CyFront2.z) {
        frontShells += shell(ray, CyFront.xyz, CyFront.w, sceneDist, pixelAngle);
    }
    if (CyFront2.x > 0.0) {
        frontShells += shell(ray, CyFront.xyz, CyFront2.x, sceneDist, pixelAngle);
    }
    color = lightOn(color, mix(CyFirst.rgb, CyAccent.rgb, 0.25), shells * (0.6 + 0.6 * glow));

    vec3 result = mix(scene, color, digital);
    result = lightOn(result, mix(CyFirst.rgb, vec3(1.0), 0.35), fronts * 0.9 + frontShells * 0.55);
    if (glitch > 0.001) {
        float band = hashf(uvec3(uint(gl_FragCoord.y / 3.0), uint(CyLook.w), 3u));
        result = mix(result, result.gbr * vec3(0.8, 0.9, 1.2), glitch * 0.25 * step(0.8, band));
        result += CyAccent.rgb * glitch * 0.08 * step(0.93, band);
    }
    float dither = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    result = max(result + (dither - 0.5) / 255.0, 0.0);
    fragColor = vec4(result, 1.0);
}
