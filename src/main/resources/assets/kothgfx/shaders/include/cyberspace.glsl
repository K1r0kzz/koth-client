#version 330

layout(std140) uniform KothCyberspace {
    mat4 CyInverse;
    ivec4 CyCamFloor;
    vec4 CyCamFract;
    vec4 CyScreen;
    vec4 CyFirst;
    vec4 CySecond;
    vec4 CyAccent;
    vec4 CyLook;
    vec4 CySun;
    vec4 CyMoon;
    vec4 CyFront;
    vec4 CyFront2;
    ivec4 CyTarget;
    vec4 CyTarget2;
    vec4 CyScans[4];
};
