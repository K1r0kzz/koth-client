#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec2 UV0;
in vec4 Color;
in ivec2 UV1;
in ivec2 UV2;

out vec2 place;
flat out vec4 tint;
flat out vec3 light;
flat out vec3 look;
flat out int shape;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    place = UV0;
    tint = Color;
    light = vec3(UV1.x & 255, (UV1.x >> 8) & 255, UV1.y & 255) / 255.0;
    shape = (UV1.y >> 8) & 255;
    look = vec3(float(UV2.x & 255) / 255.0, float((UV2.x >> 8) & 127) / 127.0, float(UV2.y) / 128.0);
}
