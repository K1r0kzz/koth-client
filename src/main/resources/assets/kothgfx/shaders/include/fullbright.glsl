#version 330


layout(std140) uniform KothFullbright {
    mat4 FbViewProj;
    mat4 FbInverse;
    vec4 FbScreen;
    vec4 FbFieldA;
    vec4 FbFieldB;
    vec4 FbStreet;
    vec4 FbCave;
    vec4 FbRight;
    vec4 FbUp;
    vec4 FbSpare;
};
