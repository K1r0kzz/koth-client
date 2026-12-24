#version 330


#define MAX_TONGUES 48
#define MAX_EMBERS 96

layout(std140) uniform KothFire {
    vec4 FireScreen;
    vec4 FireRect;
    vec4 FireShape;
    vec4 FireStyle;
    vec4 FireLife;
    vec4 FireLook;
    vec4 FireSprite;
    vec4 FirePixel;
    vec4 FireLayers;
    vec4 FireRim;
    vec4 FireSecond;
    vec4 FireFirst;
    vec4 FireHeart;
    vec4 FireAccent;
    vec4 FireTongues[2 * MAX_TONGUES * 2];
    vec4 FireEmbers[MAX_EMBERS * 2];
};

float fireStreak(float speed) {
    return min(speed * 0.006, 5.0 * FireScreen.z) * (1.0 - FireStyle.y);
}
