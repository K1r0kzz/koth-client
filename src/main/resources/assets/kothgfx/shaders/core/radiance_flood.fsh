#version 330

#moj_import <kothgfx:radiance.glsl>


uniform sampler2D FloodSampler;

layout(std140) uniform RadianceStep {
    vec4 Step;
};

out vec4 fragColor;

void main() {
    ivec2 p = ivec2(gl_FragCoord.xy);
    ivec2 limit = radianceCoarseLimit();
    int step = int(Step.x + 0.5);
    float reach = RadianceSecond.w;
    float best = reach * reach + 1.0;
    vec4 result = vec4(0.0);
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            ivec2 q = p + ivec2(x, y) * step;
            if (q.x < 0 || q.y < 0 || q.x > limit.x || q.y > limit.y) {
                continue;
            }
            vec4 texel = texelFetch(FloodSampler, q, 0);
            if (texel.w < 0.5) {
                continue;
            }
            vec2 offset = radianceOffset(texel) + 2.0 * vec2(q - p);
            if (max(abs(offset.x), abs(offset.y)) > 126.0) {
                continue;
            }
            vec2 d = offset - 0.5;
            float distance = dot(d, d);
            if (distance < best) {
                best = distance;
                result = radiancePack(offset, radianceByte(texel.z));
            }
        }
    }
    fragColor = result;
}
