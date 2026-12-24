#version 330


uniform sampler2D FieldA;
uniform sampler2D FieldB;
uniform sampler2D LightSampler;

const vec3 FB_CELLS = vec3(128.0, 64.0, 128.0);

vec4 fb_layer(sampler2D field, float y, vec2 xz) {
    vec2 tile = vec2(mod(y, 8.0), floor(y / 8.0));
    return texture(field, (tile * 128.0 + clamp(xz, vec2(0.5), vec2(127.5))) / 1024.0);
}

vec4 fb_sample(sampler2D field, vec3 cell) {
    float fy = clamp(cell.y - 0.5, 0.0, FB_CELLS.y - 1.0);
    float y0 = floor(fy);
    return mix(fb_layer(field, y0, cell.xz), fb_layer(field, min(y0 + 1.0, FB_CELLS.y - 1.0), cell.xz), fy - y0);
}

float fb_inside(vec3 cell) {
    vec3 edge = min(cell, FB_CELLS - cell);
    return clamp(min(min(edge.x, edge.z) / 12.0, edge.y / 6.0), 0.0, 1.0);
}

void fb_light(vec3 world, out vec2 lamps, out vec3 current) {
    vec3 a = world - FbFieldA.xyz;
    vec3 b = world - FbFieldB.xyz;
    float ia = FbFieldA.w * fb_inside(a);
    float ib = FbFieldB.w * fb_inside(b);
    vec4 la = ia > 0.0 ? fb_sample(FieldA, a) : vec4(0.0);
    vec4 lb = ib > 0.0 ? fb_sample(FieldB, b) : vec4(0.0);
    float t = FbScreen.z;
    lamps = mix(la.rg * ia, lb.rg * ib, t);
    float wa = (1.0 - t) * step(0.0001, ia);
    float wb = t * step(0.0001, ib);
    vec2 real = wa + wb > 0.0 ? (la.ba * wa + lb.ba * wb) / (wa + wb) : vec2(0.0, 1.0);
    current = texture(LightSampler, (real * 15.0 + 0.5) / 16.0).rgb;
}
