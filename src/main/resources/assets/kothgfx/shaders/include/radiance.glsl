#version 330


#define MAX_SLOTS 128
#define MAX_RECTS 16

layout(std140) uniform KothRadiance {
    vec4 RadianceScreen;
    vec4 RadianceLook;
    vec4 RadianceGlow;
    vec4 RadianceFirst;
    vec4 RadianceSecond;
    vec4 RadianceAccent;
    vec4 RadianceRects[MAX_RECTS];
};

layout(std140) uniform KothRadianceSlots {
    vec4 RadianceSlots[MAX_SLOTS * 4];
};

int radianceByte(float value) {
    return int(value * 255.0 + 0.5);
}

int radianceSlotAt(sampler2D mask, ivec2 p, ivec2 limit) {
    return radianceByte(texelFetch(mask, clamp(p, ivec2(0), limit), 0).r);
}

float radianceDepth(int slot);

bool radianceEnds(int slot, int other) {
    return other != slot && (other == 0 || radianceDepth(other) > radianceDepth(slot));
}

vec4 radiancePack(vec2 offset, int slot) {
    return vec4((offset + 128.0) / 255.0, float(slot) / 255.0, 1.0);
}

vec2 radianceOffset(vec4 texel) {
    return floor(texel.xy * 255.0 + 0.5) - 128.0;
}

float radianceDepth(int slot) {
    return RadianceSlots[slot * 4 + 3].w;
}

ivec2 radianceCoarseLimit() {
    return (ivec2(RadianceScreen.xy) + 1) / 2 - 1;
}
