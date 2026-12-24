#version 330


uniform sampler2D HaloSampler;

in vec2 uv;

out vec4 fragColor;

void main() {
#ifdef SOURCE
    ivec2 full = textureSize(HaloSampler, 0);
    ivec2 base = ivec2(gl_FragCoord.xy) * 4;
    vec2 light = vec2(0.0);
    for (int i = 0; i < 4; i++) {
        ivec2 at = min(base + ivec2(1 + 2 * (i & 1), 1 + 2 * (i >> 1)), full - 1);
        vec4 x = texelFetch(HaloSampler, at, 0);
        light += min(vec2(1.0 - x.r, 1.0 - x.a), 0.55) * 0.25;
    }
    fragColor = vec4(light, 0.0, 1.0);
#else
    vec2 texel = 1.0 / vec2(textureSize(HaloSampler, 0));
#ifdef BLUR_X
    vec2 step = vec2(texel.x, 0.0);
#else
    vec2 step = vec2(0.0, texel.y);
#endif
    vec4 sum = vec4(0.0);
    float total = 0.0;
    for (int i = -6; i <= 6; i++) {
        float w = exp(-float(i * i) / (2.0 * 2.6 * 2.6));
        sum += texture(HaloSampler, uv + step * float(i)) * w;
        total += w;
    }
    fragColor = sum / total;
#endif
}
