#version 330


#define MAX_GHOSTS 160

layout(std140) uniform KothHandTrail {
    mat4 TrailProjection;
    mat4 TrailModelView;
    vec4 TrailFirst;
    vec4 TrailSecond;
    vec4 TrailAccent;
    vec4 TrailScreen;
    vec4 TrailLight;
    vec4 TrailRect;
    mat4 TrailGhosts[MAX_GHOSTS];
    vec4 TrailAges[MAX_GHOSTS];
};
