#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <kothgfx:target_esp.glsl>
#moj_import <kothgfx:target_esp_light.glsl>
#moj_import <kothgfx:target_esp_helix.glsl>


flat in int mark;
flat in int strand;
flat in int piece;
flat in float focal;
flat in vec3 around[2 * AROUND + 2];

out vec4 fragColor;

void main() {
    vec2 pixel = gl_FragCoord.xy;
    vec4 form = espMark(mark, 4);
    vec3 a = around[AROUND];
    vec3 b = around[AROUND + 1];
    vec2 own = helixNearest(a, b, pixel);
    if (own.x > (form.x * 2.2 + form.y) * focal / min(a.z, b.z) + 1.5) {
        discard;
    }
    for (int n = 1; n <= 2 * AROUND; n++) {
        int m = AROUND + ((n & 1) == 1 ? -((n + 1) >> 1) : (n >> 1));
        float d = helixNearest(around[m], around[m + 1], pixel).x;
        if (d < own.x - 1.0e-3 || (d <= own.x + 1.0e-3 && m < AROUND)) {
            discard;
        }
    }

    vec4 look = espMark(mark, 1);
    vec4 path = espMark(mark, 3);
    vec4 extra = espMark(mark, 5);
    float pulse = look.z;
    float glow = 0.35 + 0.65 * look.w;
    float u = own.y * a.z / max((1.0 - own.y) * b.z + own.y * a.z, 1.0e-4);
    float t = (float(piece) + u) / float(SEGMENTS);
    float px = mix(a.z, b.z, u) / focal;
    float across = own.x * px;
    vec3 world = helixPoint(mark, strand, t);

    float ends = smoothstep(0.0, 0.1, t) * (1.0 - smoothstep(path.y - 0.12, path.y, t));
    float run = fract(path.z + float(strand) * 0.5);
    float dr = (t - run) / 0.07;
    float light = exp(-dr * dr);
    float df = (t - extra.x) / 0.08;
    float flash = exp(-df * df);
    float strength = (0.8 + 0.7 * light + 1.2 * flash) * ends;

    float halfWidth = form.x * (1.0 + 0.35 * light + 0.5 * flash + 0.3 * pulse);
    float core = espLine(across, halfWidth, px);
    float halo = espGlow(across - halfWidth, form.y) * (0.5 + 0.4 * light + 0.6 * flash);
    vec3 tint = espPalette(t * 0.55 + float(strand) * 0.5 + extra.y);
    vec4 result = espLight(tint, core * min(strength, 1.0), halo * glow * ends, 0.12 + 0.45 * light + 0.5 * flash);
    result *= look.y * (1.0 + 0.4 * pulse) * espVisible(length(world));
    if (result.a <= 0.0 && result.r + result.g + result.b <= 0.0) {
        discard;
    }
    fragColor = espFinish(result, world);
}
