#version 330

#moj_import <kothgfx:target_esp.glsl>


#define MARGIN 1.35

out vec2 local;
out vec3 world;
flat out int mark;

void main() {
    mark = gl_VertexID / 6;
    vec2 corner = espCorner(gl_VertexID - mark * 6);
    vec4 body = espMark(mark, 0);
    vec4 reticle = espMark(mark, 3);
    local = corner * MARGIN;
    world = espBillboard(body.xyz, local, reticle.w);
    gl_Position = EspViewProj * vec4(world, 1.0);
}
