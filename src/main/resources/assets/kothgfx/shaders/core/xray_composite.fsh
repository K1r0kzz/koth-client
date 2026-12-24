#version 330

#moj_import <kothgfx:xray.glsl>


uniform sampler2D AccumSampler;
uniform sampler2D HaloSampler;
#ifdef HAND
uniform sampler2D HandMaskSampler;
#endif

in vec2 uv;

out vec4 fragColor;

float filmAt(ivec2 px) {
    vec4 x = texelFetch(AccumSampler, clamp(px, ivec2(0), ivec2(XRayScreen.xy) - 1), 0);
    return max(1.0 - x.g, 1.0 - x.b);
}

void main() {
    ivec2 px = ivec2(gl_FragCoord.xy);
    vec4 held = texelFetch(AccumSampler, px, 0);
    float bone = 1.0 - held.r;
    float film = 1.0 - held.g;
    float metal = 1.0 - held.b;
    float ghost = 1.0 - held.a;
    vec2 halo = texture(HaloSampler, uv).rg;
    float glowSetting = XRayLook.y;
    int style = int(XRayLook.x + 0.5);

    vec3 first = XRayFirst.rgb, second = XRaySecond.rgb;
    vec3 glow = xrayVivid(second) * halo.r * glowSetting * (style == 0 ? 0.95 : 1.6);
    vec3 behind = xrayVivid(first) * (ghost * 0.5 + halo.g * glowSetting * 0.8);
    vec3 rgb;
    float alpha;
    if (style == 0) {
        float body = max(film, metal);
        float cover = clamp(body * 5.0, 0.0, 1.0);
        float rim = 0.0;
        if (cover > 0.0) {
            float s = max(1.0, floor(XRayScreen.w * 1.5 + 0.5));
            float around = min(min(filmAt(px + ivec2(int(s), 0)), filmAt(px - ivec2(int(s), 0))),
                min(filmAt(px + ivec2(0, int(s))), filmAt(px - ivec2(0, int(s)))));
            rim = clamp((body - around) * 1.6, 0.0, 1.0);
        }
        vec3 deep = second * 0.12 + vec3(0.004, 0.002, 0.03);
        float thick = smoothstep(0.55, 1.0, film);
        vec3 filmColor = deep + (first * 0.32 - deep) * thick * 0.55 + mix(first, vec3(1.0), 0.5) * metal * 0.42 + first * rim * 0.45;
        float filmAlpha = cover * clamp(0.96 - XRayLook.z * 1.2, 0.2, 0.96);
        vec3 boneColor = mix(mix(first, second, 0.35), vec3(1.0), 0.35 + 0.65 * smoothstep(0.2, 0.9, bone)) * bone * 1.1;
        float boneAlpha = bone * 0.5;
        rgb = boneColor + filmColor * filmAlpha * (1.0 - boneAlpha) + glow + behind;
        alpha = 1.0 - (1.0 - filmAlpha) * (1.0 - boneAlpha);
    } else if (style == 1) {
        vec3 tint = xrayVivid(mix(first, second, 0.6));
        float hot = smoothstep(0.5, 0.97, bone);
        vec3 boneColor = (tint * min(bone * 1.7, 1.0) * (1.0 - hot) + mix(tint, vec3(1.0), 0.75) * hot) * 1.1;
        float boneAlpha = smoothstep(0.02, 0.45, bone) * 0.72;
        float veil = clamp(halo.r * 1.6, 0.0, 0.5) * (1.0 - boneAlpha);
        rgb = boneColor + glow + behind;
        alpha = 1.0 - (1.0 - boneAlpha) * (1.0 - veil);
    } else {
        float line = bone;
        vec3 color = mix(xrayVivid(mix(first, second, 0.4)) * 1.15, vec3(1.0), smoothstep(0.55, 0.97, line));
        float veil = clamp(halo.r * 1.1, 0.0, 0.4) * (1.0 - line);
        rgb = color * line + glow + behind;
        alpha = 1.0 - (1.0 - line * 0.9) * (1.0 - veil);
    }
#ifdef HAND
    float hand = texelFetch(HandMaskSampler, px, 0).r;
    rgb *= 1.0 - hand;
    alpha *= 1.0 - hand;
#endif
    if (alpha <= 0.0 && rgb.r + rgb.g + rgb.b <= 0.0) {
        discard;
    }
    float dither = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    fragColor = vec4(max(rgb + (dither - 0.5) / 255.0, 0.0), clamp(alpha, 0.0, 1.0));
}
