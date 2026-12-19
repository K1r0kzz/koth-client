#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// place: position in the sprite, in radii. look: heat of the core, glow, half length of the streak (see HitParticleField).
in vec2 place;
flat in vec4 tint;
flat in vec3 light;
flat in vec3 look;
flat in int shape;

out vec4 fragColor;

float halo(float d, float edge) {
    float end = 1.0 / (1.0 + edge * edge);
    return max(0.0, (1.0 / (1.0 + d * d) - end) / (1.0 - end));
}

// Premultiplied; the body hides what is behind it, the halo mostly adds.
vec4 point(vec2 p) {
    float half_ = look.z, reach = 1.35 + 2.65 * look.y;
    // The streak is a capsule that thins towards its tail; +x is the front.
    float tail = half_ > 0.0 ? clamp((half_ - p.x) / (2.0 * half_ + 1.0), 0.0, 1.0) : 0.0;
    float d = length(vec2(max(abs(p.x) - half_, 0.0), p.y));
    float body = d / mix(1.0, 0.28, tail), soft = max(fwidth(body), 0.22);
    float cover = (1.0 - smoothstep(1.0 - soft, 1.0 + soft, body)) * mix(1.0, 0.12, tail * tail);
    float core = 1.0 - smoothstep(0.10, 0.82, body);
    vec3 hot = mix(light, vec3(1.0), 0.45 * look.x);
    vec3 colour = mix(tint.rgb, hot, core * look.x * (1.0 - 0.7 * tail));
    float glow = look.y * 0.62 * halo(d * 1.15, reach * 1.15) * mix(1.0, 0.25, tail);
    glow *= 1.0 - cover;
    return vec4(colour * cover + tint.rgb * glow, cover * 0.94 + glow * 0.30);
}

vec4 star(vec2 p) {
    vec2 a = abs(p), aa = fwidth(p);
    vec2 w = max(0.055 * (1.0 - a) * (1.0 - a), vec2(0.0)) + 0.35 * aa.yx;
    vec2 ray = exp(-a.yx * a.yx / (w * w)) * pow(max(1.0 - a, 0.0), vec2(1.6));
    float r = length(p), centre = exp(-r * r * 90.0), body = clamp(ray.x + ray.y + centre, 0.0, 1.0);
    float glow = look.y * 0.40 * halo(r * 4.5, 4.5) * (1.0 - body);
    vec3 hot = mix(light, vec3(1.0), 0.6 * look.x);
    vec3 colour = mix(tint.rgb, hot, clamp(body * 1.1 * (0.35 + look.x) + centre * 0.5, 0.0, 1.0));
    return vec4(colour * body + tint.rgb * glow, body * 0.85 + glow * 0.25);
}

// A kite of glass with a ridge: two facets, a clear inside, a bright rim.
vec4 shard(vec2 p) {
    float wide = p.x > -0.3 ? (1.0 - p.x) / 1.3 : (p.x + 1.0) / 0.7;
    float side = wide - abs(p.y), aa = max(fwidth(side), 1e-4);
    float inside = clamp(side / aa + 0.5, 0.0, 1.0);
    float rim = 1.0 - smoothstep(0.0, max(0.20, 1.6 * aa), side);
    float ridge = 1.0 - smoothstep(0.0, max(0.07, 1.2 * fwidth(p.y)), abs(p.y));
    float facet = p.y > 0.0 ? 1.0 : 0.45;
    vec3 hot = mix(light, vec3(1.0), 0.5);
    float shine = clamp(rim * 0.55 * (0.4 + 0.6 * facet) + ridge * 0.35 + look.x * (0.35 + 0.65 * facet), 0.0, 1.0);
    vec3 colour = mix(tint.rgb * (0.55 + 0.45 * facet), hot, shine);
    float cover = inside * mix(0.34, 0.95, shine);
    return vec4(colour * cover, cover * 0.9);
}

vec4 ring(vec2 p) {
    float r = length(p), d = abs(r - 1.0), line = look.z / 64.0, aa = fwidth(r);
    float body = 1.0 - smoothstep(max(line * 0.5 - aa * 0.5, 0.0), line * 0.5 + aa, d);
    float glow = look.y * 0.30 * halo(d / 0.05, 3.2) * (1.0 - body) * (r < 1.0 ? 1.0 : 0.5);
    vec3 colour = mix(tint.rgb, light, 0.35 + 0.65 * look.x);
    return vec4(colour * body + tint.rgb * glow, body * 0.8 + glow * 0.2);
}

void main() {
    vec4 c = shape == 0 ? point(place) : shape == 1 ? star(place) : shape == 2 ? shard(place) : ring(place);
    c *= tint.a * ColorModulator.a;
    if (c.a < 0.002) discard;
    fragColor = c;
}
