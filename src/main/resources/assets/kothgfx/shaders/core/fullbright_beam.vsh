#version 330

#moj_import <kothgfx:fullbright.glsl>


layout(std140) uniform FullbrightBeams {
    vec4 BeamData[64 * 2];
};

flat out int beam;

void main() {
    beam = gl_VertexID / 6;
    int i = gl_VertexID % 6;
    vec4 tip = BeamData[beam * 2];
    float height = tip.w;
    float radius = height * BeamData[beam * 2 + 1].w;
    vec2 lo = vec2(1.0e9), hi = vec2(-1.0e9);
    bool near = false;
    for (int k = 0; k < 8; k++) {
        vec3 p = tip.xyz + vec3((k & 1) == 0 ? -radius : radius, (k & 2) == 0 ? 0.0 : -height, (k & 4) == 0 ? -radius : radius);
        vec4 clip = FbViewProj * vec4(p, 1.0);
        if (clip.w < 0.1) {
            near = true;
            break;
        }
        vec2 ndc = clip.xy / clip.w;
        lo = min(lo, ndc);
        hi = max(hi, ndc);
    }
    if (near) {
        lo = vec2(-1.0);
        hi = vec2(1.0);
    }
    lo = clamp(lo, vec2(-1.0), vec2(1.0));
    hi = clamp(hi, vec2(-1.0), vec2(1.0));
    vec2 corner = vec2(i == 1 || i == 2 || i == 4 ? hi.x : lo.x, i == 2 || i == 4 || i == 5 ? hi.y : lo.y);
    gl_Position = vec4(corner, 0.0, 1.0);
}
