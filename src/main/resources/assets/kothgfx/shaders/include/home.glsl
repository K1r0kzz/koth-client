#version 330

layout(std140) uniform HomeFrame {
    mat4 ViewProj;
    mat4 InvViewProj;
    vec4 Camera;
    vec4 FogRange;
    vec4 FogColor;
    vec4 Light;
    vec4 Ambient;
    vec4 SkyTop;
    vec4 SkyHorizon;
    vec4 Glow;
    vec4 SunDir;
    vec4 MoonDir;
    vec4 SunUv;
    vec4 MoonUv;
    vec4 CamRight;
    vec4 CamUp;
    vec4 CloudColor;
};

vec3 homeSky(vec3 d) {
    float up = d.y;
    vec3 col = mix(SkyHorizon.rgb, SkyTop.rgb, smoothstep(0.0, 0.62, up));
    col = mix(FogColor.rgb, col, smoothstep(-0.14, 0.03, up));
    float s = max(dot(d, normalize(SunDir.xyz)), 0.0);
    float low = 1.0 - smoothstep(-0.08, 0.5, up);
    col += Glow.rgb * Glow.a * (pow(s, 4.0) * 0.55 + pow(s, 24.0) * 0.45) * low;
    return col;
}
