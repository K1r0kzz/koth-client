#version 330

#moj_import <kothgfx:esp.glsl>


uniform sampler2D DepthSampler;

flat in int vKind;
flat in vec4 vEnds;
flat in vec4 vLine;
flat in vec4 vDepth;
flat in vec3 vStart;
flat in vec3 vEnd;
flat in vec4 vExtra;
flat in float vGlint;
flat in vec4 vColor;
flat in vec4 vBoxLo;
flat in vec4 vBoxHi;
in vec3 vWorld;
in vec4 vLocal;

out vec4 fragColor;

vec3 vivid(vec3 c) {
    float luma = dot(c, vec3(0.299, 0.587, 0.114));
    return clamp(mix(vec3(luma), c, 1.55), 0.0, 1.0);
}

vec4 lightOf(vec3 tint, float solid, float glow, float white) {
    solid = clamp(solid, 0.0, 1.0);
    glow = min(glow, 1.5);
    vec3 v = vivid(tint);
    return vec4(mix(v, vec3(1.0), white) * solid, solid) + vec4(v * glow, min(glow * 0.8, 1.0)) * (1.0 - solid);
}

float coverage(float d, float r) {
    if (r >= 0.5) {
        return clamp(r + 0.5 - d, 0.0, 1.0);
    }
    return 2.0 * r * clamp(1.0 - d, 0.0, 1.0);
}

float glowAt(float x) {
    return (0.6 * exp(-x * x * 9.0) + 0.4 * exp(-x * 4.5)) * (1.0 - smoothstep(0.6, 1.0, x));
}

float sceneAway = 1.0e6;
vec3 rayDir = vec3(0.0, 0.0, -1.0);
float lightAway = 0.0;

void readScene() {
    vec2 ndc = gl_FragCoord.xy / EspScreen.xy * 2.0 - 1.0;
    vec4 far = EspInverse * vec4(ndc, 1.0, 1.0);
    rayDir = normalize(far.xyz / far.w);
    float depth = texelFetch(DepthSampler, ivec2(gl_FragCoord.xy), 0).r;
    if (depth >= 1.0) {
        sceneAway = 1.0e6;
        return;
    }
    vec4 scene = EspInverse * vec4(ndc, depth * 2.0 - 1.0, 1.0);
    sceneAway = length(scene.xyz / scene.w);
}

float strengthAt(float away, float seen, float hidden) {
    float bias = 0.03 + away * 0.002;
    float soft = 0.05 + away * 0.004;
    float inSight = clamp((sceneAway - away + bias) / soft, 0.0, 1.0);
    float behind = hidden;
    vec3 lo = vBoxLo.xyz, hi = vBoxHi.xyz;
    if (inSight < 1.0 && any(greaterThan(hi - lo, vec3(1.0e-4)))) {
        vec3 dir = vec3(abs(rayDir.x) < 1.0e-6 ? 1.0e-6 : rayDir.x, abs(rayDir.y) < 1.0e-6 ? 1.0e-6 : rayDir.y,
            abs(rayDir.z) < 1.0e-6 ? 1.0e-6 : rayDir.z);
        vec3 t0 = lo / dir, t1 = hi / dir;
        vec3 near3 = min(t0, t1), far3 = max(t0, t1);
        float enter = max(max(near3.x, near3.y), near3.z);
        float leave = min(min(far3.x, far3.y), far3.z);
        if (enter > 0.0 && leave >= enter) {
            float tolerance = 0.03 + enter * 0.004;
            float own = 1.0 - smoothstep(tolerance, tolerance * 2.5, abs(sceneAway - enter));
            behind = mix(hidden, vBoxLo.w, own);
        }
    }
    return mix(behind, seen, inSight);
}

float throughBox() {
    vec3 lo = vBoxLo.xyz, hi = vBoxHi.xyz;
    if (!any(greaterThan(hi - lo, vec3(1.0e-4)))) {
        return 0.0;
    }
    vec3 dir = vec3(abs(rayDir.x) < 1.0e-6 ? 1.0e-6 : rayDir.x, abs(rayDir.y) < 1.0e-6 ? 1.0e-6 : rayDir.y,
        abs(rayDir.z) < 1.0e-6 ? 1.0e-6 : rayDir.z);
    vec3 t0 = lo / dir, t1 = hi / dir;
    vec3 near3 = min(t0, t1), far3 = max(t0, t1);
    float enter = max(max(near3.x, near3.y), near3.z);
    float leave = min(min(far3.x, far3.y), far3.z);
    return leave >= max(enter, 0.0) && enter > 0.0 ? 1.0 : 0.0;
}

float growing(float grown, float appear) {
    return 1.0 - smoothstep(appear * 1.08 - 0.08, appear * 1.08, grown);
}

vec4 edgeLight() {
    vec2 p = gl_FragCoord.xy;
    vec2 s0 = vEnds.xy, s1 = vEnds.zw;
    vec2 d = s1 - s0;
    float l2 = dot(d, d);
    float len = sqrt(l2);
    float t = l2 > 1.0e-6 ? clamp(dot(p - s0, d) / l2, 0.0, 1.0) : 0.0;
    float dist = length(p - (s0 + d * t));
    float w0 = vDepth.x, w1 = vDepth.y;
    float piece = t * w0 / max((1.0 - t) * w1 + t * w0, 1.0e-6);
    float u = mix(vDepth.z, vDepth.w, piece);
    vec3 world = mix(vStart, vEnd, u);

    float appear = vExtra.w;
    float grown = vExtra.z > 0.5 ? u : min(u, 1.0 - u) * 2.0;
    float shown = growing(grown, appear);
    if (shown <= 0.0) {
        return vec4(0.0);
    }
    float radius = vLine.x;
    float tip = appear < 0.999 ? exp(-pow((grown - appear) * 10.0, 2.0)) * (1.0 - appear * appear)
        * exp(-pow(dist / max(radius * 2.5, 2.5), 2.0)) : 0.0;
    float reach = max(vLine.y, radius + 0.5);
    float core = coverage(dist, radius);
    float glow = glowAt(max(dist - radius, 0.0) / max(reach - radius, 1.0e-3)) * (1.0 - 0.75 * throughBox());

    float fromStart = vDepth.z <= 0.0 ? t * len : 1.0e3;
    float fromEnd = vDepth.w >= 1.0 ? (1.0 - t) * len : 1.0e3;
    float corner = vGlint * exp(-pow(min(fromStart, fromEnd) / max(radius * 3.0, 3.0), 2.0));

    float arc = mix(vExtra.x, vExtra.y, u);
    float wave = EspScreen.w > 0.5 ? 0.5 : 0.5 + 0.5 * cos((arc - EspScreen.z * 1.3) * 1.9);
    float shimmer = 0.92 + 0.16 * wave;

    float strength = strengthAt(length(world), vLine.z, vLine.w);
    vec4 light = lightOf(vColor.rgb, core * 0.95, glow * 0.85 * shimmer * (1.0 + 0.9 * corner) + tip * 0.9,
        0.2 + 0.3 * corner + 0.5 * tip);
    return light * strength * shown * vColor.a;
}

vec4 faceLight() {
    vec2 uv = vLocal.xy;
    vec2 px = max(fwidth(uv), vec2(1.0e-6));
    int sides = int(vLine.y + 0.5);
    float far = 1.0e4;
    float away = far;
    if ((sides & 1) != 0) away = min(away, uv.y / px.y);
    if ((sides & 2) != 0) away = min(away, (1.0 - uv.x) / px.x);
    if ((sides & 4) != 0) away = min(away, (1.0 - uv.y) / px.y);
    if ((sides & 8) != 0) away = min(away, uv.x / px.x);
    float rim = away >= far ? 0.0 : exp(-away / max(vLine.x, 1.0));
    float appear = vExtra.x;
    float flash = vExtra.y;
    float strength = strengthAt(length(vWorld), vLine.z, vLine.w);
    vec3 tint = mix(vivid(vColor.rgb), vec3(1.0), 0.12 + 0.5 * flash);
    float a = vColor.a * (1.0 - vBoxHi.w + vBoxHi.w * rim) * strength * appear * (1.0 + 1.5 * flash);
    a = clamp(a, 0.0, 1.0);
    return vec4(tint * a, a * 0.85);
}

vec3 fillColour(vec3 c) {
    return mix(mix(c, vivid(c), 0.35), vec3(1.0), 0.25);
}

vec4 fillLight() {
    float shade = vExtra.x, flash = vExtra.y;
    lightAway = length(vWorld);
    float strength = strengthAt(lightAway, vLine.z, vLine.w);
    float a = clamp(vColor.a * strength * (1.0 + 0.6 * flash), 0.0, 1.0);
    vec3 tint = mix(fillColour(vColor.rgb), vec3(1.0), 0.45 * flash) * shade;
    return vec4(tint * a, a);
}

vec4 glowLight() {
    vec2 p = gl_FragCoord.xy;
    vec2 s0 = vEnds.xy, s1 = vEnds.zw;
    vec2 d = s1 - s0;
    float l2 = dot(d, d);
    float t = l2 > 1.0e-6 ? clamp(dot(p - s0, d) / l2, 0.0, 1.0) : 0.0;
    float dist = length(p - (s0 + d * t));
    float reach = max(mix(vExtra.x, vExtra.y, t), 0.75);
    float x = dist / reach;
    if (x >= 1.0) {
        return vec4(0.0);
    }
    float w0 = vDepth.x, w1 = vDepth.y;
    float piece = t * w0 / max((1.0 - t) * w1 + t * w0, 1.0e-6);
    lightAway = length(mix(vStart, vEnd, mix(vDepth.z, vDepth.w, piece)));
    float strength = strengthAt(lightAway, vLine.z, vLine.w);
    float g = 0.2 * exp(-x * 8.0) + 0.8 * exp(-x * x * 2.5) * (1.0 - smoothstep(0.7, 1.0, x));
    float a = clamp(vColor.a * vExtra.z * g * strength, 0.0, 1.0);
    return vec4(mix(vivid(vColor.rgb), vec3(1.0), 0.1) * a, a * 0.6);
}

vec4 tracerLight() {
    vec2 p = gl_FragCoord.xy;
    vec2 o = vEnds.xy, e = vEnds.zw;
    vec2 d = e - o;
    float len = max(vDepth.z, 1.0e-3);
    float t = clamp(dot(p - o, d) / (len * len), 0.0, 1.0);
    float dist = length(p - (o + d * t));
    float solid = coverage(dist, vLine.x);
    float r = vDepth.w;
    if (r > 0.0) {
        solid = max(solid, coverage(length(p - e), r));
    }
    return lightOf(vColor.rgb, solid, 0.0, 0.06) * vLine.z * vDepth.x * vColor.a;
}

float arrowShape(vec2 q, float size) {
    float soft = max(size * 0.08, 0.6);
    float h = size * 0.5 - soft;
    float w = size * 0.46 - soft * 0.7;
    float n = size * 0.2;
    q.y = abs(q.y);
    vec2 a = vec2(h, 0.0), b = vec2(-h, w), c = vec2(-h + n, 0.0);
    vec2 e0 = b - a, p0 = q - a;
    vec2 d0 = p0 - e0 * clamp(dot(p0, e0) / dot(e0, e0), 0.0, 1.0);
    vec2 e1 = c - b, p1 = q - b;
    vec2 d1 = p1 - e1 * clamp(dot(p1, e1) / dot(e1, e1), 0.0, 1.0);
    float dist = sqrt(min(dot(d0, d0), dot(d1, d1)));
    bool inside = e0.x * p0.y - e0.y * p0.x > 0.0 && e1.x * p1.y - e1.y * p1.x > 0.0;
    return (inside ? -dist : dist) - soft;
}

vec4 arrowLight() {
    vec2 p = gl_FragCoord.xy - vEnds.xy;
    vec2 dir = vEnds.zw, across = vec2(-dir.y, dir.x);
    float size = vDepth.y;
    float d = arrowShape(vec2(dot(p, dir), dot(p, across)), size);
    float solid = clamp(0.5 - d, 0.0, 1.0);
    float reach = vDepth.z;
    float glow = reach > 0.0 ? glowAt(max(d, 0.0) / reach) * vDepth.w : 0.0;
    float white = 0.06 + 0.24 * smoothstep(-0.5, 0.5, dot(p, dir) / size);
    vec4 light = lightOf(vColor.rgb, solid, glow, white);
    vec2 s = p + vec2(0.0, 1.0);
    float shade = 0.32 * (1.0 - smoothstep(-0.5, 2.0, arrowShape(vec2(dot(s, dir), dot(s, across)), size)));
    return (light + vec4(0.0, 0.0, 0.0, shade) * (1.0 - light.a)) * vLine.z * vDepth.x * vColor.a;
}

vec4 lineLight() {
    vec2 p = gl_FragCoord.xy;
    vec2 s0 = vEnds.xy, s1 = vEnds.zw;
    vec2 d = s1 - s0;
    float len = max(vDepth.z, 1.0e-3);
    float t = clamp(dot(p - s0, d) / (len * len), 0.0, 1.0);
    float dist = length(p - (s0 + d * t));
    float appear = vDepth.x;
    float shown = appear >= 0.999 ? 1.0 : growing(vDepth.y > 0.5 ? t : min(t, 1.0 - t) * 2.0, appear);
    if (shown <= 0.0) {
        return vec4(0.0);
    }
    float radius = vLine.x;
    float reach = max(vLine.y, radius + 0.5);
    float core = coverage(dist, radius);
    float glow = glowAt(max(dist - radius, 0.0) / max(reach - radius, 1.0e-3));
    return lightOf(vColor.rgb, core * 0.95, glow * 0.85, 0.22) * vLine.z * shown * vColor.a;
}

vec4 dotLight() {
    float d = length(vLocal.xy);
    float r = vDepth.x;
    float reach = max(vDepth.y, r + 0.5);
    float core = coverage(d, r);
    float glow = glowAt(max(d - r, 0.0) / max(reach - r, 1.0e-3));
    float strength = strengthAt(length(vStart), vLine.z, vLine.w);
    return lightOf(vColor.rgb, core * 0.95, glow * 0.9, 0.45) * strength * vColor.a;
}

void main() {
    readScene();
    vec4 result;
    if (vKind == KIND_EDGE) {
        result = edgeLight();
    } else if (vKind == KIND_FILL) {
        result = fillLight();
    } else if (vKind == KIND_GLOW) {
        result = glowLight();
    } else if (vKind == KIND_FACE) {
        result = faceLight();
    } else if (vKind == KIND_TRACER) {
        result = tracerLight();
    } else if (vKind == KIND_LINE) {
        result = lineLight();
    } else if (vKind == KIND_ARROW) {
        result = arrowLight();
    } else {
        result = dotLight();
    }
    float dither = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5;
    result = clamp(result + vec4(dither / 255.0), 0.0, 1.0);
    float key = max(result.a, max(result.r, max(result.g, result.b)));
    if (key < 0.75 / 255.0) {
        discard;
    }
    gl_FragDepth = (1.0 - key) * 0.998 + 0.002 * clamp(lightAway / 1024.0, 0.0, 1.0);
    fragColor = result;
}
