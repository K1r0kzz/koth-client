#version 330


#define KIND_LINE 0
#define KIND_BEAD 1
#define KIND_RING 2

layout(std140) uniform KothFlick {
    mat4 FlickViewProj;
    mat4 FlickInverse;
    vec4 FlickScreen;
    vec4 FlickRight;
    vec4 FlickUp;
    vec4 FlickFirst;
    vec4 FlickSecond;
    vec4 FlickAccent;
    vec4 FlickDanger;
    vec4 FlickLimits;
};
