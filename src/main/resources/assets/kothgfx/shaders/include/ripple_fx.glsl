#version 330


#define MAX_ITEMS 128

#define STAR 0
#define SPARKLE 1
#define PILLAR 2
#define RING 3
#define FLARE 4

#define PILLAR_LIFE 1.7

layout(std140) uniform KothRippleFx {
    mat4 FxViewProj;
    mat4 FxInverse;
    vec4 FxScreen;
    vec4 FxLook;
    vec4 FxFirst;
    vec4 FxSecond;
    vec4 FxAccent;
    vec4 FxItems[MAX_ITEMS * 2];
};
