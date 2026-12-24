#version 330

#moj_import <kothgfx:hit_flick.glsl>


in vec4 Head;
in vec4 Tail;
in vec4 Width;
in vec4 Life;
in vec4 Extra;
in vec4 Color;

flat out int vKind;
flat out vec4 vEnds;
flat out vec4 vRadii;
flat out vec4 vLife;
flat out vec4 vExtra;
flat out vec4 vDepth;
flat out vec3 vStart;
flat out vec3 vEnd;
flat out vec4 vShape;
out vec3 vWorld;
out vec2 vLocal;

const float NEAR = 0.05;

vec4 clipFirst(vec4 v, float f) {
    return vec4(mix(v.x, v.y, f), v.y, mix(v.z, v.w, f), v.w);
}

vec4 clipSecond(vec4 v, float f) {
    return vec4(v.x, mix(v.y, v.x, f), v.z, mix(v.w, v.z, f));
}

void hide() {
    gl_Position = vec4(0.0, 0.0, 2.0, 1.0);
}

void line() {
    vec3 p0 = Head.xyz, p1 = Tail.xyz;
    vec4 width = Width, life = Life, extra = Extra;
    vec4 c0 = FlickViewProj * vec4(p0, 1.0);
    vec4 c1 = FlickViewProj * vec4(p1, 1.0);
    if (c0.w < NEAR && c1.w < NEAR) {
        hide();
        return;
    }
    if (c0.w < NEAR) {
        float f = (NEAR - c0.w) / (c1.w - c0.w);
        p0 = mix(p0, p1, f);
        c0 = mix(c0, c1, f);
        width = clipFirst(width, f);
        life = clipFirst(life, f);
        extra = clipFirst(extra, f);
    } else if (c1.w < NEAR) {
        float f = (NEAR - c1.w) / (c0.w - c1.w);
        p1 = mix(p1, p0, f);
        c1 = mix(c1, c0, f);
        width = clipSecond(width, f);
        life = clipSecond(life, f);
        extra = clipSecond(extra, f);
    }
    vec2 screen = FlickScreen.xy;
    vec2 s0 = (c0.xy / c0.w * 0.5 + 0.5) * screen;
    vec2 s1 = (c1.xy / c1.w * 0.5 + 0.5) * screen;
    float focal = FlickRight.w;
    vec2 radius = vec2(width.x / c0.w, width.y / c1.w) * focal;
    vec2 reach = vec2(width.z / c0.w, width.w / c1.w) * focal;
    vec2 shrink = min(vec2(1.0), FlickLimits.x / max(radius, vec2(1.0e-4)));
    radius *= shrink;
    reach = min(reach * shrink, vec2(FlickLimits.y));
    vec2 cover = clamp(radius / FlickLimits.z, 0.0, 1.0);
    radius = max(radius, vec2(FlickLimits.z));
    reach = max(reach, radius);

    float extent = max(max(reach.x, reach.y), max(radius.x, radius.y)) + 1.5;
    vec2 d = s1 - s0;
    float len = length(d);
    vec2 dir = len > 1.0e-3 ? d / len : vec2(1.0, 0.0);
    vec2 across = vec2(-dir.y, dir.x);
    int corner = gl_VertexID & 3;
    vec2 at = (corner == 1 || corner == 2 ? s1 + dir * extent : s0 - dir * extent) + across * (corner >= 2 ? extent : -extent);
    gl_Position = vec4(at / screen * 2.0 - 1.0, 0.0, 1.0);

    vEnds = vec4(s0, s1);
    vRadii = vec4(radius, reach);
    vLife = life;
    vExtra = extra;
    vDepth = vec4(c0.w, c1.w, cover);
    vStart = p0;
    vEnd = p1;
}

void bead() {
    vec3 centre = Head.xyz;
    vec4 c = FlickViewProj * vec4(centre, 1.0);
    if (c.w < NEAR) {
        hide();
        return;
    }
    float radius = Tail.x * FlickRight.w / c.w;
    float cover = 1.0;
    if (radius < 1.8) {
        cover = (radius / 1.8) * (radius / 1.8);
        radius = 1.8;
    }
    radius = min(radius, FlickLimits.y);
    int i = gl_VertexID & 3;
    vec2 corner = vec2(i == 1 || i == 2 ? 1.0 : -1.0, i >= 2 ? 1.0 : -1.0);
    gl_Position = vec4(c.xy / c.w + corner * radius / FlickScreen.xy * 2.0, 0.0, 1.0);
    vWorld = centre;
    vLocal = corner;
    vLife = vec4(Life.x * cover, Life.y, 0.0, 0.0);
    vShape = vec4(Tail.x, Tail.y, 0.0, 0.0);
}

void ring() {
    vec3 centre = Head.xyz;
    float size = Width.x;
    int i = gl_VertexID & 3;
    vec2 corner = vec2(i == 1 || i == 2 ? 1.0 : -1.0, i >= 2 ? 1.0 : -1.0) * size;
    vWorld = centre + vec3(corner.x, 0.0, corner.y);
    vLocal = corner;
    vLife = Life;
    vShape = vec4(Tail.x, Tail.y, size, 0.0);
    gl_Position = FlickViewProj * vec4(vWorld, 1.0);
}

void main() {
    int kind = int(Head.w + 0.5);
    vKind = kind;
    vEnds = vec4(0.0);
    vRadii = vec4(0.0);
    vLife = vec4(0.0);
    vExtra = vec4(0.0);
    vDepth = vec4(1.0);
    vStart = vec3(0.0);
    vEnd = vec3(0.0);
    vShape = vec4(0.0);
    vWorld = vec3(0.0);
    vLocal = vec2(0.0);
    if (kind == KIND_LINE) {
        line();
    } else if (kind == KIND_BEAD) {
        bead();
    } else {
        ring();
    }
}
