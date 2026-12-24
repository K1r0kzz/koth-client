#version 330


#define FB_LAMPS 128

layout(std140) uniform FullbrightLamps {
    vec4 LampData[FB_LAMPS * 4];
};
