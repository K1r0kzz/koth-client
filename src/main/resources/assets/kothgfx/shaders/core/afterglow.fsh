#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <kothgfx:afterglow.glsl>


uniform sampler2D Sampler0;

in float sphericalVertexDistance;
in float cylindricalVertexDistance;
in vec4 vertexColorFront;
in vec4 vertexColorBack;
in vec4 lightMapColor;
in vec2 texCoord0;
in vec3 bodyPos;
in vec3 viewPos;
in vec3 viewNormal;

out vec4 fragColor;

const float EDGE = 0.05;
const float HEAT = 0.14;

vec3 texelCentre(vec2 size, out ivec2 texel) {
    vec2 t = floor(texCoord0 * size);
    texel = ivec2(t);
    vec2 ux = dFdx(texCoord0), uy = dFdy(texCoord0);
    vec3 px = dFdx(bodyPos), py = dFdy(bodyPos);
    float det = ux.x * uy.y - ux.y * uy.x;
    if (abs(det) < 1.0e-14) {
        return bodyPos;
    }
    vec2 delta = (t + 0.5) / size - texCoord0;
    float a = (delta.x * uy.y - delta.y * uy.x) / det;
    float b = (ux.x * delta.y - ux.y * delta.x) / det;
    vec3 offset = px * a + py * b;
    float texelBlocks = max(length(px), length(py)) / max(max(length(ux * size), length(uy * size)), 1.0e-6);
    return length(offset) <= texelBlocks * 1.5 + 1.0e-4 ? bodyPos + offset : bodyPos;
}

void main() {
    ivec2 texel;
    vec3 centre = texelCentre(vec2(textureSize(Sampler0, 0)), texel);

    vec4 color = texture(Sampler0, texCoord0);
    if (color.a < 0.1) {
        discard;
    }
    color *= (gl_FrontFacing ? vertexColorFront : vertexColorBack) * ColorModulator;
    color *= lightMapColor;

    uint seed = afterglowInt(TextureMat[1].w);
    float field = afterglowField(centre, TextureMat[3].z, TextureMat[1].x, seed) * (1.0 - TEXEL_JITTER)
        + afterglowRandom(ivec3(texel, 0x5EED), seed) * TEXEL_JITTER;
    float ahead = field - TextureMat[0].w;
    if (ahead < 0.0) {
        discard;
    }

    vec3 first = afterglowColor(TextureMat[2].x);
    vec3 second = afterglowColor(TextureMat[2].y);
    vec3 accent = afterglowColor(TextureMat[2].z);
    float glow = TextureMat[2].w;
    float charge = TextureMat[3].x;
    float flash = TextureMat[3].y;

    float luma = dot(color.rgb, vec3(0.2126, 0.7152, 0.0722));
    color.rgb = mix(color.rgb, first * (0.3 + 0.95 * luma), charge * 0.22);
    float rim = 1.0 - abs(dot(normalize(viewNormal), normalize(-viewPos)));
    color.rgb += first * rim * rim * rim * charge * (0.2 + 0.3 * glow);

    float heat = 1.0 - smoothstep(0.0, HEAT, ahead);
    float edge = 1.0 - smoothstep(0.0, EDGE, ahead);
    color.rgb = mix(color.rgb, second * (0.65 + 0.7 * luma) + first * 0.12, heat * heat * 0.5);
    color.rgb = mix(color.rgb, mix(accent, vec3(1.0), 0.2 + 0.55 * edge * edge), edge * (0.55 + 0.45 * glow));

    color.rgb = mix(color.rgb, mix(first, vec3(1.0), 0.45), flash * (0.25 + 0.45 * rim * rim));
    color.a = max(color.a, edge);

    fragColor = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd,
        FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
