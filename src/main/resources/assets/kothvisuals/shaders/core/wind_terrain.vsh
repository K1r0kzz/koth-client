#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:globals.glsl>
#moj_import <minecraft:chunksection.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
in vec3 Normal;

uniform sampler2D Sampler2;
layout(std140) uniform VisualWind { vec4 WindFlow; };

out float sphericalVertexDistance;
out float cylindricalVertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;

vec4 minecraft_sample_lightmap(sampler2D lightMap, ivec2 uv) {
    return texture(lightMap, clamp((vec2(uv) / 256.0) + 0.5 / 16.0, vec2(0.5 / 16.0), vec2(15.5 / 16.0)));
}

void main() {
    vec3 pos = Position + vec3(ChunkPosition - CameraBlockPos) + CameraOffset;
    int kind = (UV2.x >> 8) & 3;
    float anchor = float((UV2.y >> 8) & 127) / 127.0;
    if (kind != 0) {
        vec3 world = Position + vec3(ChunkPosition);
        // Continuous spatial variation avoids phase discontinuities along touching leaf faces.
        float phase = world.x * .57 + world.z * .43 + world.y * .23;
        float wave = sin(WindFlow.z * 1.7 + phase) * .65 + sin(WindFlow.z * 2.9 + phase * 1.31) * .25;
        float amplitude = kind == 2 ? .035 : .13 * anchor * anchor;
        float fade = 1.0 - smoothstep(48.0, 96.0, length(pos));
        pos.xz += WindFlow.xy * (wave + .25) * amplitude * fade;
    }
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

    sphericalVertexDistance = fog_spherical_distance(pos);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);
    vertexColor = Color * minecraft_sample_lightmap(Sampler2, UV2 & ivec2(255));
    texCoord0 = UV0;
}
