#version 330

layout(std140) uniform KothChroma {
    mat4 ChInverse;
    vec4 ChScreen;
    vec4 ChCamera;
    ivec4 ChBlock;
    ivec4 ChWindow;
    ivec4 ChPaint;
    vec4 ChShadow;
    vec4 ChMid;
    vec4 ChLight;
    vec4 ChFlood;
    vec4 ChBlooms[128];
};
