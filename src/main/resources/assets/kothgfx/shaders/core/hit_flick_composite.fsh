#version 330


uniform sampler2D LayerSampler;

out vec4 fragColor;

void main() {
    vec4 light = texelFetch(LayerSampler, ivec2(gl_FragCoord.xy), 0);
    if (light.a <= 0.0 && light.r + light.g + light.b <= 0.0) {
        discard;
    }
    fragColor = light;
}
