#version 330


layout(std140) uniform KothCaveLight {
    mat4 ClViewProj;
    mat4 ClInverse;
    vec4 ClScreen;
    vec4 ClTime;
    vec4 ClOrigin;
    vec4 ClCentre;
    vec4 ClHeights;
    vec4 ClLook;
    vec4 ClDug;
    vec4 ClWater;
    vec4 ClLava;
    vec4 ClPalette[16];
};

float cl_pack(float away) {
    return away / (away + 32.0);
}

float cl_unpack(float kept) {
    return 32.0 * kept / max(1.0 - kept, 1.0e-5);
}

vec3 cl_palette(float level) {
    float l = clamp(level, 0.0, 15.0);
    int i = int(floor(l));
    int j = min(i + 1, 15);
    return mix(ClPalette[i].rgb, ClPalette[j].rgb, l - float(i));
}

vec3 cl_vivid(vec3 c) {
    float luma = dot(c, vec3(0.299, 0.587, 0.114));
    return clamp(mix(vec3(luma), c, 1.45), 0.0, 1.0);
}

float cl_away(float depth, vec2 at) {
    if (depth >= 1.0) {
        return 1.0e5;
    }
    vec4 scene = ClInverse * vec4(at * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return length(scene.xyz / scene.w);
}
