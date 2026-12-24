#version 330


#define MAX_RINGS 32

layout(std140) uniform KothJumpCircles {
    mat4 CircleViewProj;
    mat4 CircleInverse;
    vec4 CircleScreen;
    vec4 CircleFirst;
    vec4 CircleSecond;
    vec4 CircleAccent;
    vec4 CircleRings[MAX_RINGS * 2];
};
