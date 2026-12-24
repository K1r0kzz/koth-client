#version 330

#moj_import <kothgfx:ghost.glsl>


#if defined(BLUR_X) || defined(BLUR_Y)
uniform sampler2D GlowSampler;
#else
uniform sampler2D SceneSampler;
uniform sampler2D MaskSampler;
uniform sampler2D MaskDepthSampler;
uniform sampler2D GlowSampler;
#ifdef HANDS
uniform sampler2D HandSampler;
#endif
#endif

in vec2 uv;

out vec4 fragColor;

#if defined(BLUR_X) || defined(BLUR_Y)

void main() {
    vec2 texel = 1.0 / vec2(textureSize(GlowSampler, 0));
#ifdef BLUR_X
    vec2 step = vec2(texel.x, 0.0);
#else
    vec2 step = vec2(0.0, texel.y);
#endif
    vec4 sum = vec4(0.0);
    float total = 0.0;
    for (int i = -7; i <= 7; i++) {
        float w = exp(-float(i * i) / (2.0 * 2.6 * 2.6));
        sum += texture(GlowSampler, uv + step * float(i)) * w;
        total += w;
    }
    fragColor = sum / total;
}

#else

float distanceAt(ivec2 px) {
    float depth = texelFetch(MaskDepthSampler, px, 0).r;
    vec2 ndc = (vec2(px) + 0.5) / GhostScreen.xy * 2.0 - 1.0;
    vec4 p = GhostInverse * vec4(ndc, depth * 2.0 - 1.0, 1.0);
    return length(p.xyz / p.w);
}

float luma(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

const float RING[3] = float[](1.5, 3.4, 5.8);
const float RING_WEIGHT[3] = float[](0.5, 0.32, 0.2);
const vec2 DIRECTION[8] = vec2[](vec2(1.0, 0.0), vec2(0.7071, 0.7071), vec2(0.0, 1.0), vec2(-0.7071, 0.7071), vec2(-1.0, 0.0),
    vec2(-0.7071, -0.7071), vec2(0.0, -1.0), vec2(0.7071, -0.7071));

void main() {
    ivec2 px = ivec2(gl_FragCoord.xy);
    ivec2 last = ivec2(GhostScreen.xy) - 1;
    vec4 scene = texelFetch(SceneSampler, px, 0);
    vec4 g = texture(GlowSampler, uv);
    vec4 mask = texelFetch(MaskSampler, px, 0);
    bool inside = mask.a > 0.25;
    if (g.r < 0.002 && !inside) {
        fragColor = scene;
        return;
    }
    float bright = smoothstep(0.32, 0.85, luma(scene.rgb));
    vec3 color = scene.rgb;

    float age = g.g / max(g.r, 1.0e-4);
    vec3 glowColor = mix(GhostGlow.rgb, GhostTail.rgb, smoothstep(0.1, 0.9, age));
    float glow = g.r * GhostGlow.w * (inside ? 0.55 : 1.0);
    color += glowColor * glow * mix(1.6, 0.2, bright);
    color = mix(color, glowColor * mix(1.0, 0.8, bright), clamp(glow * mix(0.1, 0.95, bright), 0.0, 1.0));

    if (inside) {
        int ghost = int(mask.r * 255.0 + 0.5) - 1;
        vec4 info = GhostBodies[ghost * 2 + 1];
        float seen = mask.a > 0.75 ? 1.0 : 0.0;
        float height = mask.g;
        float facing = mask.b;
        float here = distanceAt(px);
        float scale = GhostScreen.w;
        float outer = 0.0, crease = 0.0;
        for (int r = 0; r < 3; r++) {
            for (int d = 0; d < 8; d++) {
                ivec2 q = clamp(px + ivec2(round(DIRECTION[d] * RING[r] * scale)), ivec2(0), last);
                vec4 there = texelFetch(MaskSampler, q, 0);
                if (there.a < 0.25 || int(there.r * 255.0 + 0.5) - 1 != ghost) {
                    outer += RING_WEIGHT[r];
                } else if (distanceAt(q) - here > 0.2) {
                    crease += RING_WEIGHT[r];
                }
            }
        }
        float edge = max(clamp(outer * 0.3, 0.0, 1.0), clamp(crease * 0.12, 0.0, 0.25));
        float thin = pow(1.0 - smoothstep(0.45, 0.97, g.b), 1.2);
        float tail = mix(0.18, 1.0, smoothstep(0.0, 0.6, height));
        float breath = 0.92 + 0.08 * sin(GhostScreen.z * 1.6 + info.y * 6.2832 - height * 3.2);
        vec3 base = GhostBody.rgb;
        float veil = GhostBody.w * (0.28 + 1.25 * thin + 0.2 * (1.0 - facing)) * tail * breath * mix(1.0, 1.5, bright)
            * mix(0.2, 1.0, seen);
        vec3 veilLight = mix(base, vec3(1.0), 0.45 + 0.25 * thin), veilDeep = mix(base, vec3(1.0), 0.08 + 0.12 * thin);
        vec3 body = mix(color, mix(veilLight, veilDeep, bright), clamp(veil, 0.0, 1.0));
        body += veilLight * veil * 0.4 * (1.0 - bright);
        float rim = edge * GhostRim.w * mix(0.4, 1.0, tail) * mix(0.6, 1.0, seen);
        vec3 rimLight = mix(GhostRim.rgb, vec3(1.0), 0.6), rimDeep = mix(GhostRim.rgb, vec3(1.0), 0.18);
        body = mix(body, mix(rimLight, rimDeep, bright), clamp(rim, 0.0, 1.0));
        body += rimLight * rim * 0.35 * (1.0 - bright);
        color = mix(color, body, info.x);
    }
#ifdef HANDS
    color = mix(color, scene.rgb, texelFetch(HandSampler, px, 0).r);
#endif
    fragColor = vec4(color, scene.a);
}

#endif
