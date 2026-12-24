#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <kothgfx:target_esp.glsl>
#moj_import <kothgfx:target_esp_light.glsl>


in vec2 local;
in vec3 world;
flat in int mark;

out vec4 fragColor;

float segment(vec2 p, vec2 a, vec2 b) {
    vec2 pa = p - a;
    vec2 ba = b - a;
    float h = clamp(dot(pa, ba) / max(dot(ba, ba), 1.0e-8), 0.0, 1.0);
    return length(pa - ba * h);
}

void main() {
    vec4 body = espMark(mark, 0);
    vec4 look = espMark(mark, 1);
    vec4 frame = espMark(mark, 3);
    vec4 line = espMark(mark, 4);
    float pulse = look.z;
    float glow = 0.35 + 0.65 * look.w;
    vec2 p = local;
    float px = max(fwidth(p.x), 1.0e-5);

    vec2 q = abs(p);
    vec2 size = frame.xy;
    float arm = max(frame.z, frame.w);
    float curve = frame.w;
    vec2 bend = size - curve;
    vec2 v = q - bend;
    float d = min(segment(q, vec2(size.x, size.y - arm), vec2(size.x, bend.y)), segment(q, vec2(bend.x, size.y), vec2(size.x - arm, size.y)));
    if (v.x >= 0.0 && v.y >= 0.0) {
        d = min(d, abs(length(v) - curve));
    }
    float along = clamp(max(size.x - q.x, size.y - q.y) / arm, 0.0, 1.0);
    float fade = 1.0 - smoothstep(0.3, 1.0, along);

    float halfWidth = line.y * (1.0 + 0.3 * pulse);
    float core = espLine(d, halfWidth, px) * mix(0.55, 1.0, fade);
    float halo = espGlow(d - halfWidth, line.z) * fade;
    vec3 tint = espPalette(atan(p.y / size.y, p.x / size.x) / TAU + line.x);
    vec4 result = espLight(tint, core * smoothstep(0.0, 0.25, fade), halo * glow * (0.7 + 0.5 * pulse), 0.1 + 0.35 * fade + 0.4 * pulse);
    float away = max(length(world) - body.w - 0.35, 0.05);
    result *= look.y * (1.0 + 0.4 * pulse) * espVisible(away);
    if (result.a <= 0.0 && result.r + result.g + result.b <= 0.0) {
        discard;
    }
    fragColor = espFinish(result, world);
}
