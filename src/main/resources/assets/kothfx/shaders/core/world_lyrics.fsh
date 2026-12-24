#version 330

#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

// lit: over 1 where the word has been sung, under 0 where it has not. soft: 0 sharp, 1 out of focus.
// heat: 1 where the voice is, then cools to 0. light: the colour it glows in.
// layer: 0 the face, up to 0.94 the sides from front to back, 1 the shadow and light behind.
in vec2 place;
in float lit;
in float heat;
flat in vec4 tint;
flat in float soft;
flat in float layer;
flat in vec3 light;

out vec4 fragColor;

// The field is 0.5 on the outline and reaches 22 texels to each side of it.
float field(vec2 at) {
    return texture(Sampler0, at, -0.8).a;
}

void main() {
    float d = field(place);
    vec2 texel = 1.0 / vec2(textureSize(Sampler0, 0));
    float sung = smoothstep(0.0, 1.0, lit);
    float edge = clamp(0.75 * length(vec2(dFdx(d), dFdy(d))), 0.004, 0.3);
    float width = mix(edge, 0.42, soft);
    float line = mix(0.505, 0.478, sung);
    float ink = smoothstep(line - width, line + width, d) * mix(1.0, 0.8, soft);
    float warm = heat * sung;
    vec4 c;
    if (layer > 0.97) {
        // A quiet dark edge, a touch lower than the letters, keeps them readable against snow and sky.
        float under = field(place - vec2(0.0, 2.5) * texel);
        float shade = smoothstep(0.12, 0.56, under);
        shade = shade * shade * mix(0.42, 0.6, sung) * (1.0 - 0.6 * soft);
        // The light falls off softly outside the letters; added on top, it never darkens the world.
        float halo = smoothstep(0.0, 0.5, d);
        halo = halo * halo * sqrt(halo) * warm * 0.7;
        c = vec4(light * halo, shade * (1.0 - warm * 0.6) + halo * 0.2);
    } else if (layer > 0.03) {
        // The sides are in the shade of the face, darker to the back, and catch the light while it is hot.
        vec3 side = mix(tint.rgb * mix(0.62, 0.3, layer), light * mix(0.85, 0.4, layer), warm * 0.85);
        float body = ink * sung * (1.0 - soft);
        c = vec4(side * body, body);
    } else {
        // Not sung yet: an outline with a breath of fill. The voice fills it.
        float inner = smoothstep(0.572 - edge, 0.572 + edge, d);
        float hollow = ink * mix(mix(0.8, 0.24, inner), 0.5, min(1.0, soft * 3.0));
        float body = mix(hollow, ink, sung);
        // Light from above: the lower edges of a solid letter are a little darker.
        float slope = field(place + vec2(0.0, 1.6) * texel) - field(place - vec2(0.0, 1.6) * texel);
        float rim = clamp(slope * 9.0, -1.0, 1.0) * (1.0 - smoothstep(0.5, 0.64, d)) * (1.0 - soft) * sung;
        vec3 color = mix(tint.rgb, light, warm * 0.55) * (0.97 + 0.03 * rim + 0.2 * min(rim, 0.0) * (1.0 - warm));
        // The very front of the voice is the brightest.
        float front = lit - 0.5;
        color += light * exp(-front * front * 5.0) * heat * 0.35;
        c = vec4(min(color, vec3(1.0)) * body, body);
    }
    c *= tint.a * ColorModulator.a;
    if (max(c.a, max(c.r, max(c.g, c.b))) < 0.003) discard;
    fragColor = c;
}
