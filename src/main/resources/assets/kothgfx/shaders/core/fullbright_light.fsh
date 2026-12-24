#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <kothgfx:fullbright.glsl>
#moj_import <kothgfx:fullbright_field.glsl>


uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;

out vec4 fragColor;

vec3 positionAt(ivec2 px) {
    px = clamp(px, ivec2(0), ivec2(FbScreen.xy) - 1);
    float depth = texelFetch(DepthSampler, px, 0).r;
    vec2 ndc = (vec2(px) + 0.5) / FbScreen.xy * 2.0 - 1.0;
    vec4 p = FbInverse * vec4(ndc, depth * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

void main() {
    ivec2 px = ivec2(gl_FragCoord.xy);
    float depth = texelFetch(DepthSampler, px, 0).r;
    if (depth >= 1.0) {
        discard;
    }
    vec3 pos = positionAt(px);
    vec3 l = positionAt(px - ivec2(1, 0));
    vec3 r = positionAt(px + ivec2(1, 0));
    vec3 d = positionAt(px - ivec2(0, 1));
    vec3 u = positionAt(px + ivec2(0, 1));
    vec3 dx = dot(r - pos, r - pos) < dot(pos - l, pos - l) ? r - pos : pos - l;
    vec3 dy = dot(u - pos, u - pos) < dot(pos - d, pos - d) ? u - pos : pos - d;
    vec3 n = cross(dx, dy);
    n = dot(n, n) > 1.0e-12 ? normalize(n) : -normalize(pos);
    if (dot(n, pos) > 0.0) {
        n = -n;
    }
    vec3 an = abs(n);
    float most = max(an.x, max(an.y, an.z));
    if (most > 0.92) {
        n = step(vec3(most), an) * sign(n);
    }

    vec2 lamps;
    vec3 current;
    fb_light(pos + n * 0.5, lamps, current);
    float lamp = 1.0 - (1.0 - lamps.x) * (1.0 - lamps.y);
    if (lamp < 0.003) {
        discard;
    }
    vec3 add = (FbStreet.rgb * lamps.x + FbCave.rgb * lamps.y) * FbStreet.w;
    vec3 scene = texelFetch(SceneSampler, px, 0).rgb;
    vec3 surface = min(scene / max(current, vec3(0.06)), vec3(1.25));
    vec3 lit = scene + surface * add;
    float top = max(lit.r, max(lit.g, lit.b));
    if (top > 0.8) {
        lit *= (0.8 + 0.2 * (1.0 - exp((0.8 - top) / 0.2))) / top;
    }
    float fog = total_fog_value(fog_spherical_distance(pos), fog_cylindrical_distance(pos), FogEnvironmentalStart, FogEnvironmentalEnd,
        FogRenderDistanceStart, FogRenderDistanceEnd);
    fragColor = vec4(mix(lit, scene, fog), 1.0);
}
