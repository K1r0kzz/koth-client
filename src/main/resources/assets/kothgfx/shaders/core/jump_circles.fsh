#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <kothgfx:jump_circles.glsl>


uniform sampler2D DepthSampler;

in vec2 local;
in vec3 world;
flat in int ring;

out vec4 fragColor;

const float TAU = 6.28318530718;

vec3 paletteAt(float turns) {
    float a = turns * TAU;
    vec3 w = max(vec3(cos(a), cos(a - TAU / 3.0), cos(a + TAU / 3.0)), 0.0);
    w *= w * vec3(1.0, 1.0, 0.75);
    return (CircleFirst.rgb * w.x + CircleSecond.rgb * w.y + CircleAccent.rgb * w.z) / (w.x + w.y + w.z);
}

float visibility(float away) {
    vec2 ndc = gl_FragCoord.xy / CircleScreen.xy * 2.0 - 1.0;
    float depth = texelFetch(DepthSampler, ivec2(gl_FragCoord.xy), 0).r;
    vec4 scene = CircleInverse * vec4(ndc, depth * 2.0 - 1.0, 1.0);
    float sceneDistance = length(scene.xyz / scene.w);
    float soft = 0.05 + away * 0.004;
    return clamp((sceneDistance - away) / soft + 1.0, 0.0, 1.0);
}

void main() {
    vec4 centre = CircleRings[ring * 2];
    vec4 look = CircleRings[ring * 2 + 1];
    float radius = centre.w;
    float halfWidth = look.x;
    float age = look.z;
    float reach = CircleScreen.w;

    float r = length(local);
    float d = r - radius;
    float px = max(fwidth(r), 1.0e-5);

    float hw = halfWidth / px;
    float line = clamp(max(hw, 0.5) + 0.5 - abs(d) / px, 0.0, 1.0) * min(hw * 2.0, 1.0);

    float x = max(abs(d) - halfWidth, 0.0) / reach;
    float glow = (0.6 * exp(-x * x * 9.0) + 0.4 * exp(-x * 4.5)) * (1.0 - smoothstep(0.6, 1.0, x)) * CircleFirst.w;

    float inside = max(-d - halfWidth, 0.0) / max(radius * 0.3, 1.0e-3);
    float wake = d < 0.0 ? pow(max(1.0 - inside, 0.0), 2.0) * (1.0 - age) * (1.0 - age) : 0.0;

    vec3 tint = paletteAt(atan(local.y, local.x) / TAU + look.w);
    float lineAlpha = line * 0.95;
    float light = glow + wake * 0.7;
    vec4 result = vec4(mix(tint, vec3(1.0), 0.3) * lineAlpha, lineAlpha) + vec4(tint * light, light * 0.55) * (1.0 - lineAlpha);

    float away = length(world);
    result *= look.y * visibility(away);
    if (result.a <= 0.0 && result.r + result.g + result.b <= 0.0) {
        discard;
    }

    float fog = total_fog_value(fog_spherical_distance(world), fog_cylindrical_distance(world), FogEnvironmentalStart, FogEnvironmentalEnd,
        FogRenderDistanceStart, FogRenderDistanceEnd) * FogColor.a;
    result.rgb = mix(result.rgb, FogColor.rgb * result.a, fog);

    float dither = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    result.rgb = max(result.rgb + (dither - 0.5) / 255.0, 0.0);
    fragColor = result;
}
