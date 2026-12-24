#version 330


layout(std140) uniform KothAmbience {
    vec4 AmbDepth;
    vec4 AmbScreen;
    vec4 AmbLook;
};

const int ORB = 0;
const int SPARKLE = 1;
const int PETAL = 2;
const int FLAKE = 3;

float ambienceGlowSize(float body) {
    return max(body, 2.5);
}

float ambienceReach(int shape, float body, float flare) {
    if (shape == SPARKLE) {
        return body * (5.0 + 8.0 * AmbLook.x) * (1.0 + flare * 0.6);
    }
    return ambienceGlowSize(body) * (3.0 + 4.0 * AmbLook.x);
}
