#version 330

// SUPERNOVA - the remnant of an exploded star: torn shells of glowing threads around a neutron star. The web is a
// ridged field (every octave only grows on the crests of the one before), laid out around the heart: two axes are the
// direction, the third is the distance, so sliding along it makes the threads travel outwards without end or seam.
// Rose hydrogen at the front, teal oxygen behind it, a gold web inside; each thread sits in its own faint glow.

const vec3 SNV_HEART = vec3(0.0, 0.61566, 0.78801);
const vec3 SNV_UP = vec3(0.0, 0.78801, -0.61566);

const int SNV_OCTAVES = QUALITY > 1 ? 6 : (QUALITY > 0 ? 5 : 4);

// Two smooth values, each -0.5..0.5; repeats every 256 units. Reads the texture's corners and blends them here: the
// GPU's own filter has only 256 steps per cell, which would show as steps in lines this thin.
vec2 snvNoise(vec3 x) {
    vec3 p = floor(x);
    vec3 f = x - p;
    f = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    ivec2 i = ivec2(mod(p.xy + vec2(37.0, 17.0) * p.z, 256.0));
    ivec2 j = (i + 1) & 255;
    vec4 low = mix(texelFetch(NoiseSampler, i, 0), texelFetch(NoiseSampler, ivec2(j.x, i.y), 0), f.x);
    vec4 high = mix(texelFetch(NoiseSampler, ivec2(i.x, j.y), 0), texelFetch(NoiseSampler, j, 0), f.x);
    vec4 t = mix(low, high, f.y);
    return mix(t.xz, t.yw, f.z) - 0.5;
}

// Two webs of threads at once (x and y), 0..about 1. `size` is how much of p one pixel covers.
vec2 snvWeb(vec3 p, float size, float sharp, out vec2 body) {
    vec2 sum = vec2(0.0);
    vec2 crest = vec2(1.0);
    float amount = 1.0;
    float total = 0.0;
    body = vec2(0.0);
    for (int i = 0; i < SNV_OCTAVES; i++) {
        vec2 n = snvNoise(p);
        float blur = size * 0.8;
        vec2 ridge = exp(-sqrt(n * n + blur * blur) * sharp);
        sum += ridge * crest * amount;
        total += amount;
        if (i < 2) {
            body += ridge * crest * 0.5;
        }
        crest = min(ridge * 1.7 + 0.06, 1.0);
        amount *= 0.80;
        // only the direction is turned: the distance keeps whole steps, so its wrap stays invisible
        p.xy = rotate2(p.xy, 1.1) * 2.0 + 7.3 + n.yx * 0.55;
        p.z = p.z * 2.0 + 5.0;
        size *= 2.0;
    }
    return sum / total;
}

// ------------------------------------------------------------------------------------------------------------ stars

// One star at most per cell of a cube grid; it stays a quarter cell inside, so no cell or face border can cut it.
vec3 snvStars(vec3 d, vec3 sx, vec3 sy, float cells, float density, float size, float seed, float time, float spikes) {
    vec3 a = abs(d);
    vec3 n = a.x >= a.y && a.x >= a.z ? d.yzx : (a.y >= a.z ? d.zxy : d.xyz);
    float face = (a.x >= a.y && a.x >= a.z ? 0.0 : (a.y >= a.z ? 2.0 : 4.0)) + (n.z > 0.0 ? 0.0 : 1.0);
    vec2 g = (n.xy / abs(n.z) * 0.5 + 0.5) * cells;
    vec2 cell = min(floor(g), cells - 1.0);
    vec3 h = hash3(vec3(cell, face + seed * 8.0));
    if (h.z > density) {
        return vec3(0.0);
    }
    vec2 at = (cell + 0.25 + 0.5 * h.xy) / cells * 2.0 - 1.0;
    vec3 s = normalize(vec3(at, sign(n.z)));
    s = face < 2.0 ? s.zxy : (face < 4.0 ? s.yzx : s);
    vec2 o = vec2(dot(s - d, sx), dot(s - d, sy));
    float r2 = dot(o, o);
    float reach = spikes > 0.0 ? 16.0 : 6.0;
    if (r2 > reach * reach) {
        return vec3(0.0);
    }
    vec3 k = hash3(vec3(cell.yx + 173.0, face + seed * 8.0 + 4.0));
    float bright = 0.16 + 0.84 * k.x * k.x * k.x;
    float twinkle = 1.0 + 0.35 * SkyAmount.w * sin(time * (0.7 + 1.6 * k.y) + k.z * 40.0);
    float shape = exp(-r2 / (2.0 * size * size)) + 0.07 * bright * exp(-sqrt(r2) / (size * 2.4));
    vec2 c = abs(o);
    shape += spikes * bright * 0.30 * (exp(-c.x * c.x * 1.4 - c.y / 3.0) + exp(-c.y * c.y * 1.4 - c.x / 3.0)) * (1.0 - smoothstep(9.0, 16.0, c.x + c.y));
    // blue-white giants, white and pale yellow suns, a few orange ones
    vec3 tint = k.y < 0.38 ? vec3(0.70, 0.82, 1.0) : (k.y < 0.70 ? vec3(0.96, 0.97, 1.0) : (k.y < 0.88 ? vec3(1.0, 0.90, 0.74) : vec3(1.0, 0.70, 0.50)));
    return tint * bright * twinkle * shape;
}

// --------------------------------------------------------------------------------------------------------------- sky

vec3 supernovaSky(vec3 d, vec3 horizon) {
    float day = SkyState.x;
    float life = SkyAmount.w;
    float time = SkyTime.y;
    vec3 ddx = dFdx(d);
    vec3 ddy = dFdy(d);
    float px = max(length(ddx), length(ddy));
    float above = smoothstep(-0.22, 0.02, d.y);

    // The sky around the heart laid flat (equal-area, smooth everywhere but at the far side, deep below the horizon);
    // 1 = the rim of the remnant.
    float facing = dot(d, SNV_HEART);
    vec2 flat2 = vec2(-d.x, dot(d, SNV_UP)) / sqrt(max((1.0 + facing) * 0.5, 0.004));
    vec2 q = rotate2(flat2, 0.45) / vec2(1.02, 0.84);
    float heart = length(q);
    vec2 bend = snvNoise(vec3(q * 1.25 + 5.3, 2.4 + time * 0.008));
    vec2 ripple = snvNoise(vec3(q * 3.0 + bend * 1.6 + 11.7, 7.1 - time * 0.012));
    vec2 around = normalize(q + bend * 0.22 * heart + vec2(1.0e-5));

    // Rings of light the neutron star sends out: each one lights up the threads it passes.
    float beat = SkyTime.x / 13.0;
    float ring = 0.0;
    for (int i = 0; i < 2; i++) {
        float age = fract(beat + 0.5 * float(i));
        float front = heart + (bend.x + ripple.y * 0.35) * 0.10 * smoothstep(0.0, 0.5, heart) - (0.02 + 1.1 * age * (1.5 - 0.5 * age));
        float edge = front > 0.0 ? front / 0.010 : front / 0.055;
        ring += exp(-edge * edge) * smoothstep(0.0, 0.08, age) * (1.0 - age) * (1.0 - age);
    }
    float lift = 1.0 + 2.0 * ring;

    vec3 light = vec3(0.0);

    // where each gas lies: torn shells, never closed rings
    float r = heart + bend.x * 0.46 + ripple.x * 0.16;
    vec2 torn = smoothstep(vec2(-0.20, -0.18), vec2(0.20, 0.22), bend.yx + ripple.yx * 0.45 + vec2(0.05, 0.02));
    float outer = smoothstep(0.42, 0.86, r) * (1.0 - smoothstep(0.96, 1.30, r)) * (0.30 + 0.70 * torn.x);
    float inner = smoothstep(0.22, 0.56, r) * (1.0 - smoothstep(0.66, 1.02, r)) * (0.28 + 0.72 * torn.y);
    float core = (1.0 - smoothstep(0.16, 0.66, heart + ripple.y * 0.35)) * smoothstep(0.0, 0.10, heart);

    float flow = mod(time * 0.020, 256.0);
    vec2 glow;
    vec2 web = snvWeb(vec3(around * 1.55 + bend * 0.5 + 20.0, r * 2.6 - flow), px * 2.6, 9.0, glow);
    vec2 thread = pow(smoothstep(0.07, 0.70, web), vec2(1.9));
    vec2 hot = thread * thread;
    light += (vec3(0.96, 0.20, 0.27) * thread.x * 1.7 + vec3(1.0, 0.66, 0.50) * hot.x * 1.5 + vec3(0.30, 0.035, 0.10) * glow.x * 1.0) * outer * lift;
    light += (vec3(0.12, 0.62, 0.72) * thread.y * 1.6 + vec3(0.70, 1.0, 0.96) * hot.y * 1.2 + vec3(0.015, 0.11, 0.19) * glow.y * 1.1) * inner * lift;
    // far from the heart: old, cold wisps the blast has long left behind
    float far = smoothstep(1.02, 1.5, r) * smoothstep(-0.30, 0.25, bend.y + ripple.x * 0.5);
    light += (mix(vec3(0.42, 0.20, 0.52), vec3(0.16, 0.36, 0.56), smoothstep(-0.2, 0.2, bend.x)) * thread.x * 0.75 + vec3(0.07, 0.04, 0.13) * glow.x) * far;
    if (core > 0.001) {
        // the web of the core: finer, gold, held together by the star's wind
        vec2 goldGlow;
        vec2 gold = pow(smoothstep(0.08, 0.74, snvWeb(vec3(q * 3.1 + bend * 0.8 + 60.0, 11.0 - flow), px * 3.6, 8.0, goldGlow)), vec2(2.2));
        light += (vec3(1.0, 0.60, 0.26) * gold.x * 1.1 + vec3(0.50, 0.34, 0.95) * gold.y * 0.7 + vec3(0.10, 0.05, 0.12) * goldGlow.x * 0.6) * core * lift;
    }

    // the pale wind nebula around the star, and the star
    light += vec3(0.16, 0.10, 0.24) * exp(-heart * heart * 16.0) * (0.55 + ripple.x * 0.8);
    float off = length(d - SNV_HEART);
    float pulse = 0.5 + 0.5 * sin(SkyTime.x * TAU / 3.25);
    light += vec3(0.62, 0.66, 0.95) * ring * 0.045;
    float star = exp(-off * off / (2.0 * (px * px + 0.0000030)));
    light += vec3(1.0, 0.95, 0.90) * star * (1.5 + 0.8 * life * pulse) + vec3(0.95, 0.72, 0.60) * (0.16 + 0.10 * pulse) / (1.0 + off * off / 0.00005);

    vec3 quiet = mix(vec3(0.014, 0.013, 0.028), vec3(0.125, 0.122, 0.225), day);
    float xx = dot(ddx, ddx), yy = dot(ddy, ddy), xy = dot(ddx, ddy);
    float det = max(xx * yy - xy * xy, 1.0e-20);
    vec3 sx = (ddx * yy - ddy * xy) / det;
    vec3 sy = (ddy * xx - ddx * xy) / det;
    vec3 stars = snvStars(d, sx, sy, 64.0, 0.50, 0.62, 1.0, SkyTime.x, 0.0) * 0.45;
    stars += snvStars(d, sx, sy, 24.0, 0.42, 0.78, 2.0, SkyTime.x, 0.0) * 0.9;
    if (QUALITY > 0) {
        stars += snvStars(d, sx, sy, 9.0, 0.34, 1.0, 3.0, SkyTime.x, QUALITY > 1 ? 1.0 : 0.0) * 1.3;
    }
    light = light * mix(1.0, 0.6, day) + stars * mix(1.0, 0.30, day);
    vec3 col = quiet + (1.0 - quiet) * (1.0 - exp(-light * above));
    return styleAtmosphere(d, horizon, quiet, col, vec3(0.85, 0.75, 1.0), SkyTint[20], SkyTint[21]);
}
