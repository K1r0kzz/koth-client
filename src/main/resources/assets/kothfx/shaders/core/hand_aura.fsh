#version 330

// Lays the first-person hand and its aura over the game: almost white at the outline, then the colour, then nothing.
// The trail and the smoke come from hand_aura_field.

uniform sampler2D CaptureSampler;
uniform sampler2D HaloSampler;
uniform sampler2D TrailSampler;

layout(std140) uniform HandAuraConfig {
    vec4 ColorA;   // colour, w = intensity
    vec4 ColorB;   // the pale colour at the outline, w = thickness in pixels
    vec4 Motion;   // xy = velocity in screen heights per second, z = energy, w = smoke clock in seconds
    vec4 Flow;     // x = half-life of the trail in seconds (0 = no trails), y = speed, z = frame time, w = 1 when this frame leaves a copy in the trail
    vec4 Parts;    // 1 = on, 0 = off: x = glow, y = smoke, z = light on the hand itself
};

in vec2 texCoord;

out vec4 fragColor;

float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

void main() {
    vec4 hand = texture(CaptureSampler, texCoord);
    float halo = texture(HaloSampler, texCoord).a;
    vec2 field = texture(TrailSampler, texCoord).rg;
    if (hand.a <= 0.0 && halo <= 0.002 && max(field.r, field.g) <= 0.006) {
        discard;
    }

    vec2 size = vec2(textureSize(CaptureSampler, 0));
    vec2 pixel = texCoord * size * 1080.0 / max(size.y, 1.0);
    float power = ColorA.w;

    // around the hand
    vec3 glow = vec3(0.0);
    float cover = 0.0;
    if (hand.a < 1.0) {
        float bloom = smoothstep(0.0, 0.34, halo) * Parts.x;
        float core = smoothstep(0.17, 0.43, halo) * Parts.x;
        float sheet = smoothstep(0.04, 0.42, field.r);
        float smoke = field.g * field.g * (3.0 - 2.0 * field.g);
        float clear = 1.0 - (1.0 - 0.92 * bloom) * (1.0 - 0.86 * sheet) * (1.0 - 0.82 * smoke);
        float pale = clamp(core + 0.92 * smoothstep(0.10, 0.46, field.r), 0.0, 1.0);
        vec3 tone = mix(ColorA.rgb, ColorB.rgb, pale);
        cover = 1.0 - pow(1.0 - min(clear, 0.97), power * 1.4);
        // never over the crosshair
        cover *= smoothstep(40.0, 190.0, length(pixel - 0.5 * size * 1080.0 / max(size.y, 1.0)));
        glow = tone * cover;
    }

    // the hand keeps its own look, only a little lighter, with a breath of the same smoke over it
    vec3 body = hand.rgb;
    if (hand.a > 0.0) {
        vec2 drift = pixel + vec2(noise(pixel / 60.0 - vec2(0.0, Motion.w * 0.5)) * 40.0, 0.0);
        vec2 veil = vec2(drift.x * 0.94 - drift.y * 0.34, drift.x * 0.34 + drift.y * 0.94);
        float thread = noise(veil / vec2(230.0, 64.0) - vec2(Motion.w * 0.10, Motion.w * 0.35)) * 2.0 - 1.0;
        float mist = exp(-thread * thread * 14.0) * smoothstep(0.25, 0.75, noise(drift / 130.0 + vec2(4.0, -Motion.w * 0.2)));
        body += (hand.a - body) * mix(ColorA.rgb, ColorB.rgb, 0.6) * min(power, 1.5) * Parts.z * (0.09 + 0.17 * mist);
    }
    fragColor = vec4(body + glow * (1.0 - hand.a), hand.a + cover * (1.0 - hand.a));
}
