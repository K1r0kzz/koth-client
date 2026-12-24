#version 330

#moj_import <kothgfx:target_esp.glsl>
#moj_import <kothgfx:target_esp_helix.glsl>


flat out int mark;
flat out int strand;
flat out int piece;
flat out float focal;
flat out vec3 around[2 * AROUND + 2];

void main() {
    int perStrand = SEGMENTS * 6;
    int perMark = 2 * perStrand;
    mark = gl_VertexID / perMark;
    int v = gl_VertexID - mark * perMark;
    strand = v / perStrand;
    int j = v - strand * perStrand;
    piece = j / 6;
    vec2 corner = espCorner(j - piece * 6);
    focal = helixFocal();
    int last = helixGrown(mark);
    for (int m = 0; m < 2 * AROUND + 2; m++) {
        int i = piece - AROUND + m;
        around[m] = i >= 0 && i <= last + 1 ? helixPixel(mark, strand, i) : vec3(0.0, 0.0, -1.0);
    }
    vec3 a = around[AROUND];
    vec3 b = around[AROUND + 1];
    if (piece > last || min(a.z, b.z) < HELIX_NEAR) {
        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
        return;
    }
    vec4 form = espMark(mark, 4);
    float reach = (form.x * 2.2 + form.y) * focal / min(a.z, b.z) + 1.5;
    vec2 ab = b.xy - a.xy;
    float len = length(ab);
    vec2 along = len > 1.0e-3 ? ab / len : vec2(1.0, 0.0);
    vec2 across = vec2(-along.y, along.x);
    float back = len < 1.0 ? reach : 0.0;
    vec2 pixel = (corner.x < 0.0 ? a.xy - along * back : b.xy + along * reach) + across * (corner.y * reach);
    gl_Position = vec4(pixel / EspScreen.xy * 2.0 - 1.0, 0.0, 1.0);
}
