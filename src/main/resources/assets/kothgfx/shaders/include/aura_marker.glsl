#version 330


#define MAX_MARKERS 4
#define SEGMENTS 72

layout(std140) uniform KothAuraMarker {
    mat4 MarkerViewProj;
    mat4 MarkerInverse;
    vec4 MarkerScreen;
    vec4 MarkerFirst;
    vec4 MarkerSecond;
    vec4 MarkerAccent;
    vec4 Markers[MAX_MARKERS * 3];
};
