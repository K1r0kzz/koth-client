#version 330

layout(std140) uniform KothMist {
    mat4 MistInverse;
    vec4 MistScreen;
    vec4 MistCamera;
    vec4 MistDrift;
    vec4 MistShape;
    vec4 MistReach;
    vec4 MistDepth;
    vec4 MistAmbient;
    vec4 MistSun;
    vec4 MistSunDir;
    vec4 MistLantern;
    vec4 MistRefresh;
    vec4 MistCreatures;
    mat4 MistKeptView;
    vec4 MistMoved;
};

const float MIST_SIZE = 512.0;
const float MIST_PI = 3.14159265;

vec3 mistPosition(vec2 uv, float depth) {
    vec4 p = MistInverse * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

float mistLinear(float depth) {
    float n = MistDepth.x, f = MistDepth.y;
    float z = depth * 2.0 - 1.0;
    return 2.0 * n * f / (f + n - z * (f - n));
}

float mistDither(vec2 pixel) {
    return fract(52.9829189 * fract(dot(pixel, vec2(0.06711056, 0.00583715))));
}
