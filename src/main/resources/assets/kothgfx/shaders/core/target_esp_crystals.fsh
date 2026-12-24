#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <kothgfx:target_esp.glsl>
#moj_import <kothgfx:target_esp_light.glsl>


in vec3 world;
in vec3 normal;
in vec3 bary;
in vec2 local;
in float along;
flat in int mark;
flat in int crystal;
flat in int kind;
flat in int face;

out vec4 fragColor;

float hash(float n) {
    return fract(sin(n * 12.9898) * 43758.5453);
}

void main() {
    vec4 look = espMark(mark, 1);
    vec4 colours = espMark(mark, 11);
    float pulse = look.z;
    float glow = look.w;
    int index = int(colours[crystal] + 0.5);
    vec3 tint = espColour(index % 3);
    vec4 result;
    if (kind == 0) {
        float r = length(local);
        float light = exp(-r * r * 6.0) * (1.0 - smoothstep(0.7, 1.0, r)) * (0.18 + 0.5 * glow) * (1.0 + pulse);
        result = espLight(tint, 0.0, light, 0.0);
    } else if (kind == 1) {
        vec3 n = normalize(normal);
        vec3 view = normalize(-world);
        vec3 sun = normalize(vec3(0.35, 1.0, 0.25));
        float diffuse = max(dot(n, sun), 0.0);
        float facing = max(dot(n, view), 0.0);
        float rim = pow(1.0 - facing, 2.0);
        float highlight = pow(max(dot(reflect(-sun, n), view), 0.0), 18.0);
        float facet = 0.86 + 0.28 * hash(float(face) + float(index) * 13.0);
        float height = clamp(along * 0.5 + 0.5, 0.0, 1.0);
        vec3 deep = tint * vec3(0.42, 0.36, 0.62);
        vec3 light = mix(tint, vec3(1.0), 0.45);
        vec3 colour = mix(deep, light, clamp(0.25 + 0.55 * diffuse * facet + 0.25 * height, 0.0, 1.0));
        float e = min(bary.x, min(bary.y, bary.z));
        float edge = 1.0 - smoothstep(0.0, max(fwidth(e) * 1.6, 1.0e-4), e);
        colour += rim * mix(tint, vec3(1.0), 0.3) * 0.55 + highlight * 0.7 + edge * mix(tint, vec3(1.0), 0.65) * 0.45;
        colour = mix(colour, vec3(1.0), 0.45 * pulse);
        float alpha = 0.88;
        result = vec4(colour * alpha, alpha);
    } else {
        float twinkle = pow(max(sin(EspScreen.w * 2.3 + float(index) * 2.1), 0.0), 7.0);
        float star = espStar(local) * (twinkle + 0.9 * pulse);
        result = espLight(mix(tint, vec3(1.0), 0.6), 0.0, star, 0.0);
    }
    result *= look.y * espVisible(length(world));
    if (result.a <= 0.0 && result.r + result.g + result.b <= 0.0) {
        discard;
    }
    fragColor = espFinish(result, world);
}
