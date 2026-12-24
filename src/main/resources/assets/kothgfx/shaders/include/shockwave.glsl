#version 330


layout(std140) uniform KothShockwave {
    mat4 ShockViewProj;
    mat4 ShockInverse;
    vec4 ShockScreen;
    vec4 ShockGrid;
    vec4 ShockLimits;
    vec4 ShockFirst;
    vec4 ShockSecond;
    vec4 ShockAccent;
    vec4 ShockRect;
};
