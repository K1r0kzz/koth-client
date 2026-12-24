#version 330


#define MAX_CLUSTERS 16
#define MAX_SPLATS 128
#define MAX_DROPS 96

layout(std140) uniform KothHitSplash {
    mat4 SplashViewProj;
    mat4 SplashInverse;
    vec4 SplashScreen;
    vec4 SplashFirst;
    vec4 SplashSecond;
    vec4 SplashAccent;
    vec4 SplashClusters[MAX_CLUSTERS * 3];
    vec4 SplashSplats[MAX_SPLATS * 3];
    vec4 SplashDrops[MAX_DROPS * 2];
};
