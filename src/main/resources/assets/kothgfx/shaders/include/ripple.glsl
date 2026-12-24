#version 330


#define MAX_BODIES 16
#define MAX_WAVES 4
#define BODY_ROWS 9

layout(std140) uniform KothRipple {
    mat4 RippleViewProj;
    mat4 RippleInverse;
    vec4 RippleScreen;
    vec4 RippleFirst;
    vec4 RippleSecond;
    vec4 RippleAccent;
    vec4 RippleScale;
    vec4 RippleBodies[MAX_BODIES * BODY_ROWS];
};
