#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <kothgfx:target_esp.glsl>
#moj_import <kothgfx:target_esp_light.glsl>


in vec2 local;
in vec3 world;
flat in int mark;
flat in int kind;

out vec4 fragColor;

void main() {
    vec4 look = espMark(mark, 1);
    vec4 line = espMark(mark, 5);
    float pulse = look.z;
    float glow = 0.35 + 0.65 * look.w;
    vec4 result;
    if (kind == 2) {
        vec4 form = espMark(mark, 6);
        float r = length(local);
        float twinkle = 1.0 + 0.08 * sin(form.y * 4.1);
        float sparkle = espStar(local / twinkle);
        float halo = exp(-r * r * 6.0) * (1.0 - smoothstep(0.7, 1.0, r)) * 0.7 * glow;
        result = espLight(EspAccent.rgb, sparkle * 0.9, halo + sparkle * 0.35, 0.75);
    } else {
        float a = local.x;
        float behind = mod(espMark(mark, 4).w - a, TAU);
        float trail = exp(-behind / max(line.x, 1.0e-3) * 3.0);
        float strength = 0.8 + 0.6 * trail + 0.4 * pulse;
        vec3 tint = espPalette(a / TAU + line.w);
        if (kind == 0) {
            float t = abs(local.y);
            float px = max(fwidth(local.y), 1.0e-4);
            float band = clamp((1.0 - t) / (px * 1.5), 0.0, 1.0) * mix(0.55, 1.0, pow(1.0 - t, 1.2));
            float middle = espLine(t, 0.22, px);
            result = espLight(tint, (band * 0.75 + middle * 0.25) * min(strength, 1.0), 0.0, 0.1 + 0.45 * trail);
        } else {
            float d = abs(local.y);
            float halo = espGlow(d - line.y * 0.5, line.z) * strength * 0.5 * glow;
            result = espLight(tint, 0.0, halo, 0.0);
        }
    }
    result *= look.y * espVisible(length(world));
    if (result.a <= 0.0 && result.r + result.g + result.b <= 0.0) {
        discard;
    }
    fragColor = espFinish(result, world);
}
