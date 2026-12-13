#version 330

uniform sampler2D InSampler;

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 inputSize = vec2(textureSize(InSampler, 0));
    vec2 outputSize = vec2(1280.0, 720.0);
    vec2 fitted = inputSize * min(outputSize.x / inputSize.x, outputSize.y / inputSize.y);
    vec2 uv = (texCoord - 0.5) * outputSize / fitted + 0.5;
    if (any(lessThan(uv, vec2(0.0))) || any(greaterThan(uv, vec2(1.0)))) {
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }
    // OpenGL reads bottom-up and the raw video encoder reads top-down.
    fragColor = vec4(texture(InSampler, vec2(uv.x, 1.0 - uv.y)).rgb, 1.0);
}
