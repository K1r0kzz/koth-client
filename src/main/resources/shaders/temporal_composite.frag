#version 330 core

uniform sampler2D uTex;
in vec2 vUv;
out vec4 fragColor;

void main() {
    vec4 c = texture(uTex, vUv);
    if (c.a <= 0.003) discard;
    fragColor = c;
}
