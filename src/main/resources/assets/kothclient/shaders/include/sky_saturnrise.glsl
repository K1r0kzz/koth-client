#version 330

// SATURNRISE - the view from a moon close to a giant ringed planet. Planet, rings, shadows and moons are one real
// scene in units of the planet's radius, traced analytically: the rings pass overhead because the viewer stands just
// below their plane, and every shadow falls where the light puts it.

const float SATR_DIST = 2.02;      // from the viewer to the planet's centre
const float SATR_FLAT = 0.94;      // polar radius
const float SATR_RISE = 0.2419;    // sine of the planet's elevation
const float SATR_TILT = 0.2588;    // sine of the angle between the line to the planet and the ring plane
const float SATR_ROLL = 0.2250;    // how far the rings lean to one side (radians)
const float SATR_GAP = 1.742;      // the gap the small moon keeps open
const float SATR_GAP_HALF = 0.0095;

const vec3 SATR_P = vec3(0.0, SATR_RISE, sqrt(1.0 - SATR_RISE * SATR_RISE));
const vec3 SATR_N = SATR_TILT * SATR_P + sqrt(1.0 - SATR_TILT * SATR_TILT)
    * (cos(SATR_ROLL) * vec3(0.0, SATR_P.z, -SATR_P.y) + sin(SATR_ROLL) * vec3(-1.0, 0.0, 0.0));
const vec3 SATR_C = -SATR_DIST * SATR_P;                // the viewer, seen from the planet's centre
const vec3 SATR_L = vec3(0.9895, -0.0950, -0.1090);      // towards the sun: a little below the horizon in the east

// Share of a pixel of width w around x that lies between lo and hi.
float satrSpan(float x, float lo, float hi, float w) {
    return clamp((min(hi, x + w * 0.5) - max(lo, x - w * 0.5)) / w, 0.0, 1.0);
}

// One octave of ringlets, gone before its period gets close to a pixel.
vec2 satrRinglet(float r, float freq, float row, float w) {
    float keep = 1.0 - smoothstep(0.35, 1.0, freq * w);
    if (keep <= 0.0) {
        return vec2(0.0);
    }
    float x = r * freq;
    float i = floor(x);
    float f = x - i;
    f = f * f * (3.0 - 2.0 * f);
    return (textureLod(NoiseSampler, vec2(i + f + 0.5, row + 0.5) / 256.0, 0.0).xz * 2.0 - 1.0) * keep;
}

// The rings at radius r, averaged over a width w: x = optical depth, y = how pale the ice is, z = finest relief.
vec3 satrRings(float r, float w, int octaves) {
    w = max(w, 0.00001);
    vec2 broad = satrRinglet(r, 19.0, 11.0, w) + 0.6 * satrRinglet(r, 47.0, 37.0, w);
    vec2 fine = satrRinglet(r, 118.0, 71.0, w);
    if (octaves > 3) {
        fine += 0.8 * satrRinglet(r, 290.0, 103.0, w);
    }
    if (octaves > 4) {
        fine += 0.65 * satrRinglet(r, 710.0, 151.0, w);
    }
    float c = satrSpan(r, 1.205, 1.352, w);
    float b = satrSpan(r, 1.352, 1.590, w);
    float division = satrSpan(r, 1.590, 1.626, w);
    float a = satrSpan(r, 1.626, 1.800, w);
    float f = satrSpan(r, 1.8315, 1.8350, w);
    float tauC = mix(0.05, 0.26, smoothstep(1.205, 1.352, r)) * exp(broad.x * 0.75 + fine.x * 0.55);
    float tauB = mix(0.85, 1.75, smoothstep(1.36, 1.50, r)) * exp(broad.x * 0.55 + fine.x * 0.80);
    float tauA = mix(0.72, 0.44, smoothstep(1.64, 1.80, r)) * exp(broad.x * 0.20 + fine.x * 0.42);
    float tau = c * tauC + b * tauB + a * tauA + division * 0.085 * exp(broad.x + fine.x) + f * 0.5;
    // real gaps: one kept open by the shepherd, a few narrow ones where resonances clear the ice
    tau *= 1.0 - satrSpan(r, SATR_GAP - SATR_GAP_HALF, SATR_GAP + SATR_GAP_HALF, w);
    tau *= 1.0 - 0.95 * satrSpan(r, 1.7835, 1.7862, w);
    tau *= 1.0 - 0.90 * satrSpan(r, 1.3000, 1.3052, w);
    tau *= 1.0 - 0.80 * satrSpan(r, 1.5775, 1.5800, w);
    float pale = c * 0.12 + b * (0.72 + 0.20 * broad.y) + a * 0.52 + division * 0.3 + f * 0.8 + 0.10 * fine.y;
    return vec3(tau, pale, fine.x);
}

// Sunlight left behind the planet at q (1 = full light).
float satrEclipse(vec3 q) {
    float along = dot(q, SATR_L);
    vec3 off = q - SATR_L * along;
    off += SATR_N * dot(off, SATR_N) * (1.0 / SATR_FLAT - 1.0);
    return along > 0.0 ? 1.0 : smoothstep(0.985, 1.035, length(off));
}

// Cloud bands: rgb = colour of the cloud tops at p (on the unit sphere, y = towards the north pole).
vec3 satrClouds(vec3 p, float px) {
    float lat = p.y;
    float turn = TAU * fract(SkyTime.x / 1500.0);
    // Neighbouring bands drift at different speeds. Two copies of the shear, half a cycle apart, take turns, so the
    // clouds never wind up.
    float jet = sin(lat * 15.0 + 0.6) * 0.6 + sin(lat * 27.0 + 2.0) * 0.4;
    float cycle = SkyTime.y / 240.0;
    vec4 sum = vec4(0.0);
    float norm = 0.0;
    for (int i = 0; i < 2; i++) {
        float phase = fract(cycle + float(i) * 0.5);
        float weight = 1.0 - abs(phase * 2.0 - 1.0);
        vec3 q = p;
        q.xz = rotate2(q.xz, turn + jet * (phase - 0.5) * 0.62);
        q += float(i) * vec3(3.7, 0.0, 9.1);
        vec2 eddy = noise3x2(q * vec3(5.0, 15.0, 5.0) + 3.0) - 0.5;
        vec3 s = q * vec3(9.0, 34.0, 9.0) + vec3(eddy.x * 2.6, eddy.y * 2.2, eddy.y * 2.6);
        vec2 curl = noise3x2(s) - 0.5;
        vec2 wisp = vec2(0.0);
        if (QUALITY > 0) {
            wisp = (noise3x2(s * vec3(2.3, 2.1, 2.3) + vec3(curl.y, curl.x, -curl.y) * 2.2) - 0.5) * (1.0 - smoothstep(0.010, 0.030, px));
        }
        if (QUALITY > 1) {
            wisp += 0.6 * (noise3x2(s * vec3(5.0, 4.6, 5.0) + vec3(curl.x, wisp.y, curl.y) * 3.0) - 0.5) * (1.0 - smoothstep(0.004, 0.012, px));
        }
        sum += vec4(eddy.x, curl.x, wisp.x, wisp.y) * weight;
        norm += weight * weight;
    }
    sum /= sqrt(norm);
    float shifted = lat + sum.x * 0.030 + sum.y * 0.022 + sum.z * 0.010;
    float belts = kothNoise2(vec2(shifted * 7.0 + 40.0, 5.5)) * 0.6 + kothNoise2(vec2(shifted * 17.0 + 9.0, 21.5)) * 0.4;
    float stripes = kothNoise2(vec2(shifted * 46.0 + 90.0, 33.5)) - 0.5;
    float tone = smoothstep(0.26, 0.72, belts + stripes * 0.30 + sum.w * 0.16 + sum.y * 0.12);
    float rose = smoothstep(0.35, 0.75, kothNoise2(vec2(shifted * 9.0 + 70.0, 47.5)));
    vec3 sand = mix(vec3(0.40, 0.205, 0.125), vec3(0.43, 0.185, 0.165), rose);
    vec3 cream = mix(vec3(0.93, 0.76, 0.55), vec3(0.88, 0.67, 0.54), rose * 0.7);
    vec3 col = mix(sand, cream, tone);
    // the poles are cooler and darker
    return mix(col, vec3(0.42, 0.33, 0.36), smoothstep(0.55, 1.0, abs(lat)) * 0.6);
}

// A small moon: rgb = its light, a = how much of the pixel it covers.
vec4 satrMoon(vec3 d, vec3 centre, float radius, float px, vec3 tint, float seed) {
    float c = dot(d, centre);
    if (c < 1.0 - radius * radius) {
        return vec4(0.0);
    }
    vec3 off = (d - centre * c) / radius;
    float r2 = dot(off, off);
    float cover = clamp((1.0 - sqrt(r2)) * radius / px + 0.5, 0.0, 1.0);
    if (cover <= 0.0) {
        return vec4(0.0);
    }
    vec3 n = off - centre * sqrt(max(1.0 - r2, 0.0));
    float relief = kothNoise3(n * 3.1 + seed) * 0.6 + kothNoise3(n * 8.0 + seed * 1.7) * 0.4;
    float light = smoothstep(-0.02, 0.9, dot(n, SATR_L) + (relief - 0.5) * 0.16);
    return vec4(tint * (0.62 + 0.55 * relief) * light, cover);
}

float satrCdf(float x) {
    return 1.0 / (1.0 + exp(-1.702 * x));
}

// One layer of stars on a cube-map grid, at most one per cell and never near its edge. A star is integrated over the
// pixel's square, so it stays equally bright while it moves.
vec3 satrStars(vec3 c, vec3 sx, vec3 sy, float cells, float density, float gain, float sigma, float seed) {
    vec3 a = abs(c);
    float face;
    vec2 uv;
    if (a.x >= a.y && a.x >= a.z) {
        face = c.x > 0.0 ? 0.0 : 1.0;
        uv = c.yz / a.x;
    } else if (a.y >= a.z) {
        face = c.y > 0.0 ? 2.0 : 3.0;
        uv = c.xz / a.y;
    } else {
        face = c.z > 0.0 ? 4.0 : 5.0;
        uv = c.xy / a.z;
    }
    vec2 cell = min(floor((uv * 0.5 + 0.5) * cells), cells - 1.0);
    vec3 h = hash3(vec3(cell, face + seed * 8.0));
    if (h.z > density) {
        return vec3(0.0);
    }
    vec2 at = (cell + 0.25 + 0.5 * h.xy) / cells * 2.0 - 1.0;
    float side = mod(face, 2.0) < 0.5 ? 1.0 : -1.0;
    vec3 s = normalize(face < 1.5 ? vec3(side, at) : (face < 3.5 ? vec3(at.x, side, at.y) : vec3(at, side)));
    vec2 o = vec2(dot(s - c, sx), dot(s - c, sy));
    float far = dot(o, o);
    if (far > 90.0) {
        return vec3(0.0);
    }
    vec3 k = hash3(vec3(cell.yx + 173.0, face + seed * 8.0 + 4.0));
    vec2 hi = (o + 0.5) / sigma;
    vec2 lo = (o - 0.5) / sigma;
    float shape = (satrCdf(hi.x) - satrCdf(lo.x)) * (satrCdf(hi.y) - satrCdf(lo.y)) * TAU * sigma * sigma;
    float bright = gain * (0.16 + 0.84 * k.x * k.x * k.x);
    shape += 0.05 * bright * exp(-sqrt(far) / 1.8) * (1.0 - smoothstep(40.0, 90.0, far));
    float twinkle = 1.0 + SkyAmount.w * 0.35 * sin(TAU * fract(SkyTime.x * (0.11 + 0.23 * k.y)) + k.z * 40.0);
    vec3 tint = k.z < 0.55 ? vec3(0.93, 0.94, 1.0) : (k.z < 0.8 ? vec3(0.76, 0.84, 1.0) : vec3(1.0, 0.85, 0.72));
    return tint * bright * twinkle * shape;
}

// A far spiral galaxy, seen at a slant.
vec3 satrGalaxy(vec3 c) {
    const vec3 centre = vec3(0.1640, 0.5446, -0.8225);
    float cd = dot(c, centre);
    if (cd < 0.955) {
        return vec3(0.0);
    }
    const vec3 right = vec3(0.9807, 0.0, 0.1955);
    vec2 q = rotate2(vec2(dot(c, right), dot(c, cross(centre, right))) / (cd * 0.150), 0.55);
    q.y *= 2.5;
    float r = length(q);
    float edge = 1.0 - smoothstep(0.9, 1.75, r);
    if (edge <= 0.0) {
        return vec3(0.0);
    }
    // the angle only ever enters through whole turns, so there is no seam
    float wind = log(r + 0.05) * 3.4 + TAU * fract(SkyTime.x / 5200.0);
    vec2 arm = rotate2(q / max(r, 0.0001), -wind);
    float spiral = 0.5 + 0.5 * (arm.x * arm.x - arm.y * arm.y);
    float grain = kothNoise3(vec3(q * 6.0, 4.0)) * 0.6 + kothNoise3(vec3(q * 17.0, 9.0)) * 0.4;
    float disc = exp(-r * 2.6) * mix(0.35, 1.25, spiral * smoothstep(0.05, 0.35, r)) * (0.45 + 1.1 * grain);
    vec3 col = mix(vec3(0.62, 0.50, 0.52), vec3(0.36, 0.42, 0.66), smoothstep(0.05, 0.6, r)) * disc;
    return (col * 0.62 + vec3(0.95, 0.80, 0.66) * 0.42 * exp(-r * r * 42.0)) * edge;
}

vec3 saturnriseSky(vec3 d, vec3 horizon) {
    float day = SkyState.x;
    vec3 dx = dFdx(d);
    vec3 dy = dFdy(d);
    float px = max(max(length(dx), length(dy)), 0.00001);
    float up = max(d.y, 0.0);

    // ---- air: dusk around the sun below the horizon, thinning into space
    float toSun = dot(d, SATR_L);
    float glow = exp(-abs(d.y) * 5.0) * smoothstep(-0.35, 1.0, toSun) * smoothstep(-0.25, 0.05, d.y);
    vec3 air = mix(vec3(0.014, 0.015, 0.040), vec3(0.085, 0.095, 0.19), day);
    air += mix(vec3(0.060, 0.050, 0.105), vec3(0.20, 0.20, 0.27), day) * exp(-up * 2.6);
    air += mix(vec3(0.30, 0.165, 0.175), vec3(0.34, 0.24, 0.22), day) * glow * glow;
    air = mix(air, horizon, 0.62 * exp(-abs(d.y) * 4.5));
    air += vec3(0.16, 0.085, 0.045) * pow(max(toSun, 0.0), 8.0) * exp(-abs(d.y) * 7.0) * smoothstep(-0.12, 0.04, d.y);

    vec3 col = vec3(0.0);
    float ground = smoothstep(0.0, 0.03, d.y);
    if (ground > 0.0) {
        // ---- the planet: the ray in a space where it is a sphere
        float squash = 1.0 / SATR_FLAT - 1.0;
        vec3 o = SATR_C + SATR_N * dot(SATR_C, SATR_N) * squash;
        vec3 v = d + SATR_N * dot(d, SATR_N) * squash;
        float vv = dot(v, v);
        float tca = -dot(o, v) / vv;
        float miss = length(o + v * tca);          // closest approach to the centre
        float limb = px * SATR_DIST;
        float disc = tca > 0.0 ? clamp((1.0 - miss) / limb + 0.5, 0.0, 1.0) : 0.0;

        // ---- the rings: where the ray meets their plane, and how wide a pixel is there
        float dn = dot(d, SATR_N);
        float ringT = dn > 0.004 ? SATR_DIST * SATR_TILT / dn : 0.0;
        vec3 q = SATR_C + d * ringT;
        float r = length(q);
        vec4 ring = vec4(0.0);
        if (ringT > 0.0 && r > 1.19 && r < 1.85) {
            vec3 grad = (q - SATR_N * dot(q, d) / dn) * (ringT / r);
            float w = length(vec2(dot(grad, dx), dot(grad, dy))) * 1.15;

            // the shepherd raises waves along the edges of its gap
            float orbit = 4.35 + 0.55 * sin(TAU * fract(SkyTime.x / 2900.0));
            vec3 e1 = normalize(cross(SATR_N, SATR_P));
            vec3 e2 = cross(e1, SATR_N);
            vec3 shepherd = (e1 * cos(orbit) + e2 * sin(orbit)) * SATR_GAP;
            vec3 tangent = cross(SATR_N, shepherd) / SATR_GAP;
            float ahead = dot(q - shepherd, tangent);
            float wave = exp(-abs(ahead) * 9.0) * sin(ahead * 95.0) * smoothstep(0.0, 0.03, ahead * sign(SATR_GAP - r));
            float bent = r + wave * 0.0022 * exp(-pow((r - SATR_GAP) / 0.016, 2.0));

            vec3 ice = satrRings(bent, w, QUALITY > 1 ? 5 : (QUALITY > 0 ? 4 : 3));
            float mu = max(dn, 0.06);
            float mu0 = -dot(SATR_L, SATR_N);
            float opacity = 1.0 - exp(-ice.x / mu);
            // single scattering by a slab, plus forward scattering by its dust towards the sun
            float slab = (1.0 - exp(-ice.x * (1.0 / mu + 1.0 / mu0))) * mu0 / (mu + mu0);
            float forward = pow(max(0.5 + 0.5 * toSun, 0.0), 5.0);
            float light = slab * (1.15 + 1.5 * forward) + (1.0 - exp(-ice.x * 2.0)) * 0.20;
            // spokes: faint shadows of levitated dust that turn with the planet
            vec2 around = rotate2(vec2(dot(q, e1), dot(q, e2)) / r, -TAU * fract(SkyTime.x / 1700.0));
            float spoke = kothNoise3(vec3(around * 13.0, r * 3.0 + 5.0));
            light *= 1.0 - 0.20 * smoothstep(0.55, 0.85, spoke) * smoothstep(1.36, 1.42, r) * (1.0 - smoothstep(1.50, 1.58, r));
            float sun = satrEclipse(q);
            vec3 tint = mix(vec3(0.42, 0.225, 0.20), vec3(1.0, 0.775, 0.575), clamp(ice.y, 0.0, 1.0));
            tint *= 1.0 + 0.22 * ice.z;
            vec3 lit = tint * light * mix(vec3(0.010, 0.011, 0.020), vec3(1.0), vec3(pow(sun, 0.85), sun, pow(sun, 1.2)));
            ring = vec4(pow(lit, vec3(1.0 / 2.2)), opacity);
        }

        // ---- deep space behind it all
        float through = (1.0 - disc) * (1.0 - ring.a);
        vec3 c = styleDirection(d, 0.0006);
        if (through > 0.003) {
            vec3 cx = styleDirection(dx, 0.0006);
            vec3 cy = styleDirection(dy, 0.0006);
            float xx = dot(cx, cx), xy = dot(cx, cy), yy = dot(cy, cy);
            float area = max(xx * yy - xy * xy, 1.0e-20);
            vec3 sx = (cx * yy - cy * xy) / area;
            vec3 sy = (cy * xx - cx * xy) / area;
            vec3 stars = satrStars(c, sx, sy, 70.0, 0.55, 0.42, 0.62, 1.0);
            stars += satrStars(c, sx, sy, 26.0, 0.50, 1.00, 0.72, 2.0);
            if (QUALITY > 1) {
                stars += satrStars(c, sx, sy, 140.0, 0.42, 0.17, 0.60, 3.0);
            }
            col = (stars + satrGalaxy(c)) * mix(1.0, 0.16, day) * smoothstep(0.02, 0.30, d.y);
        }

        if (disc < 1.0 && miss < 1.16 && tca > 0.0) {
            // air glowing above the limb, only where the sun reaches it
            float height = max(miss - 1.0, 0.0);
            vec3 edge = normalize(o + v * tca);
            float day0 = smoothstep(-0.22, 0.55, dot(edge, SATR_L));
            vec3 halo = vec3(1.0, 0.74, 0.60) * exp(-height / 0.0065) * 0.60 + vec3(0.60, 0.46, 0.62) * exp(-height / 0.030) * 0.16;
            col += halo * day0 * (1.0 - disc);
        }
        bool front = ringT < tca;
        if (!front) {
            col = mix(col, ring.rgb, ring.a);
        }
        if (disc > 0.0) {
            float t = tca - sqrt(max(1.0 - miss * miss, 0.0) / vv);
            vec3 s = o + v * t;                    // on the unit sphere
            vec3 p = SATR_C + d * t;               // the real point
            vec3 n = normalize(s + SATR_N * dot(s, SATR_N) * squash);
            float facing = max(-dot(n, d), 0.02);
            vec3 east = normalize(cross(SATR_N, SATR_P));
            vec3 local = vec3(dot(s, east), dot(s, SATR_N), dot(s, cross(east, SATR_N)));
            float foot = px * t;
            vec3 cloud = satrClouds(local, foot / facing);

            float nl = dot(n, SATR_L);
            float sun = max(nl + 0.10, 0.0) / 1.10;
            sun *= smoothstep(0.0, 0.45, nl + 0.10);
            // the rings' shadows
            float ln = dot(SATR_L, SATR_N);
            float reach = -dot(p, SATR_N) / ln;
            float shade = 1.0;
            if (reach > 0.0 && sun > 0.0) {
                vec3 hit = p + SATR_L * reach;
                float rr = length(hit);
                if (rr > 1.19 && rr < 1.85) {
                    vec3 g = hit / rr;
                    g -= SATR_N * dot(g, SATR_L) / ln;
                    g += n * dot(g, d) / facing;
                    float w = length(vec2(dot(g, dx), dot(g, dy))) * t * 1.15 + 0.0035 * reach;
                    shade = exp(-satrRings(rr, w, QUALITY > 0 ? 4 : 3).x / -ln);
                }
            }
            vec3 sunlight = mix(vec3(1.0, 0.50, 0.40), vec3(1.0, 0.95, 0.88), smoothstep(-0.05, 0.50, nl)) * sun;
            vec3 lit = cloud * sunlight * mix(0.055, 1.0, shade) * mix(0.62, 1.0, pow(facing, 0.45)) * 1.50;
            // light scattered in the haze above the clouds, strongest along the lit limb
            float haze = pow(1.0 - facing, 4.0) * smoothstep(-0.12, 0.45, nl);
            lit += vec3(0.80, 0.46, 0.36) * haze * 0.42;
            // ringshine keeps the night side from going flat
            lit += cloud * vec3(0.010, 0.009, 0.015) * (0.4 + 0.6 * facing);
            col = mix(col, pow(max(lit, 0.0), vec3(1.0 / 2.2)), disc);
        }
        if (front) {
            col = mix(col, ring.rgb, ring.a);
        }

        // ---- moons
        {
            float orbit = 4.35 + 0.55 * sin(TAU * fract(SkyTime.x / 2900.0));
            vec3 e1 = normalize(cross(SATR_N, SATR_P));
            vec3 at = (e1 * cos(orbit) + cross(e1, SATR_N) * sin(orbit)) * SATR_GAP - SATR_C;
            float far = length(at);
            vec4 moon = satrMoon(d, at / far, 0.0062 / far, px, vec3(1.0, 0.92, 0.82), 4.0);
            col = mix(col, moon.rgb, moon.a);
            float drift = TAU * fract(SkyTime.x / 7200.0);
            moon = satrMoon(d, normalize(vec3(-0.74 + 0.05 * sin(drift), 0.47 + 0.02 * cos(drift), -0.40)), 0.026, px, vec3(0.92, 0.84, 0.80), 11.0);
            col = mix(col, moon.rgb, moon.a);
            moon = satrMoon(d, normalize(vec3(0.52, 0.33 + 0.03 * sin(drift + 1.0), -0.74 + 0.06 * cos(drift))), 0.013, px, vec3(0.88, 0.80, 0.86), 23.0);
            col = mix(col, moon.rgb, moon.a);
        }
        col *= ground * mix(1.0, 0.80, day);
    }

    // the air lies in front of everything
    vec3 painted = 1.0 - (1.0 - air) * (1.0 - min(col, vec3(1.0)));
    return styleAtmosphere(d, horizon, air, painted, vec3(1.0, 0.86, 0.80), SkyTint[22], SkyTint[23]);
}
