#version 330

// The memory of the hand aura, half resolution.
// r = trail: where the hand and its item were a moment ago. g = smoke: cold wisps that rise from the outline.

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

// What was there before, softened a little: the same softness after a second at any frame rate.
vec4 earlier(vec2 at, vec2 soft) {
    return (texture(TrailSampler, at + soft) + texture(TrailSampler, at - soft)
          + texture(TrailSampler, at + vec2(soft.x, -soft.y)) + texture(TrailSampler, at + vec2(-soft.x, soft.y))) * 0.25;
}

void main() {
    vec2 size = vec2(textureSize(CaptureSampler, 0));
    float unit = 1080.0 / max(size.y, 1.0);      // everything below is in pixels of a 1080p screen
    vec2 toUv = 1.0 / (size * unit);
    vec2 pixel = texCoord / toUv;
    float dt = clamp(Flow.z, 0.0005, 0.05);
    float time = Motion.w;

    // turning the view leaves light behind, although the hand stays almost still on the screen
    vec2 lag = Motion.xy * 1080.0 * 0.62;
    lag *= 1500.0 / (1500.0 + length(lag));
    vec2 soft = toUv * sqrt(dt) * 17.0;

    // trail: copies of the silhouette, set down at short intervals; each stays where it was and fades from pale to the colour
    float trail = 0.0;
    if (Flow.x > 0.0) {
        // walking and running only sway the hand: there the light goes out at once, a swing or a turn keeps its copies
        float keep = Flow.x * mix(0.18, 1.0, smoothstep(0.9, 2.0, length(Motion.xy)));
        float copy = texture(CaptureSampler, texCoord).a * Flow.w;
        trail = max(earlier(texCoord + lag * dt * toUv, soft).r * exp2(-dt / keep) - dt * 0.12, copy);
    }

    // smoke: rises slowly and sways; slow patches of the noise decide where a wisp climbs higher
    float sway = noise(vec2(pixel.x / 90.0, pixel.y / 70.0 - time * 0.9)) - 0.5;
    vec2 rise = vec2(sway * 70.0, 120.0) * Flow.y;
    float tall = smoothstep(0.42, 0.76, noise(vec2(pixel.x / 72.0 + time * 0.10, pixel.y / 210.0 - time * 0.42)));
    float calm = Flow.x > 0.0 ? 0.0 : Motion.z;   // without trails a moving hand leaves no smoke behind either
    float life = mix(0.06, 0.66, tall) / max(Flow.y, 0.25) * (1.0 - 0.90 * Motion.z) * (1.0 - 0.9 * calm);
    float halo = texture(HaloSampler, texCoord).a;
    float source = smoothstep(0.12, 0.46, halo) * (0.55 + 0.45 * tall) * (1.0 - 0.45 * Motion.z) * (1.0 - calm);
    float smoke = max(earlier(texCoord - (rise - lag * step(0.001, Flow.x)) * dt * toUv, soft * 1.5).g * exp2(-dt / life) - dt * 0.05, source) * Parts.y;

    // 8 bits per channel: without a little noise the last steps of the fade would never go away
    vec2 next = vec2(trail, smoke);
    next += (hash(gl_FragCoord.xy + fract(time * 7.13) * 513.0) - 0.5) / 255.0 * step(0.002, next);
    fragColor = vec4(clamp(next, 0.0, 1.0), 0.0, 1.0);
}
