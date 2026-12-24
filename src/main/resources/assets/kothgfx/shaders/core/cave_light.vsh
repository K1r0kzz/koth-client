#version 330

#moj_import <kothgfx:cave_light.glsl>


uniform samplerBuffer CaveMotes;

out vec2 vCorner;
flat out vec4 vMote;
flat out vec4 vColour;
flat out float vUnseen;

const float APPEAR = 0.8;
const float TAU = 6.2831853;

uint wordAt(int index) {
    uvec4 b = uvec4(texelFetch(CaveMotes, index) * 255.0 + 0.5);
    return b.r | (b.g << 8u) | (b.b << 16u) | (b.a << 24u);
}

vec3 hash33(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.xxy + p.yxx) * p.zyx);
}

void hide() {
    gl_Position = vec4(0.0, 0.0, 2.0, 1.0);
}

void main() {
    int mote = gl_VertexID / 6;
    int k = gl_VertexID - mote * 6;
    int c = k < 3 ? k : (k == 3 ? 2 : (k == 4 ? 3 : 0));
    vec2 corner = vec2(c == 1 || c == 2 ? 1.0 : -1.0, c >= 2 ? 1.0 : -1.0);
    uint w0 = wordAt(mote * 3), w1 = wordAt(mote * 3 + 1), w2 = wordAt(mote * 3 + 2);
    vec3 cell = vec3(float(w0 & 1023u), float((w0 >> 20u) & 255u), float((w0 >> 10u) & 1023u));
    int kind = int((w0 >> 28u) & 3u);
    bool large = ((w0 >> 30u) & 1u) != 0u;
    bool dug = (w0 >> 31u) != 0u;
    float level = float(w1 & 15u);
    float phase = float((w1 >> 4u) & 255u);
    bool settled = ((w1 >> 12u) & 1u) != 0u;
    vUnseen = float((w1 >> 13u) & 1u);
    float age = settled ? 100.0 : mod(ClTime.y - float(w1 >> 16u), 65536.0) / 20.0;
    float open = float(w2 >> 24u) / 255.0;

    vec3 spot = ClOrigin.xyz + cell + (dug ? 1.0 : 0.5);
    vec3 seed = hash33(cell + 17.0);
    vec2 across = abs(spot.xz - ClCentre.xz);
    float fromYou = length(across);
    float range = ClCentre.w;
    float shows = ClTime.w * smoothstep(0.0, 1.0, clamp((age - seed.x * 0.25) / APPEAR, 0.0, 1.0)) * (1.0 - smoothstep(range * 0.82, range + 4.0, fromYou));
    float near = 1.0;
    if (!dug) {
        float far = smoothstep(ClHeights.z - 18.0, ClHeights.z - 2.0, max(across.x, across.y));
        near = 1.0 - far;
        shows *= (large ? far : near) * ClOrigin.w;
        shows *= smoothstep(0.0, 3.0, ClHeights.x - spot.y) * smoothstep(-1.0, 2.0, spot.y - ClHeights.y);
    }
    if (shows <= 0.004) {
        hide();
        return;
    }

    float time = ClTime.x;
    float pulse = 1.0;
    float crest = 0.0;
    vec3 sway = vec3(0.0);
    if (dug) {
        float p = fract(time * 0.3 - phase / 22.0);
        crest = ClLook.z > 0.5 ? exp(-p * 5.0) + exp(-(1.0 - p) * 16.0) : 0.3;
        pulse = 0.72 + 0.5 * crest;
    } else if (ClLook.z > 0.5) {
        float p = fract(time * 0.16 + level * 0.1 + seed.x * 0.05);
        vec3 way = vec3(float(int(w2 << 24u) >> 24), float(int(w2 << 16u) >> 24), float(int(w2 << 8u) >> 24)) / 127.0;
        sway = way * sin(TAU * p) * 0.3;
        crest = 0.5 + 0.5 * cos(TAU * p);
        pulse = 0.8 + 0.2 * crest;
    }
    spot += sway;
#ifdef HAZE
    if (large) {
        spot += (seed - 0.5) * vec3(5.0, 3.0, 5.0);
    }
#endif
#ifndef HAZE
    spot += (seed - 0.5) * (dug ? 0.7 : 0.4);
#endif

    vec4 clip = ClViewProj * vec4(spot, 1.0);
    float away = length(spot);
    if (clip.w < 0.1 || away < 1.5) {
        hide();
        return;
    }
    shows *= smoothstep(2.0, dug ? 7.0 : 10.0, away);
    shows *= mix(1.0, 0.45, smoothstep(0.1, 1.0, away / max(range, 1.0)));

    float bright = clamp(level / 15.0, 0.0, 1.0);
#ifdef HAZE
    float shade = min(level, mix(10.5, 8.0, ClWater.w));
#else
    float shade = level;
#endif
    vec3 colour = cl_palette(ClDug.w > 0.5 ? cell.y / 127.0 * 15.0 : shade);
    if (dug) {
        colour = ClDug.rgb;
        bright = 0.75 + 0.25 * crest;
    } else if (kind == 2) {
        colour = mix(colour, ClWater.rgb * (0.45 + 0.55 * bright), 0.8);
        shows *= 0.6;
    } else if (kind == 3) {
        colour = mix(colour, ClLava.rgb, 0.85);
        shows *= 0.8;
    }
    vColour = vec4(colour, bright);

    float size = ClLook.y;
    vec2 target;
#ifdef HAZE
    target = ClScreen.zw;
    float pixels = ClTime.z / clip.w * (ClScreen.w / ClScreen.y);
    bool glowStyle = ClLook.w > 0.5;
    float wide = dug ? 1.9 : (large ? 10.5 : 3.5) * (0.72 + 0.28 * bright);
    float wanted = wide * (glowStyle ? 1.15 : 1.0) * size * pixels;
    float radius = clamp(wanted, 1.5, ClScreen.w * 0.2);
    float kept = radius / max(wanted, 1.0e-3);
    float amount = dug ? 0.16 : (large ? 0.047 : 0.066) * (0.16 + 0.84 * pow(bright, 1.5)) * (0.35 + 0.65 * open);
    vMote = vec4(radius, 0.0, amount * (glowStyle ? 1.5 : 1.0) * shows * pulse * min(1.0, kept * kept), away);
    float extent = radius;
#else
    if (ClLook.w > 0.5 || large) {
        hide();
        return;
    }
    target = ClScreen.xy;
    float pixels = ClTime.z / clip.w;
    float coreWorld = (dug ? 0.075 + 0.05 * crest : 0.05 + 0.1 * pow(bright, 0.9)) * size * (0.8 + 0.4 * seed.z);
    float corePx = max(coreWorld * pixels, 0.75);
    float glowPx = clamp(coreWorld * 3.6 * pixels, 2.0, 48.0);
    float shrink = clamp(coreWorld * pixels / 0.75, dug ? 0.45 : 0.2, 1.0);
    vMote = vec4(corePx, glowPx, shows * pulse * shrink, away);
    float extent = max(corePx, glowPx) + 1.5;
#endif
    gl_Position = clip + vec4(corner * extent * 2.0 / target * clip.w, 0.0, 0.0);
    gl_Position.z = 0.0;
    vCorner = corner * extent;
}
