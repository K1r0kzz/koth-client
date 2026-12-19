#version 330

// TOTALITY - the minutes when the world goes quiet. A black moon hangs in front of the sun: pearl corona, long helmet
// streamers and polar plumes, a thin rose rim, and now and then the soft swell of a diamond ring. Around it a slate
// indigo dome, high cirrus that catches the corona's light, a few bright stars, and sunset all the way round the horizon.
// Angles around the eclipse are measured in moon radii (rho); directions around it are unit vectors, so nothing has a seam.

const float TOT_RADIUS = 0.0768; // the moon's angular radius: 4.4 degrees
const vec3 TOT_CENTRE = vec3(0.0, 0.52992, 0.84805);
const vec3 TOT_RIGHT = vec3(-1.0, 0.0, 0.0);
const vec3 TOT_UP = vec3(0.0, 0.84805, -0.52992);
const vec2 TOT_TILT = vec2(0.93358, 0.35837); // cosine and sine of the angle the sun's equator leans by: 21 degrees
const float TOT_REACH = 7.0;

const int TOT_STREAMERS = 6;
// direction from the sun's equator (cosine, sine), length in moon radii, strength
const vec4 TOT_STREAMER[6] = vec4[6](
    vec4(0.9945, 0.1045, 6.6, 1.00),
    vec4(0.8829, -0.4695, 3.6, 0.72),
    vec4(0.7660, 0.6428, 2.8, 0.50),
    vec4(-0.9816, 0.1908, 4.6, 0.86),
    vec4(-0.9063, -0.4226, 5.6, 0.90),
    vec4(-0.7431, 0.6691, 2.6, 0.46));

// Fractal noise whose octaves drift on their own, every offset wrapped at the noise's period of 256 cells.
vec2 tot_fbm(vec3 p, vec3 drift, int octaves) {
    vec2 sum = vec2(0.0);
    float amp = 0.5;
    float norm = 0.0;
    float speed = 1.0;
    for (int i = 0; i < octaves; i++) {
        sum += amp * noise3x2(p + mod(drift * speed, 256.0));
        norm += amp;
        p = OCTAVE * p * 2.07 + 11.3;
        amp *= 0.5;
        speed *= 1.35;
    }
    return sum / norm;
}

// The diamond ring: x = strength 0..1, y = how far through it is, zw = its direction around the limb. One every 40 to 60 s.
vec4 tot_diamond() {
    float slot = floor(SkyTime.x / 50.0);
    vec3 h = hash3(vec3(slot, 31.0, 7.0));
    float age = (SkyTime.x - slot * 50.0 - 24.0 - 10.0 * h.x) / 8.5;
    if (age <= 0.0 || age >= 1.0) {
        return vec4(0.0, 0.0, 1.0, 0.0);
    }
    float rise = smoothstep(0.0, 0.40, age);
    float fall = 1.0 - smoothstep(0.50, 1.0, age);
    // in the upper half, to the left or to the right, sliding a little along the limb
    float side = h.y < 0.5 ? 0.0 : 1.0;
    float angle = mix(mix(0.45, 1.20, h.z), mix(1.95, 2.70, h.z), side) + (side * 2.0 - 1.0) * (age - 0.5) * 0.30;
    return vec4(rise * fall, age, cos(angle), sin(angle));
}

// The corona's light at rho in direction e (in the sun's own frame), before it is compressed for the screen.
float tot_corona(float rho, vec2 e, float px) {
    float flow = SkyTime.y;
    float inv = 1.0 / max(rho, 1.0);
    float inv2 = inv * inv;
    float inv4 = inv2 * inv2;
    float out1 = rho - 1.0;
    float narrow = smoothstep(0.0, 1.7, out1);
    float width = mix(0.36, 0.060, narrow);
    float converge = 0.62 * smoothstep(0.0, 1.4, out1);

    float streamers = 0.0;
    float turn = 0.0;
    for (int i = 0; i < TOT_STREAMERS; i++) {
        vec4 s = TOT_STREAMER[i];
        float fi = float(i);
        float along = dot(e, s.xy);
        // the stalks lean a little as they leave the sun
        float off = s.x * e.y - s.y * e.x + (fract(fi * 0.618 + 0.3) - 0.5) * 0.085 * out1 * 0.5;
        float front = smoothstep(0.0, 0.5, along);
        float breathe = 1.0 + 0.10 * sin(flow * TAU / (31.0 + 7.0 * fi) + fi * 2.4);
        float len = s.z * breathe;
        float x = off / width;
        float body = exp(-x * x);
        float tip = 1.0 - smoothstep(len * 0.25, len, rho);
        streamers += body * front * tip * s.w * breathe;
        // field lines gather into every streamer, which spreads them over the poles
        turn += x * exp(-x * x * 0.45) * width * front * converge * s.w;
    }
    float polar = e.y * e.y;
    polar *= polar;
    turn -= e.x * e.y * 0.42 * smoothstep(0.0, 1.8, out1) * polar;
    vec2 foot = rotate2(e, turn);

    // radial threads: the noise follows the field lines and is stretched far along them
    float radial = log(max(rho, 1.0));
    float creep = flow * 0.018;
    float pixel = px / (rho * TOT_RADIUS);
    float coarse = kothNoise3(vec3(foot * 5.5 + 40.0, radial * 1.1 - creep));
    float fine = kothNoise3(vec3(foot * 17.0 + 90.0, radial * 1.5 - creep * 1.3 + 5.0)) - 0.5;
    fine *= 1.0 - smoothstep(0.25, 0.9, pixel * 17.0);
    float hair = 0.0;
    if (QUALITY > 0) {
        hair = kothNoise3(vec3(foot * 44.0 + 20.0, radial * 2.2 - creep * 1.7 + 9.0)) - 0.5;
        hair *= 1.0 - smoothstep(0.25, 0.9, pixel * 44.0);
    }
    float threads = 1.0 + (coarse - 0.5) * 0.75 + fine * 0.70 + hair * 0.55;

    float plume = polar * smoothstep(0.48, 0.80, coarse * 0.45 + (fine + 0.5) * 0.55) * exp(-out1 * 1.5);
    float base = 1.9 * inv4 * inv4 * inv4 * inv2 + 0.60 * inv4 * mix(1.0, 0.55, polar) + 0.085 * inv2;
    float light = base + streamers * (0.62 * inv2 + 0.26 * inv) + plume * 0.40;
    light *= max(threads, 0.0);
    light *= 1.0 + 0.03 * sin(flow * TAU / 17.0);
    return light * (1.0 - smoothstep(TOT_REACH * 0.45, TOT_REACH, rho));
}

// The night side of the moon in earthshine: grey seas and a few pale rays, hardly brighter than black.
vec3 tot_moon(vec2 q, float day) {
    float r2 = min(dot(q, q), 1.0);
    vec3 n = vec3(q, sqrt(1.0 - r2));
    float seas = smoothstep(0.40, 0.62, tot_fbm(n * 1.7 + vec3(7.3, 2.1, 5.6), vec3(0.0), QUALITY > 0 ? 4 : 2).x);
    float light = mix(0.050, 0.022, seas);
    vec3 crater = vec3(-0.22, -0.66, 0.718);
    float away = length(n - crater);
    light += 0.020 * exp(-away * away * 420.0) + 0.007 * exp(-away * 3.2) * kothNoise3((n - crater) / max(away, 0.02) * 4.0 + 30.0);
    light *= 0.62 + 0.38 * n.z;
    return vec3(0.80, 0.90, 1.18) * light + mix(vec3(0.006, 0.007, 0.013), vec3(0.085, 0.095, 0.14), day);
}

// The rose rim: the thin chromosphere on the side the moon covers least, with three small prominences standing on it.
float tot_rose(vec2 u, float rho, float pixel) {
    float h = rho - 1.0;
    float facing = smoothstep(-0.10, 0.95, dot(u, vec2(0.834, -0.552)));
    float grain = 0.75 + 0.5 * kothNoise3(vec3(u * 30.0 + 70.0, SkyTime.y * 0.02));
    float thick = 0.017 * facing * grain;
    float wide = max(thick, pixel * 1.1);
    float rim = exp(-h * h / (wide * wide)) * thick / wide;

    float stir = SkyTime.y * 0.03;
    float ragged = kothNoise3(vec3(u * 34.0 + 12.0, h * 30.0 - stir));
    // an arch
    vec2 f = vec2(0.974, -0.226);
    vec2 p = vec2(u.x * f.y - u.y * f.x, h) / vec2(0.048, 0.074);
    float arch = (length(p) - 0.78 + (ragged - 0.5) * 0.22) / 0.20;
    float gas = (exp(-arch * arch) * 0.95 + 0.22 * (1.0 - smoothstep(0.5, 0.9, length(p)))) * step(0.0, dot(u, f));
    // a leaning plume
    f = vec2(0.545, -0.839);
    p = vec2(u.x * f.y - u.y * f.x, h) / vec2(0.030, 0.085);
    p.x -= p.y * p.y * 0.9;
    p.x /= 1.0 - 0.6 * clamp(p.y, 0.0, 1.0);
    gas += exp(-p.x * p.x * 1.8) * (1.0 - smoothstep(0.35, 1.05, p.y + (ragged - 0.5) * 0.5)) * step(0.0, dot(u, f));
    // a low hedge on the far side
    f = vec2(-0.766, 0.643);
    p = vec2(u.x * f.y - u.y * f.x, h) / vec2(0.085, 0.042);
    gas += 0.85 * exp(-p.x * p.x * 1.6) * (1.0 - smoothstep(0.30, 0.95, p.y + (ragged - 0.5) * 0.9)) * step(0.0, dot(u, f));
    return clamp(rim + gas, 0.0, 1.0);
}

// One star at most in every cell of a grid on the faces of a cube, kept away from the cell's edges and measured in pixels.
vec3 tot_stars(vec3 d, vec3 sx, vec3 sy, float cells, float density, float gain, float seed) {
    vec3 a = abs(d);
    float face;
    vec2 t;
    if (a.x >= a.y && a.x >= a.z) {
        face = d.x > 0.0 ? 0.0 : 1.0;
        t = d.zy / a.x;
    } else if (a.y >= a.z) {
        face = d.y > 0.0 ? 2.0 : 3.0;
        t = d.xz / a.y;
    } else {
        face = d.z > 0.0 ? 4.0 : 5.0;
        t = d.xy / a.z;
    }
    vec2 cell = min(floor((t * 0.5 + 0.5) * cells), cells - 1.0);
    vec3 h = hash3(vec3(cell + 3.0, face * 7.0 + seed));
    if (h.z > density) {
        return vec3(0.0);
    }
    vec2 c = (cell + 0.2 + 0.6 * h.xy) / cells * 2.0 - 1.0;
    vec3 at;
    if (face < 1.5) {
        at = vec3(1.0 - 2.0 * face, c.y, c.x);
    } else if (face < 3.5) {
        at = vec3(c.x, 5.0 - 2.0 * face, c.y);
    } else {
        at = vec3(c.x, c.y, 9.0 - 2.0 * face);
    }
    at = normalize(at) - d;
    vec3 k = hash3(vec3(cell.yx + 211.0, face * 5.0 + seed));
    float size = 0.75 + 0.45 * k.x * k.x * min(gain, 1.0);
    float q = length(vec2(dot(at, sx), dot(at, sy))) / size;
    float bright = gain * (0.25 + 0.75 * k.x * k.x);
    float twinkle = 1.0 + 0.28 * SkyAmount.w * sin(SkyTime.x * (0.7 + 1.1 * k.y) + k.z * TAU);
    vec3 tint = mix(vec3(0.80, 0.88, 1.0), vec3(1.0, 0.90, 0.78), smoothstep(0.45, 1.0, k.z));
    return tint * bright * twinkle * (exp(-q * q * 0.5) + 0.05 * exp(-q * 0.45));
}

// A planet: a small steady disc in a trace of glow.
vec3 tot_planet(vec3 d, vec3 sx, vec3 sy, vec3 at, vec3 tint, float size, float px) {
    at -= d;
    float r = length(vec2(dot(at, sx), dot(at, sy))) * px;
    float w = sqrt(size * size + px * px * 0.9);
    float g = r / (size * 5.0);
    return tint * (exp(-r * r / (w * w)) + 0.10 / (1.0 + g * g) * smoothstep(0.05, 0.0, r));
}

vec3 totalitySky(vec3 d, vec3 horizon) {
    float day = SkyState.x;
    float life = SkyAmount.w;
    vec3 dx = dFdx(d);
    vec3 dy = dFdy(d);
    float px = max(max(length(dx), length(dy)), 1.0e-5); // a pixel's angle; sx and sy turn a small step of d into pixels
    vec3 sx = dx / max(dot(dx, dx), 1.0e-12);
    vec3 sy = dy / max(dot(dy, dy), 1.0e-12);
    float up = max(d.y, 0.0);
    float toSun = dot(d, TOT_CENTRE);
    vec4 diamond = tot_diamond();

    // dome: slate indigo, deepest in the moon's shadow around the eclipse
    float shadow = smoothstep(-0.35, 1.0, toSun);
    vec3 high = mix(vec3(0.098, 0.112, 0.205), vec3(0.036, 0.043, 0.092), shadow);
    vec3 low = mix(vec3(0.150, 0.164, 0.262), vec3(0.082, 0.090, 0.158), shadow);
    high = mix(high, mix(vec3(0.31, 0.36, 0.53), vec3(0.18, 0.22, 0.37), shadow), day);
    low = mix(low, mix(vec3(0.50, 0.49, 0.64), vec3(0.36, 0.37, 0.53), shadow), day);
    vec3 dome = mix(low, high, smoothstep(0.02, 0.62, up));

    // sunset all the way round: amber on the horizon, rose above it, then mauve; uneven along the way
    float around = kothNoise3(vec3(d.xz * 1.5 + 21.0, 3.0 + mod(SkyTime.y * 0.012, 256.0)));
    float strength = 0.72 + 0.56 * around;
    float reach = 0.90 + 0.28 * kothNoise3(vec3(d.xz * 1.1 + 61.0, 8.0));
    float e = up / reach;
    vec3 sunset = vec3(1.26, 0.585, 0.10) * exp(-e * e * 46.0);
    sunset += vec3(0.62, 0.25, 0.22) * exp(-e * e * 14.0) * 0.52;
    sunset += vec3(0.25, 0.19, 0.24) * exp(-e * 4.6) * 0.36;
    sunset *= strength * mix(1.0, 0.75, day) * exp(min(d.y, 0.0) * 34.0);
    dome *= mix(0.62, 1.0, smoothstep(-0.25, 0.0, d.y));
    vec3 quiet = dome + sunset * (1.0 - dome);
    vec3 col = quiet;

    // thin bars of cloud low over the horizon, dark against the glow with a lit underside
    if (up < 0.42 && d.y > -0.05) {
        vec3 p = vec3(d.x * 2.4, d.y * 21.0, d.z * 2.4) + vec3(3.7, 9.2, 14.1);
        vec3 drift = vec3(SkyTime.x * 0.004, 0.0, SkyTime.x * 0.0025);
        float window = smoothstep(0.015, 0.07, d.y) * (1.0 - smoothstep(0.14, 0.40, d.y));
        float bars = tot_fbm(p, drift, QUALITY > 0 ? 4 : 3).x;
        float density = smoothstep(0.50, 0.70, bars) * window;
        float under = QUALITY > 0 ? tot_fbm(p - vec3(0.0, 0.34, 0.0), drift, 2).x : 0.5;
        float lit = clamp((bars - under) * 3.0 + 0.25, 0.0, 1.0);
        vec3 cloud = quiet * 0.50 + vec3(0.95, 0.48, 0.33) * lit * exp(-e * 4.0) * 0.55 * strength;
        col = mix(col, cloud, density * 0.75);
    }

    // cirrus, high and thin
    float veil = 0.0;
    if (d.y > -0.02) {
        vec2 plane = d.xz / (up + 0.30);
        vec2 wind = rotate2(plane, 0.62);
        float ct = SkyTime.x * 0.006;
        vec2 bend = tot_fbm(vec3(wind * 0.8 + 5.0, 4.0), vec3(ct, 0.0, SkyTime.y * 0.006), 2) - 0.5;
        vec3 q = vec3(wind.x * 1.3 + bend.y * 1.2, wind.y * 7.5 + wind.x * 0.8 + bend.x * 3.6, 17.0);
        float fibres = tot_fbm(q, vec3(ct * 1.3, 0.0, SkyTime.y * 0.010), STYLE_OCTAVES).x;
        float hairs = kothNoise3(vec3(q.x * 2.2 + ct * 2.0, q.y * 5.0, 3.0));
        hairs = mix(0.5, hairs, 1.0 - smoothstep(0.2, 0.7, px * 38.0 / (up + 0.30)));
        float patches = kothNoise3(vec3(wind * vec2(1.0, 1.7) + vec2(50.0 + ct, 8.0), 2.0)) * 0.7 + 0.3 * (bend.x + 0.5);
        patches = smoothstep(0.36, 0.72, patches);
        veil = smoothstep(0.36, 0.78, fibres) * (0.65 + 0.70 * hairs) * (0.10 + 0.90 * patches) * smoothstep(0.04, 0.26, d.y);
    }
    float near = max(toSun, 0.0);
    float near4 = near * near * near * near;
    float glow = near4 * near4 * near4;
    vec3 lining = vec3(0.33, 0.37, 0.46) * (0.35 + 0.45 * day) + vec3(0.78, 0.82, 0.95) * glow * (0.42 + 0.14 * diamond.x);
    lining += vec3(0.95, 0.50, 0.34) * exp(-e * 3.6) * 0.50 * strength;

    // a few bright stars and planets behind the veil
    float clear = smoothstep(0.10, 0.36, d.y) * mix(1.0, 0.25, day) * (1.0 - 0.6 * veil);
    if (clear > 0.002) {
        vec3 stars = tot_stars(d, sx, sy, 8.0, 0.30, 1.35, 1.0);
        if (QUALITY > 0) {
            stars += tot_stars(d, sx, sy, 20.0, 0.20, 0.36, 2.0);
        }
        col += stars * clear * 0.85;
    }
    vec3 planets = tot_planet(d, sx, sy, vec3(-0.4042, 0.2924, 0.8668), vec3(1.0, 0.97, 0.90), 0.0027, px);
    planets += tot_planet(d, sx, sy, vec3(0.4384, 0.7193, 0.5390), vec3(1.0, 0.90, 0.76), 0.0022, px) * 0.85;
    planets += tot_planet(d, sx, sy, vec3(-0.3090, 0.5736, -0.7586), vec3(1.0, 0.74, 0.56), 0.0018, px) * 0.75;
    col += planets * smoothstep(0.08, 0.25, d.y) * mix(1.0, 0.6, day) * (1.0 - 0.5 * veil);

    col += lining * veil * (1.0 - col);

    // the eclipse
    vec2 v = vec2(dot(d, TOT_RIGHT), dot(d, TOT_UP));
    float s = length(v);
    float rho = atan(s, toSun) / TOT_RADIUS;
    vec3 calm = quiet;
    // the corona's wide, very faint aureole
    float aureole = 0.16 / (1.0 + rho * rho * 0.10) * smoothstep(16.0, 2.0, rho);
    vec3 halo = vec3(0.60, 0.68, 0.92) * aureole;
    col += halo * (1.0 - col);
    calm += halo * (1.0 - calm);
    if (rho < TOT_REACH) {
        vec2 u = v / max(s, 1.0e-6);
        float pixel = px / TOT_RADIUS;
        vec2 axis = vec2(TOT_TILT.x * u.x + TOT_TILT.y * u.y, TOT_TILT.x * u.y - TOT_TILT.y * u.x);
        float corona = 1.0 - exp(-1.25 * tot_corona(rho, axis, px));
        vec3 pearl = mix(vec3(0.70, 0.78, 0.98), vec3(1.0, 0.975, 0.94), smoothstep(0.05, 0.75, corona));
        vec3 light = pearl * corona * 0.97 * (1.0 - 0.48 * diamond.x);
        col += light * (1.0 - col * 0.8);
        calm += light * 0.85 * (1.0 - calm);

        float rose = tot_rose(u, rho, pixel) * (0.92 - 0.2 * day);
        col = mix(col, vec3(1.0, 0.36, 0.43), rose);
        calm = mix(calm, vec3(1.0, 0.42, 0.46), rose * 0.6);

        float cover = clamp((1.0 - rho) / pixel + 0.5, 0.0, 1.0);
        vec3 moon = tot_moon(u * min(rho, 1.0), day);
        col = mix(col, moon, cover);
        calm = mix(calm, moon, cover);

        if (diamond.x > 0.0) {
            // sunlight through the valleys of the moon's edge: a sliver that breaks into beads at its ends
            float from = 1.0 - dot(u, diamond.zw);
            float hills = kothNoise3(vec3(u * 26.0 + 33.0, 1.0)) * 0.7 + kothNoise3(vec3(u * 61.0 + 80.0, 1.0)) * 0.3;
            float depth = diamond.x * 0.020 - from * 0.30 - hills * 0.014;
            float wide = max(0.013, pixel);
            float h = rho - 1.004;
            float sliver = smoothstep(0.0, 0.005, depth) * exp(-h * h / (wide * wide));
            float r = length(u * rho - diamond.zw * 1.006);
            float power = diamond.x * diamond.x;
            float core = exp(-r * r / (0.0016 + 0.0075 * power));
            float flare = 0.62 / (1.0 + r * r * 34.0) + 0.24 / (1.0 + r * r * 3.2) - 0.030;
            float outside = mix(0.30, 1.0, smoothstep(0.90, 1.03, rho));
            float bloom = power * (1.15 * core + max(flare, 0.0) * outside);
            float sun = 1.0 - exp(-1.6 * (sliver * 1.4 + bloom));
            col += mix(vec3(1.0, 0.93, 0.82), vec3(1.0, 0.99, 0.97), sun) * sun * (1.0 - col);
        }
    }
    return styleAtmosphere(d, horizon, calm, col, vec3(0.80, 0.84, 1.0), SkyTint[18], SkyTint[19]);
}
