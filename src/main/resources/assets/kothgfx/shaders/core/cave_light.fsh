#version 330

#moj_import <kothgfx:cave_light.glsl>


#ifdef HAZE
uniform sampler2D ReachSampler;
#else
uniform sampler2D DepthSampler;
#ifdef MASKED
uniform sampler2D HandMaskSampler;
#endif
#endif

in vec2 vCorner;
flat in vec4 vMote;
flat in vec4 vColour;
flat in float vUnseen;

out vec4 fragColor;

float noise(vec2 p) {
    return fract(52.9829189 * fract(dot(p, vec2(0.06711056, 0.00583715))));
}

void main() {
    float d = length(vCorner);
#ifdef HAZE
    float t = d / max(vMote.x, 1.0e-3);
    if (t >= 1.0) {
        discard;
    }
    float g = exp(-t * t * 3.0) * (1.0 - smoothstep(0.75, 1.0, t));
    float scene = cl_unpack(texelFetch(ReachSampler, ivec2(gl_FragCoord.xy), 0).r);
    float behind = max(smoothstep(-0.3, 1.8, vMote.w - scene), vUnseen);
    float amount = vMote.z * g * mix(0.5, behind, ClHeights.w >= 0.5 ? 1.0 : behind);
    if (amount <= 0.0006) {
        discard;
    }
    float k = vColour.w;
    vec3 tone = mix(cl_vivid(vColour.rgb), vColour.rgb, 0.4 * smoothstep(0.6, 1.0, k));
    float grain = (noise(gl_FragCoord.xy + vMote.ww * 7.0) - 0.5) / 255.0;
    fragColor = max(vec4(tone * amount, amount * mix(0.8, 1.0, ClWater.w)) + grain, 0.0);
#else
#ifdef MASKED
    if (texelFetch(HandMaskSampler, ivec2(gl_FragCoord.xy), 0).r > 0.5) {
        discard;
    }
#endif
    float scene = cl_away(texelFetch(DepthSampler, ivec2(gl_FragCoord.xy), 0).r, gl_FragCoord.xy / ClScreen.xy);
    float behind = max(clamp((vMote.w - scene - 0.05) / (0.1 + vMote.w * 0.004), 0.0, 1.0), vUnseen);
    float shows = vMote.z * mix(0.55, behind, ClHeights.w >= 0.5 ? 1.0 : behind) * (0.35 + 0.65 * ClLook.x) * (1.0 + 0.35 * ClWater.w);
    if (shows <= 0.004) {
        discard;
    }
    float core = 1.0 - smoothstep(vMote.x - 0.7, vMote.x + 0.7, d);
    float inner = 1.0 - clamp(d / max(vMote.x, 1.0e-3), 0.0, 1.0);
    float k = vColour.w;
    vec3 body = mix(vColour.rgb, vec3(1.0), (0.15 + 0.35 * k) * inner * inner);
    float bodyAlpha = mix(0.6, 0.95, k) * core;
    float glow = exp(-(d * d) / (vMote.y * vMote.y) * 3.4) * 0.4 * (0.3 + 0.7 * k) * (1.0 - core);
    vec4 light = (vec4(body * bodyAlpha, bodyAlpha) + vec4(cl_vivid(vColour.rgb) * glow * 0.8, glow * 0.3)) * shows;
    if (light.a <= 0.003) {
        discard;
    }
    fragColor = light;
#endif
}
