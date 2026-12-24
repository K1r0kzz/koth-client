#version 330


layout(std140) uniform KothAreaHighlight {
    mat4 AreaViewProj;
    mat4 AreaInverse;
    vec4 AreaScreen;
    vec4 AreaRect;
    vec4 AreaGridA;
    vec4 AreaExtentA;
    vec4 AreaGridB;
    vec4 AreaExtentB;
    vec4 AreaShapes;
    vec4 AreaPlate;
    vec4 AreaFlat;
    vec4 AreaLook;
    vec4 AreaFirst;
    vec4 AreaSecond;
    vec4 AreaAccent;
};
