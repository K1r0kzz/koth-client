#version 330


layout(std140) uniform KothXRayBones {
    vec4 XRaySolids[SOLIDS * 4];
    vec4 XRaySkeleton[(LINES + JOINTS) * 2];
};
