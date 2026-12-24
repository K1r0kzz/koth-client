#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <kothgfx:target_esp.glsl>
#moj_import <kothgfx:target_esp_light.glsl>


in vec2 local;
in vec3 world;
flat in int mark;
flat in int wisp;
flat in int head;

out vec4 fragColor;

void main() {
    vec4 look = espMark(mark, 1);
    float pulse = look.z;
    float glow = look.w;
    vec3 tint = espColour(wisp);
    vec4 result;
    if (head == 1) {
        float r = length(local);
        float core = exp(-r * r * 55.0) * 1.15;
        float halo = exp(-r * r * 6.0) * (1.0 - smoothstep(0.75, 1.0, r)) * (0.55 + 0.6 * glow);
        float star = espStar(local * (1.6 - 0.35 * pulse)) * (0.45 + 0.55 * pulse);
        result = espLight(tint, core + star * 0.5, halo + star * 0.3, 0.55);
    } else {
        float s = local.x;
        float across = abs(local.y);
        float px = max(fwidth(local.y), 1.0e-4);
        float fade = pow(1.0 - s, 1.35);
        float core = espLine(across, 0.2 * (1.0 - 0.5 * s), px) * pow(1.0 - s, 1.8);
        float halo = exp(-across * across * 3.6) * (1.0 - smoothstep(0.75, 1.0, across)) * fade * (0.5 + 0.6 * glow);
        vec3 colour = mix(tint, espColour((wisp + 1) % 3), s * 0.6);
        result = espLight(colour, core * 0.95, halo, 0.35);
    }
    result *= look.y * (1.0 + 0.7 * pulse) * espVisible(length(world));
    if (result.a <= 0.0 && result.r + result.g + result.b <= 0.0) {
        discard;
    }
    fragColor = espFinish(result, world);
}
