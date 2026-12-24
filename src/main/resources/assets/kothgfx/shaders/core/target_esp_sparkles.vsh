#version 330

#moj_import <kothgfx:target_esp.glsl>


#define SPARKLES 12

out vec2 local;
out vec3 world;
flat out int mark;
flat out int sparkle;

void main() {
    int perMark = SPARKLES * 6;
    mark = gl_VertexID / perMark;
    int v = gl_VertexID - mark * perMark;
    sparkle = v / 6;
    vec4 at = espMark(mark, 3 + sparkle);
    local = espCorner(v - sparkle * 6) * 1.3;
    world = espBillboard(at.xyz, local, at.w);
    gl_Position = EspViewProj * vec4(world, 1.0);
}
