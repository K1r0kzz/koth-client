#version 150
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>
in vec3 Position;
in vec4 Color;
in vec2 UV0;
out vec4 tint;
out vec2 uv;
void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    // Sky depth: existing terrain always occludes the stars, even beyond our sky shell.
    gl_Position.z = gl_Position.w * 0.999999;
    tint = Color * ColorModulator;
    uv = UV0;
}
