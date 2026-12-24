#version 330

#moj_import <kothgfx:esp.glsl>


in vec4 PrimA;
in vec4 PrimB;
in vec4 PrimC;
in vec4 PrimD;
in vec4 PrimE;
in vec4 PrimF;
in vec4 Color;

flat out int vKind;
flat out vec4 vEnds;
flat out vec4 vLine;
flat out vec4 vDepth;
flat out vec3 vStart;
flat out vec3 vEnd;
flat out vec4 vExtra;
flat out float vGlint;
flat out vec4 vColor;
flat out vec4 vBoxLo;
flat out vec4 vBoxHi;
out vec3 vWorld;
out vec4 vLocal;

const float NEAR = 0.05;
const float PI = 3.14159265;

void hide() {
    gl_Position = vec4(0.0, 0.0, 2.0, 1.0);
}

vec2 toScreen(vec4 clip) {
    return (clip.xy / clip.w * 0.5 + 0.5) * EspScreen.xy;
}

void around(vec2 s0, vec2 s1, float extent) {
    vec2 d = s1 - s0;
    float len = length(d);
    vec2 dir = len > 1.0e-3 ? d / len : vec2(1.0, 0.0);
    vec2 across = vec2(-dir.y, dir.x);
    int corner = gl_VertexID & 3;
    vec2 at = (corner == 1 || corner == 2 ? s1 + dir * extent : s0 - dir * extent) + across * (corner >= 2 ? extent : -extent);
    gl_Position = vec4(at / EspScreen.xy * 2.0 - 1.0, 0.0, 1.0);
}

vec3 rayThrough(vec2 s) {
    vec4 far = EspInverse * vec4(s / EspScreen.xy * 2.0 - 1.0, 1.0, 1.0);
    return normalize(far.xyz / far.w);
}

float toEdge(vec2 o, vec2 d) {
    float tx = d.x > 1.0e-5 ? (EspScreen.x - o.x) / d.x : d.x < -1.0e-5 ? -o.x / d.x : 1.0e9;
    float ty = d.y > 1.0e-5 ? (EspScreen.y - o.y) / d.y : d.y < -1.0e-5 ? -o.y / d.y : 1.0e9;
    return max(min(tx, ty), 0.0);
}

bool cutLine(vec3 p0, vec3 p1, out vec4 c0, out vec4 c1, out float u0, out float u1) {
    c0 = EspViewProj * vec4(p0, 1.0);
    c1 = EspViewProj * vec4(p1, 1.0);
    u0 = 0.0;
    u1 = 1.0;
    if (c0.w < NEAR && c1.w < NEAR) {
        return false;
    }
    if (c0.w < NEAR) {
        float f = (NEAR - c0.w) / (c1.w - c0.w);
        c0 = mix(c0, c1, f);
        u0 = f;
    } else if (c1.w < NEAR) {
        float f = (NEAR - c1.w) / (c0.w - c1.w);
        c1 = mix(c1, c0, f);
        u1 = 1.0 - f;
    }
    return true;
}

void edgeQuad() {
    vec4 c0, c1;
    float u0, u1;
    if (!cutLine(PrimA.xyz, PrimB.xyz, c0, c1, u0, u1)) {
        hide();
        return;
    }
    vec2 s0 = toScreen(c0), s1 = toScreen(c1);
    around(s0, s1, max(PrimC.x, PrimC.y) + 1.5);
    vEnds = vec4(s0, s1);
    vDepth = vec4(c0.w, c1.w, u0, u1);
    vStart = PrimA.xyz;
    vEnd = PrimB.xyz;
    vExtra = PrimD;
    vGlint = PrimB.w;
}

void glowQuad() {
    vec4 c0, c1;
    float u0, u1;
    if (!cutLine(PrimA.xyz, PrimB.xyz, c0, c1, u0, u1)) {
        hide();
        return;
    }
    vec2 s0 = toScreen(c0), s1 = toScreen(c1);
    float r0 = clamp(PrimB.w * EspOrigin.w / c0.w, PrimC.x, PrimC.y);
    float r1 = clamp(PrimB.w * EspOrigin.w / c1.w, PrimC.x, PrimC.y);
    around(s0, s1, max(r0, r1) + 1.5);
    vEnds = vec4(s0, s1);
    vDepth = vec4(c0.w, c1.w, u0, u1);
    vStart = PrimA.xyz;
    vEnd = PrimB.xyz;
    vExtra = vec4(r0, r1, PrimD.x, 0.0);
}

void fillQuad() {
    gl_Position = EspViewProj * vec4(PrimA.xyz, 1.0);
    vWorld = PrimA.xyz;
    vExtra = PrimB;
}

void faceQuad() {
    gl_Position = EspViewProj * vec4(PrimA.xyz, 1.0);
    vWorld = PrimA.xyz;
    vLocal = PrimB;
    vExtra = PrimD;
}

vec2 wayTo(vec3 target, out float reach, out float beside) {
    vec4 clip = EspViewProj * vec4(target, 1.0);
    vec2 origin = EspOrigin.xy;
    vec2 dir;
    reach = -1.0;
    beside = 0.0;
    if (clip.w > NEAR) {
        vec2 d = toScreen(clip) - origin;
        float l = length(d);
        dir = l > 1.0e-4 ? d / l : vec2(0.0, 1.0);
        float edge = toEdge(origin, dir);
        if (l <= edge) {
            reach = l;
        } else {
            beside = smoothstep(0.0, 0.15, l / max(edge, 1.0) - 1.0);
        }
    } else {
        float f = dot(target, EspForward.xyz), r = dot(target, EspRight.xyz), u = dot(target, EspUp.xyz);
        float behind = smoothstep(0.75, 1.0, -f / max(length(vec2(f, r)), 1.0e-4));
        vec2 d = vec2(r, mix(u, -abs(f), behind));
        float l = length(d);
        dir = l > 1.0e-5 ? d / l : vec2(0.0, -1.0);
        beside = 1.0;
    }
    return dir;
}

void tracerQuad() {
    vec3 target = PrimA.xyz;
    vec2 origin = EspOrigin.xy;
    float len;
    float beside;
    vec2 dir = wayTo(target, len, beside);
    float away = 0.0;
    if (len < 0.0) {
        float edge = toEdge(origin, dir);
        vec3 ahead = rayThrough(origin);
        float toIt = acos(clamp(dot(ahead, target / max(length(target), 1.0e-4)), -1.0, 1.0));
        float rim = acos(clamp(dot(ahead, rayThrough(origin + dir * edge)), -1.0, 1.0));
        away = clamp((toIt - rim) / max(PI - rim, 1.0e-3), 0.0, 1.0);
        float keep = 1.0 - sqrt(away);
        float stub = min(EspOrigin.z, edge);
        len = stub + (edge - stub) * keep * keep;
    }
    vec2 end = origin + dir * len;
    float node = PrimB.y * (1.0 - beside);
    float shows = beside > 0.0 ? 1.0 : smoothstep(2.0, 14.0, len);
    around(origin, end, max(PrimC.x, node) + 1.5);
    vEnds = vec4(origin, end);
    vDepth = vec4(shows, away, len, node);
}

void arrowQuad() {
    float reach, beside;
    vec2 dir = wayTo(PrimA.xyz, reach, beside);
    float ring = PrimB.x, size = PrimB.y;
    float shows = reach < 0.0 ? 1.0 : smoothstep(ring + size * 0.5, ring + size * 2.5, reach);
    if (shows <= 0.0) {
        hide();
        return;
    }
    vec2 centre = EspOrigin.xy + dir * ring;
    float extent = size * 0.5 + max(PrimB.z, 3.0) + 1.5;
    vec2 across = vec2(-dir.y, dir.x);
    int corner = gl_VertexID & 3;
    vec2 at = centre + dir * (corner == 1 || corner == 2 ? extent : -extent) + across * (corner >= 2 ? extent : -extent);
    gl_Position = vec4(at / EspScreen.xy * 2.0 - 1.0, 0.0, 1.0);
    vEnds = vec4(centre, dir);
    vDepth = vec4(shows, size, PrimB.z, PrimB.w);
}

void lineQuad() {
    vec2 s0 = PrimA.xy, s1 = PrimB.xy;
    around(s0, s1, max(PrimC.x, PrimC.y) + 1.5);
    vEnds = vec4(s0, s1);
    vDepth = vec4(PrimB.z, PrimB.w, length(s1 - s0), 0.0);
}

void dotQuad() {
    vec3 point = PrimA.xyz;
    vec4 c = EspViewProj * vec4(point, 1.0);
    if (c.w < NEAR) {
        hide();
        return;
    }
    float extent = max(PrimB.x, PrimB.y) + 1.5;
    int i = gl_VertexID & 3;
    vec2 corner = vec2(i == 1 || i == 2 ? 1.0 : -1.0, i >= 2 ? 1.0 : -1.0);
    gl_Position = vec4(c.xy / c.w + corner * extent / EspScreen.xy * 2.0, 0.0, 1.0);
    vStart = point;
    vLocal = vec4(corner * extent, 0.0, 0.0);
    vDepth = vec4(PrimB.x, PrimB.y, 0.0, 0.0);
}

void main() {
    int kind = int(PrimA.w + 0.5);
    vKind = kind;
    vEnds = vec4(0.0);
    vLine = PrimC;
    vDepth = vec4(0.0);
    vStart = vec3(0.0);
    vEnd = vec3(0.0);
    vExtra = vec4(0.0);
    vGlint = 0.0;
    vColor = Color;
    vBoxLo = PrimE;
    vBoxHi = PrimF;
    vWorld = vec3(0.0);
    vLocal = vec4(0.0);
    if (kind == KIND_EDGE) {
        edgeQuad();
    } else if (kind == KIND_FILL) {
        fillQuad();
    } else if (kind == KIND_GLOW) {
        glowQuad();
    } else if (kind == KIND_FACE) {
        faceQuad();
    } else if (kind == KIND_TRACER) {
        tracerQuad();
    } else if (kind == KIND_LINE) {
        lineQuad();
    } else if (kind == KIND_ARROW) {
        arrowQuad();
    } else {
        dotQuad();
    }
}
