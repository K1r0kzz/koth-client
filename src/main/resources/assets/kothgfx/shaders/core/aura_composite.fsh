#version 330


uniform sampler2D LayerSampler;

out vec4 fragColor;

void main() {
    vec4 aura = texelFetch(LayerSampler, ivec2(gl_FragCoord.xy), 0);
    if (aura.a <= 0.0 && aura.r + aura.g + aura.b <= 0.0) {
        discard;
    }
    fragColor = aura;
}
