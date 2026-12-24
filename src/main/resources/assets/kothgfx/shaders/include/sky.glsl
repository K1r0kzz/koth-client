#version 330


uniform sampler2D NoiseSampler;

layout(std140) uniform KothSky {
    mat4 SkyRays;
    mat4 SkyCelestial;
    vec4 SkySun;
    vec4 SkyMoon;
    vec4 SkyPlanet;
    vec4 SkyPlanetRight;
    vec4 SkyPlanetUp;
    vec4 SkyPlanetLight;
    vec4 SkyPlanetRect;
    vec4 SkyHole;
    vec4 SkyHoleRight;
    vec4 SkyHoleUp;
    vec4 SkyHoleRect;
    vec4 SkyComet;
    vec4 SkyCometTail;
    vec4 SkyShower;
    vec4 SkyTime;
    vec4 SkyAmount;
    vec4 SkyState;
    vec4 SkyMisc;
    vec4 SkyLife;
    vec4 SkyStyles;
    vec4 SkyWeatherStyles;
    vec4 SkyStyleParams;
    vec4 ColZenith;
    vec4 ColMid;
    vec4 ColHorizon;
    vec4 ColGlow;
    vec4 ColNebulaA;
    vec4 ColNebulaB;
    vec4 ColNebulaC;
    vec4 ColAuroraA;
    vec4 ColAuroraB;
    vec4 ColPlanetA;
    vec4 ColPlanetB;
    vec4 ColPlanetRim;
    vec4 ColRingA;
    vec4 ColRingB;
    vec4 ColStar;
    vec4 ColSun;
    vec4 ColMoon;
    vec4 SkyTint[14];
};

const float TAU = 6.28318531;

const vec3 RIVER = vec3(0.880, 0.440, 0.179);

float skyHaze(vec3 d) {
    return exp(-abs(d.y) * 9.0) * 0.92;
}

vec2 rotate2(vec2 v, float angle) {
    float c = cos(angle);
    float s = sin(angle);
    return vec2(c * v.x - s * v.y, s * v.x + c * v.y);
}

vec3 lensed(vec3 d) {
    if (SkyHoleRight.w <= 0.0) {
        return d;
    }
    vec3 hole = SkyHole.xyz;
    float reach = SkyHole.w * 7.0;
    float cosTheta = dot(d, hole);
    if (cosTheta < cos(reach)) {
        return d;
    }
    vec3 across = d - hole * cosTheta;
    float s = length(across);
    if (s < 1.0e-6) {
        return d;
    }
    float theta = atan(s, cosTheta);
    float bend = SkyHoleUp.w * SkyHoleUp.w / theta * (1.0 - smoothstep(reach * 0.45, reach, theta)) * SkyHoleRight.w;
    float beta = theta - bend;
    return hole * cos(beta) + across / s * sin(beta);
}


float kothgfxSkyNoise3(vec3 x) {
    vec3 p = floor(x);
    vec3 f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    vec2 uv = p.xy + vec2(37.0, 17.0) * p.z + f.xy;
    vec2 rg = textureLod(NoiseSampler, (uv + 0.5) / 256.0, 0.0).xy;
    return mix(rg.x, rg.y, f.z);
}

vec2 noise3x2(vec3 x) {
    vec3 p = floor(x);
    vec3 f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    vec2 uv = p.xy + vec2(37.0, 17.0) * p.z + f.xy;
    vec4 t = textureLod(NoiseSampler, (uv + 0.5) / 256.0, 0.0);
    return mix(t.xz, t.yw, f.z);
}

float kothgfxSkyNoise2(vec2 x) {
    vec2 p = floor(x);
    vec2 f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    return textureLod(NoiseSampler, (p + f + 0.5) / 256.0, 0.0).z;
}

const mat3 OCTAVE = mat3(0.00, 0.80, 0.60, -0.80, 0.36, -0.48, -0.60, -0.48, 0.64);

vec2 fbm2(vec3 p, int octaves) {
    vec2 sum = vec2(0.0);
    float amp = 0.5;
    float norm = 0.0;
    for (int i = 0; i < 6; i++) {
        if (i >= octaves) {
            break;
        }
        sum += amp * noise3x2(p);
        norm += amp;
        p = OCTAVE * p * 2.03;
        amp *= 0.5;
    }
    return sum / norm;
}

vec3 hash3(vec3 p) {
    vec3 p3 = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yxz + 33.33);
    return fract((p3.xxy + p3.yxx) * p3.zyx);
}

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}
