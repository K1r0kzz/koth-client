#version 150
uniform sampler2D Sampler0;
in vec4 tint;
in vec2 uv;
out vec4 fragColor;
void main() {
    vec4 artwork = texture(Sampler0, uv) * tint;
    if (artwork.a < .008) discard;
    fragColor = artwork;
}
