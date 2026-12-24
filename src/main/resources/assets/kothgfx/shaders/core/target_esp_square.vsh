#version 330

#moj_import <kothgfx:target_esp.glsl>


#define MARGIN 1.45

out vec2 local;
out vec3 world;
flat out int mark;

void main() {
    mark = gl_VertexID / 6;
    vec2 corner = espCorner(gl_VertexID - mark * 6);
    vec4 body = espMark(mark, 0);
    vec4 square = espMark(mark, 3);
    local = corner * MARGIN;
    float c = cos(square.x);
    float s = sin(square.x);
    world = espBillboard(body.xyz, vec2(c * local.x - s * local.y, s * local.x + c * local.y), square.w);
    gl_Position = EspViewProj * vec4(world, 1.0);
}
