#version 330

#moj_import <kothgfx:home.glsl>

out vec3 vRay;

void main() {
    vec2 ndc = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2) * 2.0 - 1.0;
    gl_Position = vec4(ndc, 0.0, 1.0);
    vec4 near = InvViewProj * vec4(ndc, -1.0, 1.0);
    vec4 far = InvViewProj * vec4(ndc, 1.0, 1.0);
    vRay = far.xyz / far.w - near.xyz / near.w;
}
