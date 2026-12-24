#version 330

#moj_import <kothgfx:light_debug.glsl>


out vec4 fragColor;

const int CAVE_W = 21;
const int CAVE_D = 15;
const float WALL = 4.0;
const vec3 LANTERN = vec3(10.5, 0.0, 7.5);
const float LANTERN_LIGHT = 15.0;

bool isFloor(ivec2 c) {
    if (c.x < 0 || c.y < 0 || c.x >= CAVE_W || c.y >= CAVE_D) {
        return false;
    }
    vec2 size = vec2(float(CAVE_W), float(CAVE_D)) * 0.5;
    vec2 d = (vec2(c) + 0.5 - size) / (size - 0.2);
    return dot(d, d) <= 1.0;
}

float hash12(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float lanternLight(vec3 p) {
    vec3 d = abs(p - (LANTERN + vec3(0.0, 0.5, 0.0)));
    return clamp((LANTERN_LIGHT - d.x - d.y - d.z) / 15.0, 0.0, 1.0);
}

vec3 stone(vec2 uv, vec2 block, float shade) {
    float grain = hash12(floor(uv * 8.0) + block * 17.0);
    float tone = 0.85 + 0.25 * hash12(block * 3.1 + 0.7);
    vec2 f = fract(uv);
    float seam = smoothstep(0.0, 0.06, min(min(f.x, f.y), min(1.0 - f.x, 1.0 - f.y)));
    return vec3(0.155, 0.152, 0.175) * tone * (0.82 + 0.3 * grain) * mix(0.72, 1.0, seam) * shade;
}

vec3 lit(vec3 base, float light) {
    vec3 warm = vec3(1.0, 0.82, 0.6);
    return base * (0.14 + 1.9 * pow(light, 1.7) * warm) + vec3(0.012, 0.006, 0.024);
}

void main() {
    vec2 ndc = gl_FragCoord.xy / LdScreen.xy * 2.0 - 1.0;
    vec4 far = LdInverse * vec4(ndc, 1.0, 1.0);
    vec3 dir = normalize(far.xyz / far.w);
    vec3 eye = -LdOrigin.xyz;
    vec3 colour = vec3(0.02, 0.016, 0.03);
    float hitT = -1.0;
    if (dir.y < -1.0e-4 && eye.y > WALL) {
        float t0 = (eye.y - WALL) / -dir.y;
        vec3 o = eye + dir * t0;
        ivec2 cell = ivec2(floor(o.xz));
        if (!isFloor(cell)) {
            hitT = t0;
            colour = lit(stone(o.xz, vec2(cell), 0.5), lanternLight(o) * 0.5);
        } else {
            vec2 safe = vec2(abs(dir.x) < 1.0e-6 ? 1.0e-6 : dir.x, abs(dir.z) < 1.0e-6 ? 1.0e-6 : dir.z);
            vec2 stepDir = sign(safe);
            vec2 tDelta = abs(1.0 / safe);
            vec2 tMax = (vec2(cell) + max(stepDir, 0.0) - o.xz) / safe;
            float tEnter = 0.0;
            int side = -1;
            for (int i = 0; i < 64; i++) {
                float tExit = min(tMax.x, tMax.y);
                if (!isFloor(cell)) {
                    vec3 p = o + dir * tEnter;
                    hitT = t0 + tEnter;
                    vec2 along = side == 0 ? vec2(p.z, p.y) : vec2(p.x, p.y);
                    float shade = side == 0 ? 0.8 : 0.66;
                    shade *= 0.9 + 0.1 * sin(p.y * 9.0 + hash12(vec2(cell)) * 6.0);
                    colour = lit(stone(along, vec2(cell) + vec2(floor(p.y)), shade), lanternLight(p));
                    break;
                }
                float tFloor = o.y / -dir.y;
                if (tFloor <= tExit) {
                    vec3 p = o + dir * tFloor;
                    hitT = t0 + tFloor;
                    colour = lit(stone(p.xz, vec2(cell), 1.0), lanternLight(p));
                    break;
                }
                if (tMax.x < tMax.y) {
                    tEnter = tMax.x;
                    tMax.x += tDelta.x;
                    cell.x += int(stepDir.x);
                    side = 0;
                } else {
                    tEnter = tMax.y;
                    tMax.y += tDelta.y;
                    cell.y += int(stepDir.y);
                    side = 1;
                }
            }
        }
    }

    vec3 lo = LANTERN + vec3(-0.19, 0.0, -0.19), hi = LANTERN + vec3(0.19, 0.44, 0.19);
    vec3 inv = 1.0 / vec3(abs(dir.x) < 1.0e-6 ? 1.0e-6 : dir.x, abs(dir.y) < 1.0e-6 ? 1.0e-6 : dir.y, abs(dir.z) < 1.0e-6 ? 1.0e-6 : dir.z);
    vec3 ta = (lo - eye) * inv, tb = (hi - eye) * inv;
    vec3 tNear = min(ta, tb), tFar = max(ta, tb);
    float enter = max(max(tNear.x, tNear.y), tNear.z), leave = min(min(tFar.x, tFar.y), tFar.z);
    if (enter > 0.0 && leave >= enter && (hitT < 0.0 || enter < hitT)) {
        vec3 p = eye + dir * enter;
        hitT = enter;
        vec3 local = (p - lo) / (hi - lo);
        vec3 edge = min(local, 1.0 - local);
        float frameDist = min(min(max(edge.x, edge.y), max(edge.y, edge.z)), max(edge.x, edge.z));
        float frame = 1.0 - smoothstep(0.08, 0.14, frameDist);
        colour = mix(vec3(1.0, 0.86, 0.55), vec3(0.16, 0.15, 0.17), frame);
    }
    vec3 core = LANTERN + vec3(0.0, 0.24, 0.0);
    float along = max(dot(core - eye, dir), 0.0);
    float miss = length(eye + dir * along - core);
    if (hitT < 0.0 || along < hitT + 0.3) {
        colour += vec3(1.0, 0.78, 0.42) * (exp(-miss * miss / 0.02) * 0.9 + exp(-miss * 3.5) * 0.3);
    }

    vec2 v = gl_FragCoord.xy / LdScreen.xy - 0.5;
    colour *= 1.0 - 0.45 * dot(v, v);
    fragColor = vec4(colour, 1.0);
    if (hitT > 0.0) {
        vec4 clip = LdViewProj * vec4(dir * hitT, 1.0);
        gl_FragDepth = clamp(clip.z / clip.w * 0.5 + 0.5, 0.0, 1.0);
    } else {
        gl_FragDepth = 1.0;
    }
}
