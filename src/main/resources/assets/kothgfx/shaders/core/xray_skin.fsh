#version 330

#moj_import <kothgfx:xray.glsl>


uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec3 world;
in vec3 normal;
flat in int body;
flat in int material;

out vec4 fragColor;

void main() {
    vec4 surface = texture(Sampler0, texCoord0);
    if (surface.a < 0.1) {
        discard;
    }
    vec3 n = normalize(normal);
    vec3 eye = normalize(world);
    if (dot(n, eye) > 0.0) {
        n = -n;
    }
    float key = max(dot(n, normalize(vec3(-0.55, 0.75, 0.45))), 0.0);
    float fill = max(dot(n, normalize(vec3(0.7, 0.2, 0.4))), 0.0);
    float rim = pow(1.0 - max(dot(n, -eye), 0.0), 3.0);
    vec3 light = vec3(0.34) + vec3(0.72) * key + vec3(0.22, 0.2, 0.3) * fill;
    vec3 color = surface.rgb * light + XRayFirst.rgb * rim * 0.25;
    fragColor = vec4(color, 1.0);
}
