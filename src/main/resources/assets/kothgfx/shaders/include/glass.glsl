#version 330


#define MAX_BODIES 64

#define FLAG_EDGE 1
#define FLAG_FOIL 2
#define FLAG_ITEM 4

layout(std140) uniform KothGlass {
    mat4 GlassModel;
    mat4 GlassClip;
    mat4 GlassInverse;
    vec4 GlassScreen;
    vec4 GlassTint;
    vec4 GlassGlow;
    vec4 GlassLook;
    vec4 GlassUp;
    vec4 GlassRight;
    vec4 GlassKey;
    vec4 GlassFill;
    vec4 GlassSun;
    vec4 GlassSunColor;
    vec4 GlassSky;
    vec4 GlassHorizon;
    vec4 GlassBodies[MAX_BODIES * 2];
};

float glassLuma(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}
