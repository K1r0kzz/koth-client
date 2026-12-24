#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <kothgfx:target_esp.glsl>
#moj_import <kothgfx:target_esp_light.glsl>


in vec2 local;
in vec3 world;
flat in int mark;

out vec4 fragColor;

const float GLOW = 0.13;

vec4 wave(float rho, float r, float strength, vec3 tint, float px, float glow, float white) {
    float halfWidth = 0.016 + 0.01 * strength;
    float d = rho - r;
    float line = espLine(d, halfWidth, px) * strength;
    float halo = espGlow(abs(d) - halfWidth, GLOW) * strength * glow;
    float fill = rho < r ? pow(rho / max(r, 1.0e-4), 6.0) * 0.2 * strength : 0.0;
    return espLight(tint, line, halo * 0.8 + fill, white);
}

void main() {
    vec4 body = espMark(mark, 0);
    vec4 look = espMark(mark, 1);
    vec4 radii = espMark(mark, 3);
    vec4 bright = espMark(mark, 4);
    vec4 colours = espMark(mark, 5);
    vec4 hit = espMark(mark, 6);
    vec4 tone = espMark(mark, 7);
    float pulse = look.z;
    float glow = 0.35 + 0.65 * look.w;
    float rho = length(local);
    float px = max(fwidth(local.x), 1.0e-5);
    float around = atan(local.y, local.x) / TAU * 0.2;

    vec4 result = vec4(0.0);
    for (int k = 0; k < 4; k++) {
        if (bright[k] > 0.0) {
            result += wave(rho, radii[k], bright[k], espPalette(colours[k] + tone.x + around), px, glow, 0.12);
        }
    }
    if (hit.y > 0.0) {
        result += wave(rho, hit.x, min(hit.y, 1.0), mix(espPalette(tone.x + around + 0.5), vec3(1.0), 0.25), px, glow, 0.5);
    }

    float heart = hit.z * (1.0 + 0.4 * hit.w);
    float core = exp(-pow(rho / heart, 2.0) * 2.2) * (0.75 + 0.25 * hit.w);
    float halo = exp(-pow(rho / (heart * 2.6), 2.0)) * (0.16 + 0.34 * hit.w);
    float star = espStar(local / (heart * 3.4 * (1.0 + 0.3 * pulse))) * pulse;
    result += espLight(mix(EspFirst.rgb, EspAccent.rgb, 0.35), core, (halo + star * 0.6) * glow, 0.35 + 0.3 * hit.w);

    float away = max(length(world) - body.w - 0.35, 0.05);
    result *= look.y * (1.0 + 0.3 * pulse) * espVisible(away);
    if (result.a <= 0.0 && result.r + result.g + result.b <= 0.0) {
        discard;
    }
    fragColor = espFinish(result, world);
}
