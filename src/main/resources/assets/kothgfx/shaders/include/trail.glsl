#version 330


#define KIND_LINE 0
#define KIND_BAND 1
#define KIND_MOTE 2
#define KIND_ORB 3

layout(std140) uniform KothTrail {
    mat4 TrailViewProj;
    mat4 TrailInverse;
    vec4 TrailScreen;
    vec4 TrailRight;
    vec4 TrailUp;
    vec4 TrailFirst;
    vec4 TrailSecond;
    vec4 TrailAccent;
    vec4 TrailLimits;
};
