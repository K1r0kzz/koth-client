#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <kothgfx:target_esp.glsl>
#moj_import <kothgfx:target_esp_light.glsl>


in vec2 local;
in vec3 world;
flat in int mark;

out vec4 fragColor;

const float RING = 0.64;
const float ARCS = 0.82;
const float ARC_SPAN = 2.2;
const float ARROWS = 1.04;

float segment(vec2 p, vec2 a, vec2 b) {
    vec2 pa = p - a;
    vec2 ba = b - a;
    float h = clamp(dot(pa, ba) / dot(ba, ba), 0.0, 1.0);
    return length(pa - ba * h);
}

void main() {
    vec4 body = espMark(mark, 0);
    vec4 look = espMark(mark, 1);
    vec4 reticle = espMark(mark, 3);
    float pulse = look.z;
    float glow = 0.35 + 0.65 * look.w;
    vec2 p = local;
    float px = max(fwidth(p.x), 1.0e-4);
    float r = length(p);
    float theta = atan(p.y, p.x);

    float ring = espLine(r - RING, 0.016, px) * 0.5;
    float ringGlow = espGlow(abs(r - RING), 0.14) * 0.18 * glow;

    float arcs = 0.0;
    float arcGlow = 0.0;
    float star = 0.0;
    vec3 arcTint = vec3(0.0);
    for (int i = 0; i < 2; i++) {
        float head = reticle.x + float(i) * 3.14159265;
        float behind = mod(head - theta, TAU);
        if (behind < ARC_SPAN) {
            float t = behind / ARC_SPAN;
            float strength = pow(1.0 - t, 1.3);
            float width = mix(0.048, 0.012, t);
            float line = espLine(r - ARCS, width, px) * strength;
            arcs += line;
            arcGlow += espGlow(abs(r - ARCS) - width, 0.24) * strength;
            arcTint += espPalette(head / TAU + t * 0.35 + float(i) * 0.5) * line;
        }
        vec2 tip = ARCS * vec2(cos(head), sin(head));
        float cap = espLine(length(p - tip), 0.048, px);
        arcs += cap;
        arcTint += espPalette(head / TAU + float(i) * 0.5) * cap;
        star += espStar((p - tip) / (0.2 + 0.08 * pulse));
    }
    vec3 tint = arcs > 1.0e-4 ? arcTint / arcs : espPalette(theta / TAU);

    float arrows = 1.0e9;
    float reach = ARROWS + 0.05 * (reticle.z - 0.5) - 0.12 * pulse;
    for (int i = 0; i < 4; i++) {
        float phi = reticle.y + 0.785398 + float(i) * 1.5707963;
        vec2 e = vec2(cos(phi), sin(phi));
        vec2 t = vec2(-e.y, e.x);
        vec2 tipPoint = e * (reach - 0.075);
        vec2 wing = e * (reach + 0.02);
        arrows = min(arrows, min(segment(p, tipPoint, wing + t * 0.08), segment(p, tipPoint, wing - t * 0.08)));
    }
    float arrow = espLine(arrows, 0.03, px);
    float arrowGlow = espGlow(arrows - 0.03, 0.18) * 0.7;

    vec4 result = espLight(EspFirst.rgb, ring, ringGlow, 0.35)
        + espLight(tint, arcs, arcGlow * 0.7 * glow, 0.2 + 0.4 * pulse)
        + espLight(EspAccent.rgb, arrow * 0.95, arrowGlow * glow, 0.2 + 0.4 * pulse)
        + espLight(mix(tint, vec3(1.0), 0.5), 0.0, star * 0.5, 0.0);
    float away = max(length(world) - body.w - 0.35, 0.05);
    result *= look.y * (1.0 + 0.5 * pulse) * espVisible(away);
    if (result.a <= 0.0 && result.r + result.g + result.b <= 0.0) {
        discard;
    }
    fragColor = espFinish(result, world);
}
