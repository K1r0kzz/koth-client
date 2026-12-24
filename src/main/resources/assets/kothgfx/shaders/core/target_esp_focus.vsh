#version 330

#moj_import <kothgfx:target_esp.glsl>


out vec2 local;
out vec3 world;
flat out int mark;

void main() {
    mark = gl_VertexID / 6;
    vec2 corner = espCorner(gl_VertexID - mark * 6);
    vec4 body = espMark(mark, 0);
    vec4 frame = espMark(mark, 3);
    vec4 line = espMark(mark, 4);
    local = corner * (frame.xy + line.y + line.z);
    world = body.xyz + EspRight.xyz * local.x + EspUp.xyz * local.y;
    gl_Position = EspViewProj * vec4(world, 1.0);
}
