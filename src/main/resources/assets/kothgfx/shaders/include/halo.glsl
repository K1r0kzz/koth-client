#version 330


#define HALO_PIECES 64
#define HALO_POINTS 288

layout(std140) uniform KothHalo {
    mat4 HaloInverse;
    vec4 HaloScreen;
    vec4 HaloRect;
    vec4 HaloCentre;
    vec4 HaloPieces[HALO_PIECES * 2];
    vec4 HaloPoints[HALO_POINTS * 3];
};
