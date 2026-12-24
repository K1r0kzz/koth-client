#version 330


layout(std140) uniform KothLightDebug {
    mat4 LdViewProj;
    mat4 LdInverse;
    vec4 LdScreen;
    vec4 LdOrigin;
    vec4 LdCentre;
    vec4 LdView;
    vec4 LdLook;
    vec4 LdExtra;
    vec4 LdPalette[16];
};

vec3 ld_levelColour(float level) {
    float l = clamp(level, 0.0, 15.0);
    int i = int(floor(l));
    int j = min(i + 1, 15);
    return mix(LdPalette[i].rgb, LdPalette[j].rgb, l - float(i));
}

vec3 ld_vivid(vec3 c) {
    float luma = dot(c, vec3(0.299, 0.587, 0.114));
    return clamp(mix(vec3(luma), c, 1.45), 0.0, 1.0);
}
