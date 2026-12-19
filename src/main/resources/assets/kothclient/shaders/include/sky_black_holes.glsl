#version 330

// BLACK HOLES - many holes hang in near-black violet space, each in its own place, size and tilt. Nothing is marched:
// the thin disc is solved in closed form (Beloborodov's light bending approximation), so its far side arches over the
// shadow, its underside shows as a thin crescent below, and one side is brighter because it comes towards us. Matter
// winds inwards through the discs, wisps stream in from the space around, and the stars behind are bent around.
// Lengths around a hole are in Schwarzschild radii; its shadow ends at BH_SHADOW.

const float BH_SHADOW = 2.598;
const float BH_DISC_END = 12.5;

// xyz = direction, w = angular radius of the shadow. In the order they appear as the number of holes grows, so that
// any number of them is spread around the whole circle.
const vec4 BH_PLACE[9] = vec4[9](
    vec4(-0.18358, 0.46947, 0.86365, 0.09250),
    vec4(-0.63700, 0.51504, -0.57356, 0.04887),
    vec4(0.78489, 0.42262, -0.45315, 0.03840),
    vec4(-0.81653, 0.35837, 0.45261, 0.01920),
    vec4(-0.08081, 0.37461, -0.92366, 0.02793),
    vec4(0.63782, 0.60182, 0.48063, 0.03142),
    vec4(0.17587, 0.88295, -0.43529, 0.03316),
    vec4(-0.96815, 0.25038, 0.00000, 0.01082),
    vec4(0.94918, 0.29237, 0.11654, 0.01257)
);
// xyz = long axis of the disc, w = sine of our height above its plane; negative where it turns the other way.
const vec4 BH_TILT[9] = vec4[9](
    vec4(-0.96395, -0.25815, -0.06457, 0.22495),
    vec4(0.76920, 0.37576, -0.51686, -0.40674),
    vec4(0.61709, -0.46678, 0.63350, 0.18224),
    vec4(-0.42981, 0.14604, -0.89103, 0.51504),
    vec4(0.96764, -0.19277, -0.16284, -0.27564),
    vec4(-0.77014, 0.49169, 0.40635, 0.58779),
    vec4(0.98156, -0.19095, 0.00924, 0.64279),
    vec4(0.08564, 0.33113, -0.93969, 0.34202),
    vec4(-0.09087, -0.09996, 0.99083, -0.24192)
);

// Radius of the disc seen at q (the picture plane, y towards the disc's far side); dir = its azimuth there.
float bhDiscRadius(vec2 q, float se, float ce, out vec2 dir) {
    float b = max(length(q), 1.0e-4);
    vec2 e = q / b;
    float h = sqrt(se * se + e.y * e.y * ce * ce);
    float sp = se / h;
    float cp = -e.y * ce / h;
    float k = (1.0 - cp) / max(1.0 + cp, 1.0e-3);
    dir = vec2(sp * e.x, sp * e.y * se - cp * ce);
    return sqrt(0.25 * k * k + b * b / (sp * sp)) - 0.5 * k;
}

// Warm white where the disc is hottest, through amber rose to violet and into the dark.
vec3 bhHeat(float h) {
    vec3 c = mix(vec3(0.085, 0.045, 0.20), vec3(0.34, 0.20, 0.66), smoothstep(0.05, 0.34, h));
    c = mix(c, vec3(0.86, 0.49, 0.47), smoothstep(0.30, 0.62, h));
    return mix(c, vec3(1.0, 0.93, 0.85), smoothstep(0.58, 1.0, h));
}

// Fine matter at a place of the disc, 0..1: streaks wound up by the faster inner orbits while they sink inwards. A
// texture turning like this winds up without end, so two copies take turns, each starting afresh while it is unseen.
float bhStreaks(vec2 dir, float lr, float orbit, float time, float seed, float blur, bool fine) {
    float sum = 0.0;
    float clock = time / 10.0 + seed * 0.37;
    for (int i = 0; i < 2; i++) {
        float c = clock + 0.5 * float(i);
        float p = fract(c);
        float age = p * 10.0;
        float start = mod(floor(c), 89.0) * 2.7 + seed * 7.3 + float(i) * 31.0;
        float a = 0.9 * lr - orbit * age;
        vec2 turned = rotate2(dir, a);
        float sink = lr + 0.012 * age;
        vec2 broad = noise3x2(vec3(turned * 2.1 + 8.0, sink * 9.0 + start));
        float n = broad.x * 0.62 + broad.y * 0.18;
        if (fine) {
            vec2 thin = noise3x2(vec3(turned * 2.9 + 21.0, sink * 38.0 + start));
            float keep = 1.0 / (1.0 + blur * blur * 1300.0);
            n += ((thin.x - 0.5) * 0.74 + (thin.y - 0.5) * 0.30) * keep + 0.10;
        } else {
            n = n * 1.12 + 0.05;
        }
        sum += n * (1.0 - abs(2.0 * p - 1.0));
    }
    return sum;
}

// Colour (premultiplied) and cover of the disc and the light rings of one hole at q. pixel = size of a pixel there.
vec4 bhDisc(vec2 q, float pixel, float se, float time, float seed, float rank) {
    float ce = sqrt(1.0 - se * se);
    float b = length(q);
    vec2 dir;
    vec2 unused;
    float R = bhDiscRadius(q, se, ce, dir);
    float step = max(abs(bhDiscRadius(q + vec2(0.0, pixel), se, ce, unused) - R), pixel);

    // light that went around the hole: a hairline at the rim of the shadow, and the underside of the disc pressed
    // into a crescent below it
    float toward = 1.0 - 0.55 * q.x / max(b, 1.0e-4);
    float width = max(0.030, pixel * 0.75);
    float rim = (b - BH_SHADOW - width) / width;
    float ring = exp(-rim * rim) * 0.030 / width * 0.95 + exp(-abs(rim) * 0.35) * 0.05;
    vec3 rgb = vec3(1.0, 0.91, 0.84) * ring * toward;
    float cover = clamp(ring * 0.5, 0.0, 1.0);
    if (b < 4.8 && b > BH_SHADOW) {
        float ey = q.y / b;
        float low = acos(clamp(-ey * ce / sqrt(se * se + ey * ey * ce * ce), -1.0, 1.0));
        float inner = BH_SHADOW + 0.55 * exp(-(low - 0.17) / 1.01);
        float outer = BH_SHADOW + 1.75 * exp(-(low - 0.17) / 0.75);
        float under = smoothstep(inner - pixel, inner + pixel + 0.04, b) * (1.0 - smoothstep(inner, outer + pixel, b));
        float depth = clamp((b - inner) / max(outer - inner, 1.0e-3), 0.0, 1.0);
        float lines = 0.74 + 0.26 * sin(depth * 23.0 + 1.0) * (1.0 - smoothstep(0.02, 0.08, pixel));
        rgb += bhHeat((0.84 - 0.6 * depth) * (0.75 + 0.25 * toward)) * under * 0.50 * toward * lines;
        cover = clamp(cover + under * 0.5, 0.0, 1.0);
    }

    if (R < BH_DISC_END && R > 2.6) {
        float lr = log(R);
        float orbit = 0.23 * 5.196 / (R * sqrt(R));
        float n = bhStreaks(dir, lr, orbit, time, seed, step / R, QUALITY > 0 && rank < 2.0);
        // coming towards us = brighter and whiter, going away = dimmer and redder
        float shift = sqrt(1.0 - 1.5 / R) / (1.0 + sqrt(0.5 / (R * R * R)) * ce * q.x);
        float x = 3.0 / R;
        float edge = smoothstep(2.95 - step * 0.5, 3.25 + step * 0.5, R);
        float body = 1.0 - smoothstep(6.0, BH_DISC_END, R + (0.5 - n) * 7.0);
        body *= 1.0 - smoothstep(BH_DISC_END - 2.0, BH_DISC_END, R);
        float matter = smoothstep(0.18, 0.88, n);
        float heat = pow(x, 0.95) * (0.42 + 0.72 * shift) * (0.80 + 0.36 * matter);
        float light = (0.16 + 0.95 * pow(x, 1.2)) * shift * shift * (0.26 + 1.15 * matter) * 1.14;
        float solid = edge * body * mix(0.55, 0.96, clamp(x * 1.3, 0.0, 1.0)) * (0.55 + 0.45 * matter);
        rgb = rgb * (1.0 - solid) + bhHeat(heat) * light * solid;
        cover = 1.0 - (1.0 - cover) * (1.0 - solid);

        // now and then something is caught: it falls in on a spiral, drawn out into a thread behind it
        if (QUALITY > 0 && rank < 2.0) {
            float period = 41.0 + seed * 5.0;
            float turn = time / period + seed * 0.43;
            float p = fract(turn);
            float from = hash12(vec2(mod(floor(turn), 251.0), seed * 17.0)) * TAU;
            float head = mix(2.50, 1.02, p * p * (1.6 - 0.6 * p));
            vec2 o = rotate2(dir, 4.6 * (lr - 2.50) - from);
            float behind = lr - head;
            float thick = mix(0.10, 0.045, p);
            float wide = sqrt(thick * thick + step * step * 0.6);
            float aside = o.y * R * 0.22 / wide;
            float thread = o.x > 0.0 ? exp(-aside * aside) * thick / wide : 0.0;
            thread *= smoothstep(-0.02, 0.02, behind) * exp(-max(behind, 0.0) * mix(16.0, 3.2, p));
            thread *= smoothstep(0.0, 0.12, p) * edge;
            rgb += mix(vec3(0.86, 0.62, 0.66), vec3(1.0, 0.95, 0.88), p) * thread * 0.95 * shift;
        }
    }
    return vec4(rgb, cover);
}

// Wisps of matter on their way in: long curved threads on spirals, sinking inwards and getting thinner and brighter.
float bhWisps(vec2 q, float b, float se, float reach, float time, float seed, out float near) {
    vec2 flat_ = vec2(q.x, q.y / mix(abs(se), 1.0, 0.42));
    float r = max(length(flat_), 1.0e-3);
    near = 0.0;
    float mask = smoothstep(4.5, 10.0, r) * (1.0 - smoothstep(reach * 0.40, reach, r));
    if (mask <= 0.001) {
        return 0.0;
    }
    float lr = log(r);
    vec2 arm = rotate2(flat_ / r, 1.75 * lr - mod(time * 0.011, TAU));
    float sink = mod(time * 0.034, 256.0) + seed * 13.0;
    vec2 wide = noise3x2(vec3(arm * 1.45 + 5.0, lr * 1.1 + sink));
    vec2 thin = noise3x2(vec3(arm * 9.0 + 19.0, lr * 1.7 + sink));
    near = 1.0 - smoothstep(7.0, 20.0, r);
    // the ridges of the noise are the threads, the broad noise says where there is matter at all
    float ridge = 1.0 - abs(thin.x * 2.0 - 1.0);
    float hair = 1.0 - abs(thin.y * 2.0 - 1.0);
    float cloth = smoothstep(0.36, 0.82, wide.x);
    return mask * cloth * (0.16 + 0.62 * ridge * ridge * ridge + 0.42 * hair * hair * hair * wide.y);
}

// One layer of stars behind the holes. e = the direction the light is bent along, bend.x = how much the picture is
// squeezed along it and bend.y = how far it is drawn out across it: stars next to a hole become short arcs.
vec3 bhStars(vec3 s, vec3 e, vec2 bend, float px, float cells, float density, float size, float seed) {
    vec3 a = abs(s);
    vec3 face;
    vec2 uv;
    if (a.x >= a.y && a.x >= a.z) {
        uv = s.yz / a.x;
        face = vec3(sign(s.x), 0.0, 0.0);
    } else if (a.y >= a.z) {
        uv = s.xz / a.y;
        face = vec3(0.0, sign(s.y), 0.0);
    } else {
        uv = s.xy / a.z;
        face = vec3(0.0, 0.0, sign(s.z));
    }
    vec2 cell = min(floor((uv * 0.5 + 0.5) * cells), cells - 1.0);
    vec3 id = vec3(cell, dot(face, vec3(1.0, 2.0, 3.0)) * 11.0 + seed * 71.0 + 40.0);
    vec3 h = hash3(id);
    if (h.z > density) {
        return vec3(0.0);
    }
    vec2 at = (cell + 0.25 + 0.5 * h.xy) / cells * 2.0 - 1.0;
    vec3 star = face.x != 0.0 ? vec3(face.x, at) : (face.y != 0.0 ? vec3(at.x, face.y, at.y) : vec3(at, face.z));
    vec3 off = normalize(star) - s;
    float along = dot(off, e);
    float across2 = max(dot(off, off) - along * along, 0.0);
    float r2 = (along * along * bend.x * bend.x + across2 * bend.y * bend.y) / (px * px);
    if (r2 > 60.0) {
        return vec3(0.0);
    }
    vec3 k = hash3(id.yxz + 311.0);
    float bright = 0.14 + 0.86 * k.x * k.x * k.x;
    float twinkle = 1.0 + SkyAmount.w * 0.28 * sin(SkyTime.x * (0.5 + 0.9 * k.y) + k.z * TAU);
    vec3 tint = mix(vec3(0.80, 0.78, 1.0), vec3(1.0, 0.86, 0.78), smoothstep(0.55, 0.95, k.y));
    float w = size * (0.75 + 0.35 * bright);
    return tint * bright * twinkle * (exp(-r2 / (w * w)) + 0.05 * bright * exp(-sqrt(r2) * 0.75));
}

vec3 blackHolesSky(vec3 d, vec3 horizon) {
    float day = SkyState.x;
    float px = max(sqrt(length(dFdx(d)) * length(dFdy(d))), 1.0e-5);
    float number = clamp(SkyPremiumParams.x, 0.0, 9.0);
    float pull = clamp(SkyPremiumParams.y, 0.0, 1.0);
    float reach = mix(11.0, 29.0, pull);

    vec3 bent = d;       // where the light of the stars comes from
    vec3 dragged = d;    // where the dust has been drawn from
    vec3 e = vec3(0.0);
    vec2 bend = vec2(1.0);
    float shadow = 1.0;
    vec3 wisps = vec3(0.0);
    vec4 discs = vec4(0.0);

    for (int i = 0; i < 9; i++) {
        float here = clamp(number - float(i), 0.0, 1.0);
        if (here <= 0.0) {
            break;
        }
        vec3 C = BH_PLACE[i].xyz;
        float size = BH_PLACE[i].w;
        float cosT = dot(d, C);
        float unit = size / BH_SHADOW;
        float far = min(max(reach, 17.0) * unit, 1.2);
        if (cosT < cos(far)) {
            continue;
        }
        here = here * here * (3.0 - 2.0 * here);
        vec3 X = BH_TILT[i].xyz;
        vec3 U = cross(X, C);
        float se = abs(BH_TILT[i].w);
        float spin = BH_TILT[i].w < 0.0 ? -1.0 : 1.0;
        vec3 off = d / cosT - C;
        vec2 q = vec2(dot(off, X), dot(off, U)) / unit;
        float b = max(length(q), 1.0e-4);
        vec3 away = (X * q.x + U * q.y) / b;
        float rank = i == 0 ? 0.0 : (size > 0.026 ? 1.0 : 2.0);
        float seed = float(i) + 1.0;
        float haze = rank < 0.5 ? 1.0 : (rank < 1.5 ? 0.86 : 0.68);

        // a point lens whose ring is twice as wide as the shadow, tapered off so that it ends without a seam
        float taper = (1.0 - smoothstep(8.0, 17.0, b)) * here;
        float ring = 4.0 * BH_SHADOW * BH_SHADOW / max(b * b, 3.0);
        bent -= away * ring * b * unit * taper;
        e += away * taper;
        bend.x += (1.0 / (1.0 + ring) - 1.0) * taper;
        bend.y += (clamp(1.0 / max(abs(1.0 - ring), 0.01), 1.0, 1.0) - 1.0) * taper;
        dragged += cross(C, away) * spin * b * unit * taper * pull * 5.0 / (4.0 + b) - away * ring * b * unit * taper * 0.4;

        q.x *= spin;
        float near;
        float wisp = bhWisps(q, b, se, reach, SkyTime.x, seed, near) * here * haze;
        wisps += mix(vec3(0.17, 0.10, 0.36), vec3(0.62, 0.36, 0.42), near * near) * wisp;

        float pixel = px / unit;
        if (b < BH_DISC_END + 1.0) {
            shadow *= 1.0 - here * (1.0 - smoothstep(BH_SHADOW - pixel, BH_SHADOW + pixel, b));
            vec4 disc = bhDisc(q, pixel, se, SkyTime.x, seed, rank) * here;
            disc.rgb *= haze;
            discs = vec4(discs.rgb * (1.0 - disc.a) + disc.rgb, 1.0 - (1.0 - discs.a) * (1.0 - disc.a));
        }
    }
    bent = normalize(bent);
    dragged = normalize(dragged);
    e = dot(e, e) > 1.0e-6 ? normalize(e) : vec3(0.0);

    // quiet dust, drawn out into arcs around the holes: a broad haze with finer lanes folded through it
    float t = SkyTime.y * 0.02;
    vec3 p = dragged * 1.7 + vec3(4.7, 11.3, 2.9);
    p += styleCurrent(p, t) * 0.6;
    vec2 cloud = fbm2(p, 3);
    vec2 veil = fbm2(dragged * vec3(3.4, 5.2, 3.4) + vec3(cloud, cloud.x) * 3.2 + vec3(t * 0.6, 7.0, -t * 0.4), QUALITY > 1 ? 4 : QUALITY + 2);
    float lane = 1.0 - abs(veil.x * 2.0 - 1.0);
    float dust = smoothstep(0.36, 0.74, cloud.x) * (0.20 + 0.50 * smoothstep(0.35, 0.72, veil.y) + 0.75 * lane * lane * lane * lane);
    float above = smoothstep(-0.40, 0.05, d.y);
    dust *= 0.35 + 0.65 * above;
    float rose = above * smoothstep(0.50, 0.72, cloud.y) * smoothstep(0.40, 0.72, veil.y);
    vec3 space = mix(vec3(0.0125, 0.0090, 0.0240), vec3(0.135, 0.105, 0.235), day);
    space += mix(vec3(0.062, 0.041, 0.118), vec3(0.120, 0.085, 0.170), day) * dust;
    space += mix(vec3(0.060, 0.029, 0.046), vec3(0.120, 0.060, 0.085), day) * rose;

    float crowd = 0.30 + 0.55 * smoothstep(0.34, 0.66, cloud.x);
    vec3 stars = bhStars(bent, e, bend, px, 90.0, crowd * 0.9, 1.0, 1.0) * 0.42;
    stars += bhStars(bent, e, bend, px, 34.0, 0.5, 1.15, 2.0) * 0.85;
    if (QUALITY > 0) {
        stars += bhStars(bent, e, bend, px, 11.0, 0.36, 1.6, 3.0) * 1.5;
    }
    space += stars * mix(1.0, 0.18, day) * above * above;
    space *= shadow;
    vec3 wispLight = wisps * mix(0.25, 1.15, pull) * mix(1.0, 0.8, day);
    vec3 col = space + wispLight * shadow;
    col = col * (1.0 - discs.a) + discs.rgb;
    return styleAtmosphere(d, horizon, space, col, vec3(0.72, 0.62, 1.0), SkyTint[14], SkyTint[15]);
}
