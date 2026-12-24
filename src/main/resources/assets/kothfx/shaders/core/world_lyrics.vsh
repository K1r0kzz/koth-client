#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec2 UV0;
in vec4 Color;
in ivec2 UV1;
in ivec2 UV2;

out vec2 place;
out float lit;
flat out vec4 tint;
flat out float soft;
out float heat;
// 0 the face of the letters, then their sides from front to back, 1 the shadow and light behind them.
flat out float layer;
flat out vec3 light;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    place = UV0;
    tint = Color;
    layer = float(UV1.x / 2000) / 15.0;
    soft = float(UV1.x % 2000) / 1000.0;
    lit = float(UV1.y) / 400.0;
    heat = float(UV2.x) / 1000.0;
    // Red 5, green 6 and blue 5 bits in one signed short.
    int c = UV2.y & 0xFFFF;
    light = vec3(float(c >> 11), float((c >> 5) & 63) * 31.0 / 63.0, float(c & 31)) / 31.0;
}
