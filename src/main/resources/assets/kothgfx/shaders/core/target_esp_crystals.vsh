#version 330

#moj_import <kothgfx:target_esp.glsl>


#define CRYSTALS 4
#define HALF 0.19
#define GIRDLE 0.074
#define GIRDLE_Y 0.1
#define BOTTOM -0.82

out vec3 world;
out vec3 normal;
out vec3 bary;
out vec2 local;
out float along;
flat out int mark;
flat out int crystal;
flat out int kind;
flat out int face;

vec3 rotate(vec4 q, vec3 v) {
    return v + 2.0 * cross(q.xyz, cross(q.xyz, v) + q.w * v);
}

vec3 corner(int f, int c) {
    bool top = f < 6;
    if (c == 0) {
        return vec3(0.0, top ? HALF : BOTTOM * HALF, 0.0);
    }
    int k = (f % 6) + (c == 2 ? 1 : 0);
    float a = float(k) * TAU / 6.0;
    return vec3(cos(a) * GIRDLE, GIRDLE_Y * HALF, sin(a) * GIRDLE);
}

void main() {
    int perMark = CRYSTALS * 48;
    mark = gl_VertexID / perMark;
    int v = gl_VertexID - mark * perMark;
    normal = vec3(0.0, 1.0, 0.0);
    bary = vec3(1.0);
    local = vec2(0.0);
    along = 0.0;
    face = 0;
    if (v < CRYSTALS * 6) {
        kind = 0;
        crystal = v / 6;
        vec4 place = espMark(mark, 3 + crystal * 2);
        local = espCorner(v - crystal * 6);
        world = espBillboard(place.xyz, local, 0.46 * place.w);
    } else if (v < CRYSTALS * 42) {
        kind = 1;
        int j = v - CRYSTALS * 6;
        crystal = j / 36;
        int t = j - crystal * 36;
        face = t / 3;
        int c = t - face * 3;
        vec4 place = espMark(mark, 3 + crystal * 2);
        vec4 turn = espMark(mark, 4 + crystal * 2);
        vec3 a = rotate(turn, corner(face, 0)) * place.w;
        vec3 b = rotate(turn, corner(face, 1)) * place.w;
        vec3 d = rotate(turn, corner(face, 2)) * place.w;
        vec3 n = normalize(cross(b - a, d - a));
        vec3 middle = (a + b + d) / 3.0;
        if (dot(n, middle) < 0.0) {
            n = -n;
        }
        vec3 p = c == 0 ? a : c == 1 ? b : d;
        world = place.xyz + p;
        normal = n;
        bary = c == 0 ? vec3(1.0, 0.0, 0.0) : c == 1 ? vec3(0.0, 1.0, 0.0) : vec3(0.0, 0.0, 1.0);
        along = (c == 0 ? (face < 6 ? 1.0 : BOTTOM) : GIRDLE_Y);
        if (place.w <= 0.0 || dot(n, place.xyz + middle) >= 0.0) {
            gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
            return;
        }
    } else {
        kind = 2;
        int j = v - CRYSTALS * 42;
        crystal = j / 6;
        vec4 place = espMark(mark, 3 + crystal * 2);
        vec4 turn = espMark(mark, 4 + crystal * 2);
        local = espCorner(j - crystal * 6);
        vec3 tip = place.xyz + rotate(turn, vec3(0.0, HALF * 0.92, 0.0)) * place.w;
        world = espBillboard(tip, local, 0.13 * place.w);
    }
    gl_Position = EspViewProj * vec4(world, 1.0);
}
