#version 330


#define MAX_MARKS 4
#define MARK_VEC4S 16

layout(std140) uniform KothTargetEsp {
    mat4 EspViewProj;
    mat4 EspInverse;
    vec4 EspScreen;
    vec4 EspRight;
    vec4 EspUp;
    vec4 EspFirst;
    vec4 EspSecond;
    vec4 EspAccent;
    vec4 EspMarks[MAX_MARKS * MARK_VEC4S];
};

const float TAU = 6.28318530718;

vec4 espMark(int mark, int i) {
    return EspMarks[mark * MARK_VEC4S + i];
}

vec3 espPalette(float turns) {
    float a = turns * TAU;
    vec3 w = max(vec3(cos(a), cos(a - TAU / 3.0), cos(a + TAU / 3.0)), 0.0);
    w *= w * vec3(1.0, 1.0, 0.75);
    return (EspFirst.rgb * w.x + EspSecond.rgb * w.y + EspAccent.rgb * w.z) / (w.x + w.y + w.z);
}

vec3 espColour(int i) {
    return i == 0 ? EspFirst.rgb : i == 1 ? EspSecond.rgb : EspAccent.rgb;
}

vec2 espCorner(int i) {
    return vec2(i == 1 || i == 2 || i == 4 ? 1.0 : -1.0, i == 2 || i == 4 || i == 5 ? 1.0 : -1.0);
}

vec3 espBillboard(vec3 centre, vec2 corner, float halfSize) {
    return centre + (EspRight.xyz * corner.x + EspUp.xyz * corner.y) * halfSize;
}
