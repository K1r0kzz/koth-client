#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <kothgfx:target_esp.glsl>
#moj_import <kothgfx:target_esp_light.glsl>


in vec2 local;
in vec3 world;
flat in int mark;
flat in int sparkle;

out vec4 fragColor;

float twinkle(vec2 p, float px) {
    vec2 a = abs(p);
    float w = max(0.045, px * 0.9);
    float rays = (exp(-a.x / w) * exp(-a.y * 3.0) + exp(-a.y / w) * exp(-a.x * 3.0)) * (0.045 / w);
    float core = exp(-dot(p, p) * 40.0);
    return rays * (1.0 - smoothstep(0.7, 1.0, max(a.x, a.y))) + core;
}

void main() {
    vec4 look = espMark(mark, 1);
    float clock = espMark(mark, 15).x;
    float pulse = look.z;
    float glow = 0.35 + 0.65 * look.w;
    float px = max(fwidth(local.x), 1.0e-4);
    float turn = 0.32 * sin(clock * 1.3 + float(sparkle) * 2.17);
    float c = cos(turn);
    float s = sin(turn);
    vec2 p = vec2(c * local.x + s * local.y, c * local.y - s * local.x);
    float r = length(local);
    float star = twinkle(p, px);
    float halo = exp(-r * r * 5.0) * (1.0 - smoothstep(0.8, 1.3, r)) * (0.35 + 0.5 * glow);
    vec3 tint = espColour(sparkle - (sparkle / 3) * 3);
    vec4 result = espLight(tint, star * 0.95, halo + star * 0.3, 0.5 + 0.4 * pulse);
    result *= look.y * (1.0 + 0.5 * pulse) * espVisible(length(world));
    if (result.a <= 0.0 && result.r + result.g + result.b <= 0.0) {
        discard;
    }
    fragColor = espFinish(result, world);
}
