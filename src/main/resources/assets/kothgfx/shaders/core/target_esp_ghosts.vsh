#version 330

#moj_import <kothgfx:target_esp.glsl>


#define WISPS 3
#define SEGMENTS 40
#define PER_WISP (SEGMENTS * 6 + 6)

out vec2 local;
out vec3 world;
flat out int mark;
flat out int wisp;
flat out int head;

vec3 orbit(float r, float tilt, float axis, float a) {
    vec3 p = vec3(cos(a), 0.0, sin(a)) * r;
    vec3 k = vec3(cos(axis), 0.0, sin(axis));
    float c = cos(tilt);
    float s = sin(tilt);
    return p * c + cross(k, p) * s + k * dot(k, p) * (1.0 - c);
}

void main() {
    int perMark = WISPS * PER_WISP;
    mark = gl_VertexID / perMark;
    int v = gl_VertexID - mark * perMark;
    wisp = v / PER_WISP;
    int j = v - wisp * PER_WISP;

    vec4 body = espMark(mark, 0);
    vec4 path = espMark(mark, 3);
    vec4 form = espMark(mark, 4);
    float third = float(wisp) * TAU / float(WISPS);
    float axis = path.y + third;
    float angle = path.x + third;
    vec3 centre = body.xyz + vec3(0.0, form.w, 0.0);

    if (j >= SEGMENTS * 6) {
        head = 1;
        local = espCorner(j - SEGMENTS * 6);
        world = espBillboard(centre + orbit(form.z, path.w, axis, angle), local, form.x);
        gl_Position = EspViewProj * vec4(world, 1.0);
        return;
    }
    head = 0;
    int segment = j / 6;
    vec2 corner = espCorner(j - segment * 6);
    float s = (float(segment) + (corner.x > 0.0 ? 1.0 : 0.0)) / float(SEGMENTS);
    float a = angle - s * path.z;
    vec3 p = centre + orbit(form.z, path.w, axis, a);
    vec3 tangent = orbit(form.z, path.w, axis, a + 0.02) - orbit(form.z, path.w, axis, a - 0.02);
    vec3 side = cross(tangent, p);
    float len = length(side);
    side = len > 1.0e-6 ? side / len : EspUp.xyz;
    float width = form.y * mix(1.0, 0.25, s);
    local = vec2(s, corner.y);
    world = p + side * corner.y * width;
    gl_Position = EspViewProj * vec4(world, 1.0);
}
