#version 330

#moj_import <kothgfx:sky.glsl>

out vec3 vRay;

void main() {
    vec2 ndc = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2) * 2.0 - 1.0;
    gl_Position = vec4(ndc, 0.0, 1.0);
    vRay = mat3(SkyRays) * vec3(ndc, 1.0);
}
