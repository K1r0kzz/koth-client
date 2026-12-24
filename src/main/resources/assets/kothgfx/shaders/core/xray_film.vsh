#version 330

#moj_import <kothgfx:xray.glsl>


invariant gl_Position;

in vec3 Position;
in vec2 UV0;
in vec4 Color;
in vec3 Normal;

out vec2 texCoord0;
out vec3 world;
out vec3 normal;
flat out int body;
flat out int material;

void main() {
    world = Position;
    gl_Position = XRayViewProj * vec4(Position, 1.0);
    texCoord0 = UV0;
    normal = Normal;
    body = int(Color.r * 255.0 + 0.5);
    material = int(Color.g * 255.0 + 0.5);
}
