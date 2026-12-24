#version 330

layout(std140) uniform KothBokeh {
    mat4 BkInverse;
    vec4 BkScreen;
    vec4 BkGrid;
    vec4 BkForward;
    vec4 BkLens;
    vec4 BkTilt;
    vec4 BkShape;
    vec4 BkLook;
};

const float BOKEH_SKY = 0.999999;

float bokehLuma(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

float bokehDepth(vec2 fragPx, float depth) {
    if (depth >= BOKEH_SKY) {
        return 1.0e6;
    }
    vec2 ndc = fragPx / BkScreen.xy * 2.0 - 1.0;
    vec4 p = BkInverse * vec4(ndc, depth * 2.0 - 1.0, 1.0);
    return max(dot(p.xyz / p.w, BkForward.xyz), 0.02);
}

float bokehCoc(float z, float v) {
    float lens = BkLens.x * (BkForward.w - 1.0 / z);
    lens *= lens < 0.0 ? BkLens.z : 1.0;
    float off = v - BkTilt.x;
    float band = BkTilt.w * smoothstep(BkTilt.y, BkTilt.y + BkTilt.z, abs(off)) * (off < 0.0 ? -1.0 : 1.0);
    float coc = mix(lens, band, BkLens.w) * BkLook.z;
    return clamp(coc, -BkLens.y, BkLens.y);
}

float bokehEncode(float coc) {
    return clamp(0.5 + 0.5 * coc / BkLens.y, 0.0, 1.0);
}

float bokehDecode(float a) {
    float coc = (a * 2.0 - 1.0) * BkLens.y;
    return abs(coc) < BkLens.y * 0.006 ? 0.0 : coc;
}

float bokehLensGauge(vec2 q, vec2 screen) {
    float d = bokehGauge(q, int(BkShape.x));
    if (BkShape.z > 0.0) {
        d = mix(d, bokehGauge(q, int(BkShape.y)), BkShape.z);
    }
    return max(d, bokehCatsEye(q, screen, BkScreen.x / BkScreen.y, BkShape.w));
}

float bokehLensArea() {
    return mix(bokehArea(int(BkShape.x)), bokehArea(int(BkShape.y)), BkShape.z);
}

float bokehNoise(vec2 frag) {
    return fract(52.9829189 * fract(dot(frag, vec2(0.06711056, 0.00583715))));
}
