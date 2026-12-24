#version 330


uniform sampler2D InSampler;

layout(std140) uniform BlurInfo {
    vec4 BlurParams;
};

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec2 hp = BlurParams.xy * BlurParams.z;
    vec4 sum = texture(InSampler, texCoord) * 4.0;
    sum += texture(InSampler, texCoord - hp);
    sum += texture(InSampler, texCoord + hp);
    sum += texture(InSampler, texCoord + vec2(hp.x, -hp.y));
    sum += texture(InSampler, texCoord - vec2(hp.x, -hp.y));
    fragColor = vec4((sum / 8.0).rgb, 1.0);
}
