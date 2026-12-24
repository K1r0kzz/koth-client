#version 330

#moj_import <kothgfx:xray.glsl>
#moj_import <kothgfx:xray_bones.glsl>


const float LINE = 0.32;
const float MIN_PIXELS = 1.35;

out vec3 world;
flat out vec3 from;
flat out vec3 to;
flat out float radius;
flat out float ring;
flat out int body;

vec3 place(int b, vec4 point) {
    return (XRayParts[b * PARTS + int(point.w + 0.5)] * vec4(point.xyz, 1.0)).xyz;
}

bool shows(int b, vec4 point) {
    return XRayEyes[b * PARTS + int(point.w + 0.5)].w > 0.5;
}

float pixel(float away) {
    return 2.0 * away / (XRaySecond.w * XRayScreen.y);
}

void main() {
    int perBody = (LINES + JOINTS) * 6;
    body = gl_VertexID / perBody;
    int v = gl_VertexID - body * perBody;
    int item = v / 6;
    int k = v - item * 6;
    vec2 corner = vec2(k == 1 || k == 2 || k == 4 ? 1.0 : -1.0, k == 2 || k == 4 || k == 5 ? 1.0 : -1.0);
    vec4 a = XRaySkeleton[item * 2];
    vec4 b = XRaySkeleton[item * 2 + 1];
    float scale = length(XRayParts[body * PARTS + int(a.w + 0.5)][1].xyz);

    if (item < LINES) {
        if (!shows(body, a) || !shows(body, b)) {
            gl_Position = vec4(0.0, 0.0, 2.0, 1.0);
            return;
        }
        from = place(body, a);
        to = place(body, b);
        vec3 middle = (from + to) * 0.5;
        vec3 along = to - from;
        float len = length(along);
        vec3 u = len > 1.0e-5 ? along / len : vec3(0.0, 1.0, 0.0);
        vec3 side = cross(u, normalize(middle));
        side = length(side) > 1.0e-4 ? normalize(side) : normalize(cross(u, vec3(0.0, 1.0, 0.0) + 0.3));
        radius = LINE * 0.5 * scale;
        ring = 0.0;
        float reach = max(radius, pixel(length(middle)) * MIN_PIXELS) * 4.0 + pixel(length(middle)) * 6.0;
        world = (corner.x < 0.0 ? from - u * reach : to + u * reach) + side * corner.y * reach;
    } else {
        if (!shows(body, a)) {
            gl_Position = vec4(0.0, 0.0, 2.0, 1.0);
            return;
        }
        from = place(body, a);
        to = from;
        radius = b.x * scale;
        ring = b.y;
        vec3 view = normalize(from);
        vec3 right = normalize(cross(view, vec3(0.0, 1.0, 0.0) + vec3(0.0, 0.0, 1.0e-4)));
        vec3 up = cross(right, view);
        float reach = radius + max(LINE * scale, pixel(length(from)) * MIN_PIXELS) * 4.0 + pixel(length(from)) * 6.0;
        world = from + (right * corner.x + up * corner.y) * reach;
    }
    gl_Position = XRayViewProj * vec4(world, 1.0);
}
