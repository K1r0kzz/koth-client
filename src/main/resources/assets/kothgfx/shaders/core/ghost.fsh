#version 330

#moj_import <kothgfx:ghost.glsl>


uniform sampler2D Sampler0;
uniform sampler2D DepthSampler;
uniform sampler2D BlockDepthSampler;

in vec3 position;
in vec2 texCoord0;
in vec3 normal;
flat in int ghost;
flat in float age;

out vec4 fragColor;

float sceneDistance(sampler2D depths, vec2 uv) {
    float depth = textureLod(depths, uv, 0.0).r;
    vec4 scene = GhostInverse * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return length(scene.xyz / scene.w);
}

void main() {
    if (texture(Sampler0, texCoord0).a < 0.1) {
        discard;
    }
#ifdef MOTION
    vec2 uv = gl_FragCoord.xy / GhostLight.zw;
#else
    vec2 uv = gl_FragCoord.xy / GhostScreen.xy;
#endif
    float away = length(position);
    float tolerance = 0.06 + away * 0.004;
    if (away - sceneDistance(BlockDepthSampler, uv) > tolerance) {
        discard;
    }
    bool hidden = away - sceneDistance(DepthSampler, uv) > tolerance;
    vec4 body = GhostBodies[ghost * 2];
#ifdef MOTION
    float a = clamp(age, 0.0, 1.0);
    float light = pow(1.0 - a, 1.1) * GhostBodies[ghost * 2 + 1].x * clamp(1.3 - away / 30.0, 0.35, 1.0) * (hidden ? 0.35 : 1.0);
    fragColor = vec4(light, light * a, a < 0.001 ? 1.0 : 0.0, 1.0);
    gl_FragDepth = a * 0.998;
#else
    float height = clamp((position.y - body.y) / max(body.w, 0.1), 0.0, 1.0);
    float facing = abs(dot(normalize(normal), position / max(away, 1.0e-4)));
    fragColor = vec4(float(ghost + 1) / 255.0, height, facing, hidden ? 0.5 : 1.0);
#endif
}
