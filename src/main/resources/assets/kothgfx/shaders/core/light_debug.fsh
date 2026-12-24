#version 330

#moj_import <kothgfx:light_debug.glsl>


uniform sampler2D DepthSampler;

in vec2 vCorner;
flat in vec4 vMote;
flat in vec4 vWave;
flat in vec3 vWhere;

out vec4 fragColor;

float sceneAway() {
    float depth = texelFetch(DepthSampler, ivec2(gl_FragCoord.xy), 0).r;
    if (depth >= 1.0) {
        return 1.0e6;
    }
    vec2 ndc = gl_FragCoord.xy / LdScreen.xy * 2.0 - 1.0;
    vec4 scene = LdInverse * vec4(ndc, depth * 2.0 - 1.0, 1.0);
    return length(scene.xyz / scene.w);
}

void main() {
    float level = vMote.x;
    float d = length(vCorner);
    vec3 colour = ld_levelColour(level);
    float k = clamp(level / 15.0, 0.0, 1.0);

    float away = length(vWhere);
    float scene = sceneAway();
    float bias = 0.05 + away * 0.002;
    float soft = 0.08 + away * 0.004;
    float inSight = clamp((scene - away + bias) / soft, 0.0, 1.0);
    float strength = mix(1.0, LdExtra.y, inSight);
    float fromYou = length(vWhere.xz - LdCentre.xz);
    float edge = (1.0 - smoothstep(LdView.x * 0.8, LdView.x, fromYou)) * (1.0 - smoothstep(LdView.y - 3.0, LdView.y, fromYou));
    float front = LdExtra.x > 0.0 ? LdExtra.x * exp(-abs(fromYou - LdView.y) * 0.55) : 0.0;
    float shows = strength * edge * vMote.w * LdLook.x;

#ifdef HAZE
    float t = d / max(vMote.y, 1.0e-3);
    float g = exp(-t * t * 3.2) * (1.0 - smoothstep(0.85, 1.0, t));
    bool glowStyle = LdView.w > 0.5;
    float amount = (glowStyle ? 0.2 : 0.07 * (0.3 + LdLook.y)) * (0.2 + 0.8 * pow(k, 1.6)) * g * shows;
    vec3 tone = mix(ld_vivid(colour), mix(colour, vec3(1.0), 0.4), smoothstep(0.55, 1.0, k));
    tone += ld_vivid(ld_levelColour(13.0)) * front;
    if (amount <= 0.0015) {
        discard;
    }
    fragColor = vec4(tone * amount, amount * 0.75);
#else
    float corePx = vMote.y;
    float glowPx = vMote.z;
    float core = 1.0 - smoothstep(corePx - 0.7, corePx + 0.7, d);
    float inner = 1.0 - clamp(d / max(corePx, 1.0e-3), 0.0, 1.0);
    vec3 body = mix(colour, vec3(1.0), (0.12 + 0.3 * k) * inner * inner);
    float bodyAlpha = mix(0.8, 0.98, k) * core;
    float glow = exp(-(d * d) / (glowPx * glowPx) * 3.4) * LdLook.y * (0.35 + 0.65 * k) * (1.0 - core);
    vec4 light = vec4(body * bodyAlpha, bodyAlpha) + vec4(ld_vivid(colour) * glow * 0.8, glow * 0.3);
    if (vWave.y > 0.5) {
        float turn = LdScreen.z * 0.35 + vWhere.x * 1.7 + vWhere.z * 2.3;
        mat2 r = mat2(cos(turn), sin(turn), -sin(turn), cos(turn));
        vec2 q = r * vCorner;
        float reach = corePx * 3.2;
        float star = exp(-abs(q.y) / 0.8) * (1.0 - smoothstep(0.0, reach, abs(q.x)))
            + exp(-abs(q.x) / 0.8) * (1.0 - smoothstep(0.0, reach, abs(q.y)));
        star *= (0.55 + 0.45 * vWave.x) * (1.0 - core);
        light += vec4(mix(ld_vivid(colour), vec3(1.0), 0.5) * star * 0.7, star * 0.35);
    }
    light.rgb += ld_vivid(ld_levelColour(13.0)) * front * 0.6 * light.a;
    light *= shows;
    if (light.a <= 0.003 && max(light.r, max(light.g, light.b)) <= 0.003) {
        discard;
    }
    float strongest = clamp(max(light.a, dot(light.rgb, vec3(0.3, 0.5, 0.2))), 0.0, 1.0);
    float key = (inSight > 0.5 ? 0.5 : 0.0) + 0.49 * strongest;
    gl_FragDepth = clamp(1.0 - key + min(away, 4000.0) * 1.0e-7, 0.0, 1.0);
    fragColor = light;
#endif
}
