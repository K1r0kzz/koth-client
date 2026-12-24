#version 330

#moj_import <kothgfx:aura.glsl>


in vec4 Head;
in vec4 Tail;
in vec4 Width;
in vec4 Shade;
in vec4 Color;
in vec4 Color2;

flat out int vKind;
flat out vec4 vEnds;
flat out vec4 vRadii;
flat out vec4 vShade;
flat out vec4 vDepth;
flat out vec3 vStart;
flat out vec3 vEnd;
flat out vec3 vColorA;
flat out vec3 vColorB;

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

vec2 toScreen(vec4 clip) {
    return (clip.xy / clip.w * 0.5 + 0.5) * AuraScreen.xy;
}

void line() {
    vec3 p0 = Head.xyz, p1 = Tail.xyz;
    vec4 width = Width, shade = Shade;
    vec3 c0rgb = Color.rgb, c1rgb = Color2.rgb;
    vec4 c0 = AuraViewProj * vec4(p0, 1.0);
    vec4 c1 = AuraViewProj * vec4(p1, 1.0);
    if (c0.w < NEAR && c1.w < NEAR) {
        hide();
        return;
    }
    if (c0.w < NEAR) {
        float f = (NEAR - c0.w) / (c1.w - c0.w);
        p0 = mix(p0, p1, f);
        c0 = mix(c0, c1, f);
        width = clipFirst(width, f);
        shade = clipFirst(shade, f);
        c0rgb = mix(c0rgb, c1rgb, f);
    } else if (c1.w < NEAR) {
        float f = (NEAR - c1.w) / (c0.w - c1.w);
        p1 = mix(p1, p0, f);
        c1 = mix(c1, c0, f);
        width = clipSecond(width, f);
        shade = clipSecond(shade, f);
        c1rgb = mix(c1rgb, c0rgb, f);
    }
    vec2 s0 = toScreen(c0);
    vec2 s1 = toScreen(c1);
    float focal = AuraLimits.w;
    vec2 radius = vec2(width.x / c0.w, width.y / c1.w) * focal;
    vec2 reach = vec2(width.z / c0.w, width.w / c1.w) * focal;
    vec2 shrink = min(vec2(1.0), AuraLimits.x / max(radius, vec2(1.0e-4)));
    radius *= shrink;
    reach = min(reach * shrink, vec2(AuraLimits.y));
    vec2 cover = clamp(radius / AuraLimits.z, 0.0, 1.0);
    radius = max(radius, vec2(AuraLimits.z));
    reach = max(reach, radius);

    float extent = max(max(reach.x, reach.y), max(radius.x, radius.y)) + 1.5;
    vec2 d = s1 - s0;
    float len = length(d);
    vec2 dir = len > 1.0e-3 ? d / len : vec2(1.0, 0.0);
    vec2 across = vec2(-dir.y, dir.x);
    int corner = gl_VertexID & 3;
    vec2 at = (corner == 1 || corner == 2 ? s1 + dir * extent : s0 - dir * extent) + across * (corner >= 2 ? extent : -extent);
    gl_Position = vec4(at / AuraScreen.xy * 2.0 - 1.0, 0.0, 1.0);

    vEnds = vec4(s0, s1);
    vRadii = vec4(radius, reach);
    vShade = shade;
    vDepth = vec4(c0.w, c1.w, cover);
    vStart = p0;
    vEnd = p1;
    vColorA = c0rgb;
    vColorB = c1rgb;
}

void mote() {
    vec3 centre = Head.xyz;
    vec4 c = AuraViewProj * vec4(centre, 1.0);
    if (c.w < NEAR) {
        hide();
        return;
    }
    float focal = AuraLimits.w;
    float core = Tail.x * focal / c.w;
    float reach = Tail.y * focal / c.w;
    float shrink = min(1.0, AuraLimits.x / max(core, 1.0e-4));
    core *= shrink;
    reach = min(reach * shrink, Tail.x > 0.0 ? AuraLimits.y : AuraLimits.y * 6.0);
    float cover = 1.0;
    if (Tail.x > 0.0) {
        cover = clamp(core / 1.2, 0.0, 1.0);
        core = max(core, 1.2);
        reach = max(reach, core * 2.5);
    } else {
        core = 0.0;
        reach = max(reach, 1.0);
    }
    float rays = Tail.z > 0.0 ? max(reach * 1.15, core * 6.0) : 0.0;
    float extent = max(reach, rays) + 1.5;
    vec2 centrePx = toScreen(c);
    int i = gl_VertexID & 3;
    vec2 corner = vec2(i == 1 || i == 2 ? 1.0 : -1.0, i >= 2 ? 1.0 : -1.0);
    gl_Position = vec4((centrePx + corner * extent) / AuraScreen.xy * 2.0 - 1.0, 0.0, 1.0);
    vEnds = vec4(centrePx, core, reach);
    vRadii = vec4(Tail.z, rays, cos(Tail.w), sin(Tail.w));
    vShade = Shade;
    vDepth = vec4(cover, 0.0, 0.0, 0.0);
    vStart = centre;
    vEnd = centre;
    vColorA = Color.rgb;
    vColorB = Color.rgb;
}

void main() {
    int kind = int(Head.w + 0.5);
    vKind = kind;
    if (kind == KIND_LINE) {
        line();
    } else {
        mote();
    }
}
