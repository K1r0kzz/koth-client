layout(std140) uniform WeatherSurface {
    mat4 SurfaceInverse;
    mat4 SurfaceViewProj;
    vec4 SurfaceScreen;
    vec4 SurfaceCamera;
    ivec4 SurfaceBlock;
    vec4 SurfaceLook;
    vec4 SurfaceEffects;
    vec4 SurfaceSun;
    vec4 SurfaceLight;
    vec4 SurfaceZenith;
    vec4 SurfaceHorizon;
    vec4 SurfaceProbe;
};
