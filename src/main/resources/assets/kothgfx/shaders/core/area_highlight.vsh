#version 330

#moj_import <kothgfx:area_highlight.glsl>

void main() {
    int i = gl_VertexID % 6;
    vec2 corner = vec2(i == 1 || i == 2 || i == 4 ? AreaRect.z : AreaRect.x, i == 2 || i == 4 || i == 5 ? AreaRect.w : AreaRect.y);
    gl_Position = vec4(corner, 0.0, 1.0);
}
