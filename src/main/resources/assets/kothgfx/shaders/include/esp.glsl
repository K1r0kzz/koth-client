#version 330


#define KIND_EDGE 0
#define KIND_FACE 1
#define KIND_TRACER 2
#define KIND_LINE 3
#define KIND_DOT 4
#define KIND_FILL 5
#define KIND_GLOW 6
#define KIND_ARROW 7

layout(std140) uniform KothEsp {
    mat4 EspViewProj;
    mat4 EspInverse;
    vec4 EspScreen;
    vec4 EspRight;
    vec4 EspUp;
    vec4 EspOrigin;
    vec4 EspForward;
};
