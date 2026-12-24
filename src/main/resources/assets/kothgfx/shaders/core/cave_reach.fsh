#version 330

#moj_import <kothgfx:cave_light.glsl>


uniform sampler2D DepthSampler;

out vec4 fragColor;

void main() {
    vec2 at = gl_FragCoord.xy / ClScreen.zw;
    float depth = texelFetch(DepthSampler, ivec2(at * ClScreen.xy), 0).r;
    gl_FragDepth = min(cl_pack(cl_away(depth, at)), 0.99999);
    fragColor = vec4(0.0);
}
