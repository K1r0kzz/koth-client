#version 330


#define MAX_SEGMENTS 192
#define MAX_INSTANCES 8
#define MAX_BOXES 16

layout(std140) uniform KothOutline {
    mat4 OutlineViewProj;
    mat4 OutlineInverse;
    vec4 OutlineRect;
    vec4 OutlineScreen;
    vec4 OutlineColorA;
    vec4 OutlineColorB;
    vec4 OutlineLine;
    vec4 OutlineFill;
    vec4 OutlineAim;
    vec4 OutlineFace;
    vec4 OutlineSheen;
    vec4 OutlineCounts;
    vec4 OutlineInstances[MAX_INSTANCES * 3];
    vec4 OutlineBoxes[MAX_BOXES * 2];
    vec4 OutlineSegments[MAX_SEGMENTS * 4];
};

const float OUTLINE_SHRINK = 1.0 - 1.0 / 192.0;
