#version 330

layout(std140) uniform KothCyberspaceFlight {
    mat4 FlViewProj;
    vec4 FlRight;
    vec4 FlUp;
    vec4 FlObjects[512];
};
