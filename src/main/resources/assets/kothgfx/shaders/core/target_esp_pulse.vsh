#version 330

#moj_import <kothgfx:target_esp.glsl>


#define GLOW 0.13

out vec2 local;
out vec3 world;
flat out int mark;

void main() {
    mark = gl_VertexID / 6;
    vec2 corner = espCorner(gl_VertexID - mark * 6);
    vec4 body = espMark(mark, 0);
    vec4 radii = espMark(mark, 3);
    vec4 hit = espMark(mark, 6);
    float reach = max(max(max(radii.x, radii.y), max(radii.z, radii.w)), max(hit.x, hit.z * 6.5)) + GLOW + 0.03;
    local = corner * reach;
    world = espBillboard(body.xyz, local, 1.0);
    gl_Position = EspViewProj * vec4(world, 1.0);
}
