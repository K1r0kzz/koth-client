#version 330


#define MAX_GHOSTS 8
#define TRAIL 12

layout(std140) uniform KothGhost {
    mat4 GhostClip;
    mat4 GhostInverse;
    vec4 GhostScreen;
    vec4 GhostBody;
    vec4 GhostRim;
    vec4 GhostGlow;
    vec4 GhostTail;
    vec4 GhostLight;
    vec4 GhostBodies[MAX_GHOSTS * 2];
    vec4 GhostTrail[MAX_GHOSTS * TRAIL];
};
