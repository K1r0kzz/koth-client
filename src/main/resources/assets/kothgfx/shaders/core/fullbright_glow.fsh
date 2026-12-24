#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <kothgfx:fullbright.glsl>


layout(std140) uniform FullbrightGlows {
    vec4 GlowData[256 * 2];
};

uniform sampler2D DepthSampler;

in vec2 corner;
in vec3 world;
flat in int glow;

out vec4 fragColor;

void main() {
    vec4 head = GlowData[glow * 2];
    vec4 look = GlowData[glow * 2 + 1];
    float r = length(corner);
    if (r >= 1.0) {
        discard;
    }
    float halo = exp(-r * r * 4.5) * (1.0 - smoothstep(0.6, 1.0, r));
    float core = exp(-(r * r) / max(look.w * look.w, 1.0e-4));
    float light = halo * 0.5 + core * 0.75;

    vec2 ndc = gl_FragCoord.xy / FbScreen.xy * 2.0 - 1.0;
    float depth = texelFetch(DepthSampler, ivec2(gl_FragCoord.xy), 0).r;
    vec4 scene = FbInverse * vec4(ndc, depth * 2.0 - 1.0, 1.0);
    float sceneDistance = depth >= 1.0 ? 1.0e6 : length(scene.xyz / scene.w);
    float soft = head.w * 0.55;
    float seen = clamp((sceneDistance - (length(head.xyz) - soft)) / soft, 0.0, 1.0);

    float fog = total_fog_value(fog_spherical_distance(head.xyz), fog_cylindrical_distance(head.xyz), FogEnvironmentalStart, FogEnvironmentalEnd,
        FogRenderDistanceStart, FogRenderDistanceEnd);
    vec3 colour = look.rgb * light * seen * (1.0 - fog);
    if (colour.r + colour.g + colour.b <= 0.0) {
        discard;
    }
    fragColor = vec4(colour, 0.0);
}
