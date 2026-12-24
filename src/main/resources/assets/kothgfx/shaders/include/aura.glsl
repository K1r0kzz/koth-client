#version 330


#define KIND_LINE 0
#define KIND_MOTE 1

layout(std140) uniform KothAura {
    mat4 AuraViewProj;
    mat4 AuraInverse;
    vec4 AuraScreen;
    vec4 AuraLimits;
    vec4 AuraFade;
    vec4 AuraForward;
};
