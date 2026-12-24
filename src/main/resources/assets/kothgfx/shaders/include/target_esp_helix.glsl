#version 330


#define SEGMENTS 64
#define TURNS 1.2
#define HELIX_NEAR 0.15
#define AROUND 4

vec3 helixPoint(int mark, int k, float t) {
    vec4 body = espMark(mark, 0);
    vec4 path = espMark(mark, 3);
    vec4 form = espMark(mark, 4);
    float a = t * TURNS * TAU - path.x + float(k) * 3.14159265;
    return body.xyz + vec3(cos(a) * path.w, form.z + t * form.w, sin(a) * path.w);
}

vec3 helixPixel(int mark, int k, int i) {
    vec4 clip = EspViewProj * vec4(helixPoint(mark, k, float(i) / float(SEGMENTS)), 1.0);
    return vec3((clip.xy / max(clip.w, HELIX_NEAR) * 0.5 + 0.5) * EspScreen.xy, clip.w);
}

int helixGrown(int mark) {
    return min(int(espMark(mark, 3).y * float(SEGMENTS)), SEGMENTS - 1);
}

float helixFocal() {
    vec4 up = EspViewProj * vec4(EspUp.xyz, 0.0);
    return length(up.xy * EspScreen.xy) * 0.5;
}

vec2 helixNearest(vec3 a, vec3 b, vec2 pixel) {
    if (min(a.z, b.z) < HELIX_NEAR) {
        return vec2(1.0e9, 0.0);
    }
    vec2 ab = b.xy - a.xy;
    float l = dot(ab, ab);
    float h = l > 1.0e-6 ? clamp(dot(pixel - a.xy, ab) / l, 0.0, 1.0) : 0.0;
    vec2 closest = h <= 0.0 ? a.xy : h >= 1.0 ? b.xy : a.xy + ab * h;
    return vec2(length(pixel - closest), h);
}
