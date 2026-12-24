#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <kothgfx:hit_flick.glsl>


uniform sampler2D DepthSampler;

flat in int vKind;
flat in vec4 vEnds;
flat in vec4 vRadii;
flat in vec4 vLife;
flat in vec4 vExtra;
flat in vec4 vDepth;
flat in vec3 vStart;
flat in vec3 vEnd;
flat in vec4 vShape;
in vec3 vWorld;
in vec2 vLocal;

out vec4 fragColor;

vec3 tintAt(float along, float danger) {
    vec3 c = mix(FlickFirst.rgb, FlickSecond.rgb, smoothstep(0.0, 0.7, along));
    c = mix(c, FlickAccent.rgb, smoothstep(0.65, 1.0, along) * 0.45);
    return mix(c, FlickDanger.rgb, clamp(danger, 0.0, 1.0));
}

vec3 vivid(vec3 c) {
    float luma = dot(c, vec3(0.299, 0.587, 0.114));
    return clamp(mix(vec3(luma), c, 1.6), 0.0, 1.0);
}

vec4 lightOf(vec3 tint, float solid, float glow, float white) {
    solid = clamp(solid, 0.0, 1.0);
    glow = min(glow, 1.5);
    vec3 v = vivid(tint);
    return vec4(mix(v, vec3(1.0), white) * solid, solid) + vec4(v * glow, min(glow * 0.8, 1.0)) * (1.0 - solid);
}

float glowAt(float x) {
    return (0.6 * exp(-x * x * 9.0) + 0.4 * exp(-x * 4.5)) * (1.0 - smoothstep(0.6, 1.0, x));
}

float visibility(float away, float soft) {
    vec2 ndc = gl_FragCoord.xy / FlickScreen.xy * 2.0 - 1.0;
    float depth = texelFetch(DepthSampler, ivec2(gl_FragCoord.xy), 0).r;
    vec4 scene = FlickInverse * vec4(ndc, depth * 2.0 - 1.0, 1.0);
    float sceneDistance = length(scene.xyz / scene.w);
    return clamp((sceneDistance - away + 0.015) / soft, 0.0, 1.0);
}

vec4 lineLight(out vec3 world) {
    vec2 p = gl_FragCoord.xy;
    vec2 s0 = vEnds.xy, s1 = vEnds.zw;
    vec2 d = s1 - s0;
    float l2 = dot(d, d);
    float t = l2 > 1.0e-6 ? clamp(dot(p - s0, d) / l2, 0.0, 1.0) : 0.0;
    float dist = length(p - (s0 + d * t));
    float w0 = vDepth.x, w1 = vDepth.y;
    float u = t * w0 / max((1.0 - t) * w1 + t * w0, 1.0e-6);
    float radius = mix(vRadii.x, vRadii.y, t);
    float reach = mix(vRadii.z, vRadii.w, t);
    float cover = mix(vDepth.z, vDepth.w, t);
    float alpha = mix(vLife.x, vLife.y, u);
    float danger = mix(vLife.z, vLife.w, u);
    float arc = mix(vExtra.x, vExtra.y, u);
    float trace = mix(vExtra.z, vExtra.w, u);
    world = mix(vStart, vEnd, u);

    float core = 1.0 - smoothstep(radius - 0.75, radius + 0.75, dist);
    float middle = 1.0 - clamp(dist / radius, 0.0, 1.0);
    float glow = glowAt(max(dist - radius, 0.0) / max(reach - radius, 1.0e-3)) * FlickScreen.w;

    float flow = FlickUp.w > 0.5 ? 0.0 : 0.5 + 0.5 * cos((arc - FlickScreen.z * 2.2) * 2.6);
    float shimmer = 1.0 + 0.16 * flow * (1.0 - trace);
    vec3 tint = tintAt(clamp(arc / 4.0, 0.0, 1.0), danger);
    vec4 light = lightOf(tint, core * (0.92 + 0.06 * trace), glow * (0.85 + 0.25 * trace) * shimmer, 0.06 + 0.16 * middle * middle);
    return light * alpha * cover;
}

vec4 beadLight(out vec3 world) {
    float r = length(vLocal);
    world = vWorld;
    float px = max(fwidth(r), 1.0e-4);
    float core = 1.0 - smoothstep(0.42 - px, 0.42 + px, r);
    float heart = 1.0 - smoothstep(0.12, 0.24, r);
    float glow = glowAt(r) * (0.4 + 0.6 * FlickScreen.w);
    vec3 tint = tintAt(clamp(vShape.y / 4.0, 0.0, 1.0), vLife.y);
    return lightOf(tint, core, glow * 0.6, 0.08 + 0.6 * heart) * vLife.x;
}

vec4 ringLight(out vec3 world) {
    world = vWorld;
    float radius = vShape.x, halfWidth = vShape.y;
    float alpha = vLife.x, danger = vLife.y, pulse = vLife.z, fill = vLife.w;
    float r = length(vLocal);
    float d = r - radius;
    float px = max(fwidth(r), 1.0e-5);
    float hw = halfWidth / px;
    float line = clamp(max(hw, 0.5) + 0.5 - abs(d) / px, 0.0, 1.0) * min(hw * 2.0, 1.0);
    float reach = max(radius * 0.55, 0.12);
    float glow = glowAt(max(abs(d) - halfWidth, 0.0) / reach) * FlickScreen.w;
    float inside = d < 0.0 ? (0.25 + 0.75 * smoothstep(-radius, 0.0, d)) * fill : 0.0;
    float pr = radius * (1.0 + 0.9 * pulse);
    float pd = abs(r - pr);
    float wave = (1.0 - smoothstep(0.0, halfWidth * 3.0 + px, pd)) * (1.0 - pulse) * step(0.001, pulse) * 0.8;
    vec3 tint = tintAt(0.55, danger);
    vec4 light = lightOf(tint, line * 0.95, glow * 0.8 + inside * 0.35 + wave, 0.3);
    return light * alpha;
}

void main() {
    vec3 world;
    vec4 result;
    float soft;
    if (vKind == KIND_LINE) {
        result = lineLight(world);
        soft = 0.06;
    } else if (vKind == KIND_BEAD) {
        result = beadLight(world);
        soft = 0.05;
    } else {
        result = ringLight(world);
        soft = 0.04;
    }
    float away = length(world);
    result *= smoothstep(FlickLimits.w * 0.3, FlickLimits.w, away);
    result *= visibility(away, soft);

    float fog = total_fog_value(fog_spherical_distance(world), fog_cylindrical_distance(world), FogEnvironmentalStart, FogEnvironmentalEnd,
        FogRenderDistanceStart, FogRenderDistanceEnd) * FogColor.a;
    result.rgb = mix(result.rgb, FogColor.rgb * result.a, fog);

    float dither = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5;
    result = clamp(result + vec4(dither / 255.0), 0.0, 1.0);
    float key = max(result.a, max(result.r, max(result.g, result.b)));
    if (key < 0.75 / 255.0) {
        discard;
    }
    gl_FragDepth = 1.0 - key;
    fragColor = result;
}
