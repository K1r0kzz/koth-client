#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <kothgfx:haze.glsl>


uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;
uniform sampler2D HazeSampler;
#ifdef CREATURES
uniform sampler2D TerrainDepthSampler;
uniform sampler2D OpaqueDepthSampler;
#endif
#ifdef MASKED
uniform sampler2D HandMaskSampler;
#endif

out vec4 fragColor;

void main() {
    ivec2 p = ivec2(gl_FragCoord.xy);
    vec3 scene = texelFetch(SceneSampler, p, 0).rgb;
#ifdef MASKED
    if (texelFetch(HandMaskSampler, p, 0).r > 0.5) {
        fragColor = vec4(scene, 1.0);
        return;
    }
#endif
    float depth = texelFetch(DepthSampler, p, 0).r;
    bool sky = depth >= 0.999999;
    vec2 uv = (vec2(p) + 0.5) / HazeScreen.xy;
    vec3 rel = hazePosition(uv, sky ? 0.9999 : depth);
    float distance = length(rel);
    vec3 dir = rel / max(distance, 1.0e-4);
    float end = hazeEnd(dir, distance, sky);

    float keep = 1.0;
    if (sky) {
        keep = (1.0 - HazeDepth.w) * (1.0 - 0.65 * smoothstep(0.04, 0.55, dir.y));
    } else if (HazeDepth.w > 0.0) {
        float fog = total_fog_value(fog_spherical_distance(rel), fog_cylindrical_distance(rel), FogEnvironmentalStart, FogEnvironmentalEnd,
            FogRenderDistanceStart, FogRenderDistanceEnd);
        keep = 1.0 - fog * HazeDepth.w;
    }
    int debug = int(HazeScreen.w + 0.5);
    if ((keep <= 0.001 || end <= HazeReach.x) && debug == 0) {
        fragColor = vec4(scene, 1.0);
        return;
    }

    vec2 h = vec2(p) * 0.5;
    ivec2 b = ivec2(floor(h));
    vec2 f = h - vec2(b);
    ivec2 grid = ivec2((HazeScreen.xy + 1.0) * 0.5);
    ivec2 last = ivec2(HazeScreen.xy) - 1;
    float linear = hazeLinear(depth);
    vec4 sum = vec4(0.0);
    float total = 0.0;
    float best = 1.0e9;
    for (int j = 0; j <= 1; j++) {
        for (int i = 0; i <= 1; i++) {
            float w = (i == 0 ? 1.0 - f.x : f.x) * (j == 0 ? 1.0 - f.y : f.y);
            if (w <= 0.0) {
                continue;
            }
            ivec2 q = min(b + ivec2(i, j), grid - 1);
            float qDepth = texelFetch(DepthSampler, min(q * 2, last), 0).r;
            float off = sky ? (qDepth >= 0.999999 ? 0.0 : 1.0) : abs(hazeLinear(qDepth) - linear) / max(linear, 0.5);
            best = min(best, off);
            w *= exp(-off * off * 600.0);
            sum += texelFetch(HazeSampler, q, 0) * w;
            total += w;
        }
    }
    vec3 own;
    float hidden;
    bool alone = best > 0.08 || total < 1.0e-3;
    if (alone) {
        vec4 haze = hazeMarch(dir, end, 4);
        hidden = 1.0 - haze.a;
        own = haze.rgb / max(hidden, 1.0e-4);
    } else {
        vec4 haze = sum / total;
        own = haze.rgb;
        hidden = haze.a;
    }

    float c = dot(dir, HazeSunDir.xyz);
    vec3 glow = HazeSun.rgb * (HazeSun.w * hazePhase(c, 0.82) + (1.0 - HazeSun.w) * hazePhase(c, 0.35)) * hidden;

#ifdef CREATURES
    if (!sky && HazeCreatures.y > 0.5) {
        float terrain = texelFetch(TerrainDepthSampler, p, 0).r;
        float opaque = texelFetch(OpaqueDepthSampler, p, 0).r;
        if (abs(depth - opaque) < 1.0e-7 && opaque < terrain - 1.0e-6) {
            keep *= 1.0 - 0.8 * HazeCreatures.x;
        }
    }
#endif

    if (debug == 1) {
        fragColor = vec4(vec3(hidden), 1.0);
        return;
    } else if (debug == 2) {
        fragColor = vec4(own, 1.0);
        return;
    } else if (debug == 3) {
        fragColor = vec4(vec3(keep), 1.0);
        return;
    } else if (debug == 4) {
        fragColor = vec4(alone ? 1.0 : 0.0, hidden, 0.0, 1.0);
        return;
    } else if (debug == 5) {
        fragColor = vec4(glow, 1.0);
        return;
    }
    vec3 hazed = sqrt(scene * scene * (1.0 - hidden) + own * own * hidden) + glow;
    float grain = (hazeDither(gl_FragCoord.xy) - 0.5) / 255.0 * step(0.002, hidden);
    vec3 result = mix(scene, hazed, keep) + grain;
    fragColor = vec4(clamp(result, 0.0, 1.0), 1.0);
}
