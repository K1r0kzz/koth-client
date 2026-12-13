#version 330

uniform sampler2D CaptureSampler;
uniform sampler2D HaloSampler;

layout(std140) uniform HandAuraConfig {
    vec4 Tint;
    vec4 Sheen;
    vec4 Shape;
    // x: galaxy fill 0..1, y: star amount 0..1, z: time in seconds (wrapped), w: bloom core 0..1
    vec4 Extra;
};

in vec2 texCoord;

out vec4 fragColor;

const vec2 RAYS[8] = vec2[](
    vec2(1.0, 0.0), vec2(0.7071, 0.7071), vec2(0.0, 1.0), vec2(-0.7071, 0.7071),
    vec2(-1.0, 0.0), vec2(-0.7071, -0.7071), vec2(0.0, -1.0), vec2(0.7071, -0.7071)
);

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash(i), b = hash(i + vec2(1.0, 0.0)), c = hash(i + vec2(0.0, 1.0)), d = hash(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

// One layer of twinkling stars on a grid of `cells` per screen height.
float stars(vec2 pixel, float cells, float time, float seed) {
    vec2 grid = pixel / cells;
    vec2 id = floor(grid);
    vec2 local = fract(grid) - 0.5;
    float h = hash(id + seed);
    if (h < 0.55) return 0.0;
    vec2 offset = (vec2(hash(id + seed + 7.1), hash(id + seed + 3.7)) - 0.5) * 0.6;
    float d = length(local - offset);
    float size = mix(0.035, 0.11, hash(id + seed + 1.9));
    float twinkle = 0.55 + 0.45 * sin(time * (1.5 + 3.0 * h) + h * 40.0);
    float core = 1.0 - smoothstep(0.0, size, d);
    vec2 away = abs(local - offset);
    float flare = (1.0 - smoothstep(0.0, size * 0.35, away.x)) * (1.0 - smoothstep(0.0, size * 3.5, away.y))
                + (1.0 - smoothstep(0.0, size * 0.35, away.y)) * (1.0 - smoothstep(0.0, size * 3.5, away.x));
    return (core + flare * 0.45) * twinkle;
}

void main() {
    vec4 hand = texture(CaptureSampler, texCoord);
    vec4 halo = texture(HaloSampler, texCoord);
    if (hand.a <= 0.0 && halo.a <= 0.0) {
        discard;
    }

    float phase = fract(dot(texCoord, vec2(0.45, -0.55)) - Shape.z);
    float glint = (1.0 - smoothstep(0.0, 0.06, abs(phase - 0.5))) * Sheen.a;
    vec3 tint = mix(Tint.rgb, Sheen.rgb, glint);

    // Wide soft glow; the bloom core turns the part closest to the item white-hot.
    float auraAlpha = Tint.a * (1.0 - exp(-3.4 * halo.a));
    float core = smoothstep(0.25, 0.85, halo.a) * Extra.w;
    vec3 auraColor = mix(tint, vec3(1.0), core * 0.65);
    float auraOut = min(1.0, auraAlpha * (0.6 + 0.5 * Extra.w));
    vec4 aura = vec4(auraColor * auraOut, auraOut * 0.6);

    vec3 body = hand.rgb;
    if (hand.a > 0.0 && Extra.x > 0.0) {
        vec2 size = vec2(textureSize(CaptureSampler, 0));
        vec2 pixel = texCoord * size * (1080.0 / max(size.y, 1.0));
        float time = Extra.z;
        vec2 drift = vec2(time * 6.0, time * -3.0);
        float cloud = noise((pixel + drift) / 140.0) * 0.6 + noise((pixel - drift) / 60.0) * 0.4;
        vec3 deep = mix(vec3(0.02, 0.02, 0.08), tint * 0.25, 0.5);
        vec3 nebula = mix(deep, mix(tint, vec3(0.25, 0.35, 1.0), 0.35), cloud * cloud);
        float sparkle = stars(pixel + drift * 0.5, 14.0, time, 0.0) + stars(pixel - drift * 0.3, 26.0, time * 1.3, 11.0) * 0.7;
        vec3 galaxy = nebula + vec3(1.0) * sparkle * Extra.y * 1.4;
        float lum = dot(hand.rgb / max(hand.a, 0.001), vec3(0.299, 0.587, 0.114));
        galaxy *= 0.75 + 0.5 * lum;
        body = mix(body, galaxy * hand.a, Extra.x);
    }
    if (hand.a > 0.0 && Shape.x > 0.0) {
        vec2 reach = Shape.y / vec2(textureSize(CaptureSampler, 0));
        float open = 0.0;
        for (int i = 0; i < 8; i++) {
            open += 1.0 - texture(CaptureSampler, texCoord + RAYS[i] * reach).a;
        }
        float rim = smoothstep(0.0, 0.45, open * 0.125) * Shape.x;
        vec3 rimColor = mix(tint, vec3(1.0), core * 0.5);
        body = mix(body, rimColor * hand.a, rim * 0.7) + rimColor * hand.a * rim * 0.25;
    }

    fragColor = vec4(body, hand.a) + aura * (1.0 - hand.a);
}
