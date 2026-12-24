#version 330


uniform sampler2D DepthSampler;

float espScene() {
    vec2 ndc = gl_FragCoord.xy / EspScreen.xy * 2.0 - 1.0;
    float depth = texelFetch(DepthSampler, ivec2(gl_FragCoord.xy), 0).r;
    vec4 scene = EspInverse * vec4(ndc, depth * 2.0 - 1.0, 1.0);
    return length(scene.xyz / scene.w);
}

float espVisible(float away) {
    float soft = 0.04 + away * 0.004;
    float visible = clamp((espScene() - away) / soft + 1.0, 0.0, 1.0);
    return mix(EspRight.w, 1.0, visible);
}

vec3 espVivid(vec3 c) {
    float luma = dot(c, vec3(0.299, 0.587, 0.114));
    return clamp(mix(vec3(luma), c, 1.6), 0.0, 1.0);
}

vec4 espLight(vec3 tint, float solid, float light, float white) {
    solid = clamp(solid, 0.0, 1.0);
    light = min(light, 1.5);
    vec3 vivid = espVivid(tint);
    return vec4(mix(vivid, vec3(1.0), white) * solid, solid) + vec4(vivid * light, min(light * 0.8, 1.0)) * (1.0 - solid);
}

vec4 espFinish(vec4 result, vec3 world) {
    float fog = total_fog_value(fog_spherical_distance(world), fog_cylindrical_distance(world), FogEnvironmentalStart, FogEnvironmentalEnd,
        FogRenderDistanceStart, FogRenderDistanceEnd) * FogColor.a;
    result.a = clamp(result.a, 0.0, 1.0);
    result.rgb = mix(result.rgb, FogColor.rgb * result.a, fog);
    float dither = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    result.rgb = max(result.rgb + (dither - 0.5) / 255.0, 0.0);
    return result;
}

float espLine(float d, float halfWidth, float px) {
    float hw = halfWidth / px;
    return clamp(max(hw, 0.5) + 0.5 - abs(d) / px, 0.0, 1.0) * min(hw * 2.0, 1.0);
}

float espGlow(float d, float reach) {
    float x = max(d, 0.0) / max(reach, 1.0e-4);
    return (0.6 * exp(-x * x * 9.0) + 0.4 * exp(-x * 4.5)) * (1.0 - smoothstep(0.6, 1.0, x));
}

float espStar(vec2 p) {
    vec2 a = abs(p);
    float rays = exp(-a.x * 26.0) * exp(-a.y * 3.2) + exp(-a.y * 26.0) * exp(-a.x * 3.2);
    float core = exp(-dot(p, p) * 60.0);
    return rays * (1.0 - smoothstep(0.7, 1.0, max(a.x, a.y))) + core;
}
