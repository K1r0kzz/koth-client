#version 330

#moj_import <kothgfx:cave_light.glsl>


uniform sampler2D DepthSampler;
uniform sampler2D HazeSampler;
uniform sampler2D ReachSampler;
#ifdef MASKED
uniform sampler2D HandMaskSampler;
#endif

out vec4 fragColor;

void main() {
#ifdef MASKED
    if (texelFetch(HandMaskSampler, ivec2(gl_FragCoord.xy), 0).r > 0.5) {
        discard;
    }
#endif
    vec2 at = gl_FragCoord.xy / ClScreen.xy;
    vec2 p = at * ClScreen.zw - 0.5;
    ivec2 base = ivec2(floor(p));
    vec2 f = fract(p);
    ivec2 most = ivec2(ClScreen.zw) - 1;
    float own = cl_pack(cl_away(texelFetch(DepthSampler, ivec2(gl_FragCoord.xy), 0).r, at));
    vec4 sum = vec4(0.0);
    float weights = 0.0;
    for (int i = 0; i < 4; i++) {
        ivec2 o = ivec2(i & 1, i >> 1);
        ivec2 texel = clamp(base + o, ivec2(0), most);
        float w = (o.x == 1 ? f.x : 1.0 - f.x) * (o.y == 1 ? f.y : 1.0 - f.y);
        float off = abs(texelFetch(ReachSampler, texel, 0).r - own) / max(1.0 - own, 0.01);
        w = w / (1.0 + 60.0 * off * off) + 1.0e-5;
        sum += texelFetch(HazeSampler, texel, 0) * w;
        weights += w;
    }
    float day = ClWater.w;
    vec4 light = sum / weights * (0.5 + ClLook.x) * (1.0 + 2.4 * day);
    float strongest = max(light.a, max(light.r, max(light.g, light.b)));
    if (strongest <= 0.002) {
        discard;
    }
    float limit = min(0.2 + 0.62 * ClLook.x + 0.2 * day, 0.95);
    light *= limit * (1.0 - exp(-strongest / limit)) / strongest;
    fragColor = light;
}
