#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <kothgfx:area_highlight.glsl>


uniform sampler2D DepthSampler;
uniform sampler2D SceneSampler;
uniform sampler2D NearestA;
uniform sampler2D PiecesA;
uniform sampler2D NearestB;
uniform sampler2D PiecesB;
#ifdef MASKED
uniform sampler2D HandMaskSampler;
#endif

out vec4 fragColor;

const float FAR = 1.0e4;

int byteOf(float v) {
    return int(v * 255.0 + 0.5);
}

int u16(float high, float low) {
    return byteOf(high) * 256 + byteOf(low);
}

vec2 stepOf(int code) {
    return code == 0 ? vec2(1.0, 0.0) : code == 1 ? vec2(0.0, 1.0) : code == 2 ? vec2(-1.0, 0.0) : vec2(0.0, -1.0);
}

float cross2(vec2 a, vec2 b) {
    return a.x * b.y - a.y * b.x;
}

float pieceDistance(sampler2D pieces, int id, vec2 p) {
    ivec2 at = ivec2((id * 2) % 256, (id * 2) / 256);
    vec4 t0 = texelFetch(pieces, at, 0);
    vec4 t1 = texelFetch(pieces, at + ivec2(1, 0), 0);
    vec2 a = vec2(float(u16(t0.r, t0.g)), float(u16(t0.b, t0.a))) / 8.0;
    int third = u16(t1.r, t1.g);
    if (third < 32768) {
        vec2 b = vec2(float(third), float(u16(t1.b, t1.a))) / 8.0;
        vec2 d = b - a;
        float len = length(d);
        vec2 dir = d / max(len, 1.0e-4);
        float t = clamp(dot(p - a, dir), 0.0, len);
        float dist = length(p - (a + dir * t));
        return cross2(dir, p - a) > 0.0 ? -dist : dist;
    }
    float r = float(third - 32768) / 8.0;
    int code = byteOf(t1.b);
    vec2 u = stepOf(code & 3);
    vec2 w = stepOf((code >> 2) & 3);
    bool convex = (code & 16) != 0;
    vec2 q = p - a;
    if (dot(q, u) >= 0.0 && dot(q, -w) >= 0.0) {
        float dist = length(q) - r;
        return convex ? dist : -dist;
    }
    vec2 start = a - r * w;
    vec2 end = a + r * u;
    float d1 = length(p - start);
    float d2 = length(p - end);
    float side = d1 <= d2 ? cross2(u, p - start) : cross2(w, p - end);
    float dist = min(d1, d2);
    return side > 0.0 ? -dist : dist;
}

float shapeDistance(sampler2D nearest, sampler2D pieces, vec4 grid, vec4 extent, vec2 xz) {
    vec2 p = xz - grid.xy;
    vec2 outside = max(max(-p, p - extent.zw), 0.0);
    if (outside.x > 0.0 || outside.y > 0.0) {
        return length(outside) + AreaShapes.z;
    }
    vec2 g = p / grid.z - 0.5;
    ivec2 base = ivec2(floor(g));
    ivec2 last = ivec2(extent.xy) - 1;
    float best = FAR;
    int previous = -1;
    for (int k = 0; k < 4; k++) {
        ivec2 c = clamp(base + ivec2(k & 1, k >> 1), ivec2(0), last);
        vec4 texel = texelFetch(nearest, c, 0);
        int id = u16(texel.r, texel.g);
        if (id == 65535 || id == previous) {
            continue;
        }
        previous = id;
        float d = pieceDistance(pieces, id, p);
        if (abs(d) < abs(best)) {
            best = d;
        }
    }
    return best;
}

float areaDistance(vec2 xz) {
    bool hasA = AreaGridA.w > 0.5;
    bool hasB = AreaGridB.w > 0.5;
    float m = AreaScreen.w;
    if (!hasB && m <= 0.0) {
        return hasA ? shapeDistance(NearestA, PiecesA, AreaGridA, AreaExtentA, xz) : FAR;
    }
    if (!hasA && !hasB) {
        return FAR;
    }
    if (hasA && hasB) {
        float a = shapeDistance(NearestA, PiecesA, AreaGridA, AreaExtentA, xz);
        float b = shapeDistance(NearestB, PiecesB, AreaGridB, AreaExtentB, xz);
        return mix(a, b, m);
    }
    if (hasB) {
        return shapeDistance(NearestB, PiecesB, AreaGridB, AreaExtentB, xz) + (1.0 - m) * AreaShapes.y;
    }
    return shapeDistance(NearestA, PiecesA, AreaGridA, AreaExtentA, xz) + m * AreaShapes.x;
}

vec3 recolor(vec3 base) {
    float l = dot(base, vec3(0.299, 0.587, 0.114));
    vec3 tone = mix(AreaSecond.rgb, mix(AreaFirst.rgb, vec3(1.0), 0.25), smoothstep(0.3, 0.9, l));
    float toneLight = dot(tone, vec3(0.299, 0.587, 0.114));
    return min(tone * (l * 1.12 + 0.02) / max(toneLight, 1.0e-3), vec3(1.0));
}

vec4 paint(float d, float px, float strength, float glowFactor, float up, vec3 base) {
    float aa = max(px, 1.0e-4);
    float inside = clamp(0.5 - d / aa, 0.0, 1.0);
    float depthIn = max(-d, 0.0);

    float fill = AreaLook.x * exp(-depthIn / 2.8) * inside;
    float band = exp(-depthIn / 1.1) * inside * up;
    float halfWidth = max(AreaLook.z, aa * 1.25);
    float core = clamp(0.5 + (halfWidth - abs(d)) / aa, 0.0, 1.0);
    float stroke = clamp(0.5 + (halfWidth + 1.3 * aa - abs(d)) / aa, 0.0, 1.0);
    float away = max(d, 0.0);
    float glow = AreaLook.y * glowFactor * (0.6 * exp(-away / 0.7) + 0.4 * exp(-away / 3.0)) * (1.0 - inside) * up;

    bool world = base.r >= 0.0;
    vec3 light = world ? mix(AreaFirst.rgb, vec3(1.0), 0.45) : mix(AreaFirst.rgb, AreaSecond.rgb, 0.35);
    vec3 deep = AreaSecond.rgb * 0.82;
    vec3 halo = mix(AreaSecond.rgb, AreaAccent.rgb, 0.3);
    vec4 c;
    if (world) {
        float f = min(fill * 2.2, 0.92);
        c = vec4(recolor(base) * f, f);
    } else {
        c = vec4(AreaSecond.rgb * fill * up, fill * up);
    }
    c.rgb += mix(AreaFirst.rgb, vec3(1.0), 0.2) * band * (0.1 + 0.25 * AreaLook.x);
    c += vec4(halo * glow, glow * 0.45);
    float side = mix(0.45, 1.0, up);
    float edge = stroke * 0.8 * side;
    c = vec4(deep * edge, edge) + c * (1.0 - edge);
    core *= side;
    c = vec4(light * core, core) + c * (1.0 - core);
    return c * strength;
}

vec3 scenePoint(ivec2 at) {
    vec2 ndc = (vec2(at) + 0.5) / AreaScreen.xy * 2.0 - 1.0;
    float depth = texelFetch(DepthSampler, at, 0).r;
    vec4 h = AreaInverse * vec4(ndc, depth * 2.0 - 1.0, 1.0);
    return h.xyz / h.w;
}

float upFacing(vec3 p) {
    ivec2 at = ivec2(gl_FragCoord.xy);
    vec3 right = scenePoint(at + ivec2(1, 0)) - p;
    vec3 left = p - scenePoint(at - ivec2(1, 0));
    vec3 top = scenePoint(at + ivec2(0, 1)) - p;
    vec3 bottom = p - scenePoint(at - ivec2(0, 1));
    vec3 dx = dot(right, right) < dot(left, left) ? right : left;
    vec3 dy = dot(top, top) < dot(bottom, bottom) ? top : bottom;
    vec3 n = normalize(cross(dx, dy));
    return smoothstep(0.35, 0.8, abs(n.y));
}

vec4 flatPlate(vec3 ray, float t, float sceneDistance) {
    float d = t > 0.0 ? areaDistance(ray.xz * t) : FAR;
    float aa = clamp(fwidth(d), 1.0e-4, 8.0);
    if (t <= 0.0 || d > 8.0) {
        return vec4(0.0);
    }
    float inside = clamp(0.5 - d / aa, 0.0, 1.0);
    float halfWidth = max(AreaLook.z, aa * 0.75);
    float edge = clamp(0.5 + (halfWidth - abs(d + halfWidth)) / aa, 0.0, 1.0) * 0.85;
    float away = max(d, 0.0);
    float glow = AreaLook.y * 0.5 * (0.6 * exp(-away / 0.8) + 0.4 * exp(-away / 3.0)) * (1.0 - inside);

    float fill = AreaLook.x * inside;
    vec4 c = vec4(AreaSecond.rgb * fill, fill);
    c += vec4(mix(AreaSecond.rgb, AreaAccent.rgb, 0.3) * glow, glow * 0.45);
    c = vec4(mix(AreaFirst.rgb, vec3(1.0), 0.35) * edge, edge) + c * (1.0 - edge);
    if (AreaPlate.y <= 0.0 && t > sceneDistance) {
        return vec4(0.0);
    }
    return c;
}

vec4 fogged(vec4 c, vec3 pos) {
    float fog = total_fog_value(fog_spherical_distance(pos), fog_cylindrical_distance(pos), FogEnvironmentalStart, FogEnvironmentalEnd,
        FogRenderDistanceStart, FogRenderDistanceEnd) * FogColor.a;
    c.rgb = mix(c.rgb, FogColor.rgb * c.a, fog);
    return c;
}

vec4 terrain(vec3 ray, vec3 scene, bool sky, float sceneDistance, float pixel) {
    bool ground = !sky && scene.y <= AreaPlate.w;
    float d = ground ? areaDistance(scene.xz) : FAR;
    float footprint = sceneDistance * pixel;
    float px = clamp(fwidth(d), footprint * 0.5, footprint * 4.0 + 1.0e-4);
    vec4 result = vec4(0.0);
    if (ground && d < 8.0) {
        vec3 base = texelFetch(SceneSampler, ivec2(gl_FragCoord.xy), 0).rgb;
        result = fogged(paint(d, px, 1.0, 1.0, upFacing(scene), base), scene);
    }

    if (AreaPlate.z > 0.5 && abs(ray.y) > 1.0e-4) {
        float t = AreaPlate.x / ray.y;
        bool hidden = t > sceneDistance;
        bool through = hidden && !sky && (!ground || d > 2.0) && AreaPlate.y > 0.0;
        bool beyond = sky && ray.y < 0.0;
        if (t > 0.0 && (through || beyond)) {
            vec3 p = ray * t;
            float dp = areaDistance(p.xz);
            if (dp < 8.0) {
                float pp = t * pixel / max(abs(ray.y), 0.08);
                vec4 plate = paint(dp, pp, beyond ? 1.0 : 0.55 * AreaPlate.y, beyond ? 1.0 : 0.5, 1.0, vec3(-1.0));
                result += fogged(plate, p) * (1.0 - result.a);
            }
        }
    }

    return result;
}

void main() {
    vec2 ndc = gl_FragCoord.xy / AreaScreen.xy * 2.0 - 1.0;
    float depth = texelFetch(DepthSampler, ivec2(gl_FragCoord.xy), 0).r;
    bool sky = depth >= 1.0;
    vec4 h = AreaInverse * vec4(ndc, depth * 2.0 - 1.0, 1.0);
    vec3 scene = h.xyz / h.w;
    vec4 f = AreaInverse * vec4(ndc, 1.0, 1.0);
    vec3 ray = normalize(f.xyz / f.w);
    float sceneDistance = sky ? FAR : length(scene);
    float pixel = AreaScreen.z;

    vec4 result;
    if (AreaFlat.x > 0.5) {
        result = flatPlate(ray, abs(ray.y) > 1.0e-5 ? AreaFlat.y / ray.y : -1.0, sceneDistance);
    } else {
        result = terrain(ray, scene, sky, sceneDistance, pixel);
    }
    result *= AreaLook.w;
#ifdef MASKED
    result *= 1.0 - texelFetch(HandMaskSampler, ivec2(gl_FragCoord.xy), 0).r;
#endif
    if (result.a <= 0.0 && result.r + result.g + result.b <= 0.0) {
        discard;
    }
    float dither = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    result.rgb = max(result.rgb + (dither - 0.5) / 255.0, 0.0);
    fragColor = result;
}
