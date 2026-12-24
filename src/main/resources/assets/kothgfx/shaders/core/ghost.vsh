#version 330

#moj_import <kothgfx:ghost.glsl>


in vec3 Position;
in vec2 UV0;
in vec3 Normal;
in vec4 Color;

out vec3 position;
out vec2 texCoord0;
out vec3 normal;
flat out int ghost;
flat out float age;

void main() {
    ghost = int(Color.r * 255.0 + 0.5);
    vec3 p = Position;
#ifdef MOTION
    vec4 moment = GhostTrail[ghost * TRAIL + gl_InstanceID];
    p += moment.xyz;
    age = moment.w;
#else
    age = 0.0;
#endif
    position = p;
    gl_Position = GhostClip * vec4(p, 1.0);
    texCoord0 = UV0;
    normal = Normal;
}
