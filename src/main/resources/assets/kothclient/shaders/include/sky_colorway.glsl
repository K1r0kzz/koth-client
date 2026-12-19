#version 330

// COLORWAY - the player's three colours as a mesh gradient with real depth: huge sheets of silk that lie over each
// other, each lit along its folded edge and sinking into the shadow of the next, with one or two slow ribbons of glass
// that bend what is behind them. All colour is mixed and shaded in OKLab, where scaling a colour only dims it, and
// every form is a sum of sines: no noise texture, so no grain, steps or seams however large a fold gets.

const int CWY_SHEETS = QUALITY > 1 ? 4 : (QUALITY > 0 ? 3 : 2);

struct CwyLook {
    vec3 a;       // main, second, light and shadow (OKLab)
    vec3 b;
    vec3 c;
    vec3 deep;
    vec3 aShade;  // main and second as they look in the shade
    vec3 bShade;
    float day;
    float soft;
    float px;     // angle of a pixel
    float t;      // 0..TAU: every sine takes it a whole number of times, so the wrap is invisible
    float breath;
};

// Two colours mixed in OKLab. Opposite hues lose their colour half way, which reads as mud. Where little is lost it is
// given back; where much is lost the mix darkens instead, so that such a pair meets in a shadow.
vec3 cwyMix(vec3 a, vec3 b, float t) {
    vec3 c = mix(a, b, t);
    float want = mix(length(a.yz), length(b.yz), t);
    float have = length(c.yz);
    float loss = clamp(1.0 - have / max(want, 1.0e-4), 0.0, 1.0) * smoothstep(0.01, 0.06, want);
    c.yz *= mix(1.0, min(want / max(have, 1.0e-4), 1.5), 0.6 * (1.0 - smoothstep(0.15, 0.45, loss)));
    return c * (1.0 - 0.75 * smoothstep(0.15, 0.85, loss));
}

// Yellow only dimmed turns olive: in the shade it leans towards amber.
vec3 cwyShaded(vec3 lab) {
    if (length(lab.yz) < 0.02) {
        return lab;
    }
    return vec3(lab.x, rotate2(lab.yz, -radians(26.0) * prx_yellow(atan(lab.z, lab.y))));
}

vec3 cwySrgb(vec3 lab) {
    vec3 rgb = clamp(prx_linear_of(lab), 0.0, 1.0);
    return mix(12.92 * rgb, 1.055 * pow(rgb, vec3(1.0 / 2.4)) - 0.055, step(vec3(0.0031308), rgb));
}

// The axis a family of folds is stacked along. The families lean the same way, so that sheets drape over each other
// instead of crossing. A sheet fades out around both ends of its axis, where folds would close into rings.
vec3 cwyAxis(int i) {
    return i == 0 ? vec3(0.602, 0.702, -0.381) : (i == 1 ? vec3(0.870, 0.391, 0.300) : (i == 2 ? vec3(0.359, 0.449, -0.818) : vec3(0.760, 0.640, 0.112)));
}

vec4 cwyPaint(vec3 d, CwyLook look) {
    float t = look.t;
    float soft = look.soft;
    float day = look.day;

    // the open space behind: wide pools of colour in the dark
    float pool = 0.5 + 0.5 * sin(dot(d, vec3(1.7, 1.1, -1.5)) + 0.9 * sin(d.z * 2.3 + d.x * 1.1 + t) + t);
    float pool2 = 0.5 + 0.5 * sin(dot(d, vec3(-1.3, 2.0, 1.9)) + 0.8 * sin(d.x * 2.6 - t) - t + 2.0);
    vec3 col = look.deep * mix(0.70, 1.15, pool2);
    col = cwyMix(col, mix(look.aShade, look.bShade, step(0.5, pool2)) * mix(0.72, 0.9, day), 0.8 * pool * pool * abs(pool2 * 2.0 - 1.0));

    float open = 1.0;
    for (int i = 0; i < CWY_SHEETS; i++) {
        float n = float(i);
        vec3 axis = cwyAxis(i);
        vec3 q = d + 0.27 * sin(d.yzx * (2.2 + n * 0.21) + vec3(1.3, 4.1, 2.2) * (n + 1.0) + vec3(t, -t, t));
        q += 0.12 * sin(q.zxy * (4.3 - n * 0.3) + vec3(3.7, 0.6, 5.2) * (n + 1.0) + vec3(-t, t, 2.0 * t));
        float height = dot(q, axis);
        float present = 1.0 - smoothstep(0.66, 0.96, abs(dot(d, axis)));
        // slowly varying along the sheet: how sharply its edge is drawn, and how it faces the light
        float along = 0.5 + 0.5 * sin(dot(q, vec3(2.3, -1.2, 2.6)) + 1.9 * n + t);
        float facing = 0.5 + 0.5 * sin(dot(q, vec3(-1.9, 2.3, 2.2)) + 2.6 * n - t);

        float phi = height * (1.55 + 0.22 * n) + 0.07 * sin(dot(q, vec3(3.1, 1.4, -2.7)) + t) + n * 0.41;
        float u = fract(phi);
        float id = floor(phi);
        float e = mix(0.008, 0.07, along * along * along) + mix(0.0, 0.55, soft * soft);
        e = max(e, look.px * 5.0);
        float lip = smoothstep(1.0 - e, 1.0, u);

        // the light reaches full strength just before the fold turns away
        float v = min(u / (1.0 - 0.6 * e), 1.0);

        // fine pleats that run along the fold and fan out of it
        float run = phi * 31.0 + 3.0 * sin(dot(q, vec3(1.9, 2.7, -2.1)) + t) + 2.4 * along;
        float pleat = pow(0.5 + 0.5 * sin(run), 2.0) * (0.55 + 0.45 * sin(run * 0.43 + 2.0 * facing));
        float silk = pleat * (1.0 - smoothstep(0.1, 0.8, soft)) * smoothstep(0.1, 0.7, u);

        float lit = mix(0.72, 1.08, facing);
        float k = 0.24 + 0.12 * day + (0.84 * pow(v, 1.35) + 0.16 * silk * (0.3 + u)) * lit;
        float tone = 0.5 + 0.5 * sin(id * 2.6 + n * 1.7 + 0.7 * sin(dot(d, vec3(1.2, 0.8, 1.6)) + t));
        tone = smoothstep(0.35, 0.65, tone);
        vec3 base = mix(cwyMix(look.aShade, look.bShade, tone), cwyMix(look.a, look.b, tone), smoothstep(0.45, 0.95, k));
        float glint = pow(v, mix(20.0, 8.0, soft)) * mix(0.25, 1.0, facing * facing);
        vec3 sheet = cwyMix(base * min(k, 1.12), look.c * 0.97, 0.85 * glint + 0.16 * silk * facing * u * u);

        float cover = smoothstep(0.0, 0.55, u) * (1.0 - lip) * present;
        float shadow = max(exp(-u * 4.5), lip) * present;
        col *= 1.0 - (0.58 - 0.30 * day) * shadow * (1.0 - 0.35 * soft);
        col = cwyMix(col, sheet, cover);
        open *= 1.0 - cover;
    }
    return vec4(col, open);
}

// A ribbon of glass around the sky: bends the direction p behind it, and returns its bright edges (x) and the sheen on
// its body (y), z = how far inside it is.
vec3 cwyGlass(inout vec3 p, vec3 d, vec3 n, vec3 side, float seed, float width, float amount, CwyLook look) {
    float t = look.t;
    float run = dot(d, side);
    float b = dot(d, n) + 0.17 * sin(run * 2.1 + seed + t) + 0.05 * sin(run * 4.7 - dot(d, n) * 2.0 + seed * 2.0 - t);
    float w = width * (0.72 + 0.28 * sin(run * 1.7 + seed * 3.0 - t));
    float x = b / w;
    float ax = abs(x);
    float shown = smoothstep(0.15, 0.65, 0.5 + 0.5 * sin(dot(d, cross(n, side)) * 1.6 + run * 0.8 + seed * 1.3 + t)) * amount;
    float inside = smoothstep(look.px * 1.2, -look.px * 1.2, (ax - 1.0) * w) * shown;
    float curve = min(ax, 1.0);
    curve = curve * curve * curve;
    p = normalize(p - n * (sign(x) * curve * w * 0.33 * inside));
    float rim = (1.0 - ax) * w;
    float line = max(0.0016, look.px * 0.85);
    float lit = 0.5 + 0.5 * sin(run * 2.4 + (x > 0.0 ? 0.0 : 2.6) + seed * 2.0 + t);
    float edge = exp(-rim * rim / (line * line)) * (0.0016 / line) * mix(0.16, 1.0, lit * lit);
    float sheen = curve * curve * curve * (0.35 + 0.65 * lit) * inside;
    return vec3(edge * shown, sheen, inside);
}

// Dust far behind the silk: one grain per cell, measured in pixels so that it neither blinks nor sparkles.
float cwyDust(vec3 p, float px, float flow, float life) {
    vec3 g = p * 70.0;
    vec3 seed = hash3(floor(g) + 41.3);
    vec3 o = fract(g) - (0.28 + seed * 0.44);
    float pixel = px * 70.0;
    float radius = 0.045 + 0.035 * seed.x * seed.x;
    float wide = radius * radius + pixel * pixel * 0.35;
    float far = dot(o, o);
    float grain = exp(-far / wide) * radius * radius / wide * (1.0 - smoothstep(0.16, 0.26, sqrt(far)));
    return grain * smoothstep(0.60, 0.95, seed.z) * (0.75 + 0.25 * life * sin(flow * (0.5 + 0.7 * seed.y) + seed.x * 40.0));
}

vec3 colorwaySky(vec3 d, vec3 horizon) {
    CwyLook look;
    look.day = SkyState.x;
    look.soft = clamp(SkyPremiumParams.w, 0.0, 1.0);
    look.t = mod(SkyTime.y * 0.045, TAU);
    look.breath = SkyAmount.w * sin(SkyTime.z);
    look.a = prx_oklab(SkyWayA.rgb);
    look.b = prx_oklab(SkyWayB.rgb);
    look.c = prx_oklab(SkyWayC.rgb);
    look.a *= min(1.0, 0.76 / max(look.a.x, 0.01));
    look.b *= min(1.0, 0.68 / max(look.b.x, 0.01));
    look.aShade = cwyShaded(look.a);
    look.bShade = cwyShaded(look.b);
    look.deep = cwyMix(look.aShade, look.bShade, 0.75);
    look.deep *= mix(0.17, 0.50, look.day) / max(look.deep.x, 0.05);

    vec3 p = styleDirection(d, 0.004);
    look.px = length(fwidth(d)) * 0.7;

    float glass = clamp(SkyPremiumParams.z, 0.0, 1.0);
    vec3 behind = p;
    vec3 ribbon = vec3(0.0);
    if (glass > 0.001) {
        float amount = smoothstep(0.0, 0.20, glass);
        ribbon = cwyGlass(behind, p, vec3(-0.371, 0.557, 0.743), vec3(0.928, 0.223, 0.297), 0.7, mix(0.10, 0.17, glass), amount, look);
        float second = smoothstep(0.35, 0.80, glass);
        if (QUALITY > 0 && second > 0.0) {
            ribbon = max(ribbon, cwyGlass(behind, p, vec3(0.507, 0.634, -0.584), vec3(-0.755, 0.656, 0.057), 3.9, 0.085, second, look));
        }
    }
    vec4 paint = cwyPaint(behind, look);
    vec3 col = cwySrgb(paint.rgb);
    if (QUALITY > 0) {
        float dust = cwyDust(behind, look.px, SkyTime.x, SkyAmount.w) * paint.a * paint.a * (1.0 - look.day);
        col += mix(SkyWayC.rgb, vec3(1.0), 0.3) * dust * 0.55;
    }
    float bright = mix(0.45, 0.85, glass);
    col += (1.0 - col) * mix(SkyWayC.rgb, vec3(1.0), 0.35) * min(ribbon.x * bright + ribbon.y * 0.14 * bright, 1.0);
    vec3 quiet = cwySrgb(look.deep);
    // the haze of the horizon reaches up into the silk, and below the horizon only the haze is left
    float low = max(d.y, 0.0);
    quiet = mix(quiet, horizon, 0.75);
    col = mix(col, horizon * 0.8, 0.6 * exp(-low * low * 28.0));
    col = mix(quiet, col, smoothstep(-0.25, 0.05, d.y));
    return styleAtmosphere(d, horizon, quiet, col, SkyWayC.rgb, SkyTint[16], SkyTint[17]);
}
