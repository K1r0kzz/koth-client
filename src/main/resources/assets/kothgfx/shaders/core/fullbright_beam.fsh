#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <kothgfx:fullbright.glsl>


layout(std140) uniform FullbrightBeams {
    vec4 BeamData[64 * 2];
};

uniform sampler2D DepthSampler;

flat in int beam;

out vec4 fragColor;

const int STEPS = 16;

void main() {
    vec4 tip = BeamData[beam * 2];
    vec4 look = BeamData[beam * 2 + 1];
    float height = tip.w, spread = look.w;

    ivec2 px = ivec2(gl_FragCoord.xy);
    vec2 ndc = (vec2(px) + 0.5) / FbScreen.xy * 2.0 - 1.0;
    float depth = texelFetch(DepthSampler, px, 0).r;
    vec4 p = FbInverse * vec4(ndc, depth * 2.0 - 1.0, 1.0);
    vec3 scene = p.xyz / p.w;
    float sceneDistance = length(scene);
    vec3 dir = scene / max(sceneDistance, 1.0e-4);
    if (depth >= 1.0) {
        sceneDistance = 1.0e5;
    }

    float radius = height * spread;
    vec3 lo = tip.xyz - vec3(radius, height, radius), hi = tip.xyz + vec3(radius, 0.0, radius);
    vec3 safe = mix(dir, vec3(1.0e-6), lessThan(abs(dir), vec3(1.0e-6)));
    vec3 inv = 1.0 / safe;
    vec3 a = lo * inv, b = hi * inv;
    vec3 first = min(a, b), last = max(a, b);
    float enter = max(max(first.x, first.y), max(first.z, 0.0));
    float leave = min(min(last.x, last.y), min(last.z, sceneDistance));
    if (leave <= enter) {
        discard;
    }

    float step = (leave - enter) / float(STEPS);
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float sum = 0.0;
    for (int i = 0; i < STEPS; i++) {
        float t = enter + (float(i) + jitter) * step;
        vec3 q = dir * t - tip.xyz;
        float down = -q.y;
        if (down <= 0.0 || down >= height) {
            continue;
        }
        float out_ = length(q.xz) / (down * spread);
        float side = 1.0 - smoothstep(0.25, 1.0, out_);
        float fall = 1.0 / (1.0 + down * down * 1.25);
        float start = smoothstep(0.05, 0.45, down);
        float end = 1.0 - smoothstep(height - 0.8, height, down);
        float near = smoothstep(0.3, 2.2, t);
        sum += side * fall * start * end * near;
    }
    float light = sum * step;

    vec3 middle = dir * (enter + leave) * 0.5;
    float fog = total_fog_value(fog_spherical_distance(middle), fog_cylindrical_distance(middle), FogEnvironmentalStart, FogEnvironmentalEnd,
        FogRenderDistanceStart, FogRenderDistanceEnd);
    vec3 colour = look.rgb * light * (1.0 - fog);
    if (colour.r + colour.g + colour.b <= 0.0) {
        discard;
    }
    fragColor = vec4(colour, 0.0);
}
