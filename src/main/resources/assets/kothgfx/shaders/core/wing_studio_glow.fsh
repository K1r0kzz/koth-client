#version 330

layout(std140) uniform ProfileAvatar {
    mat4 ViewProj;
    mat4 View;
    vec4 Build;
    vec4 Rim;
};

uniform sampler2D Sampler0;

in vec2 vUv;
in vec3 vNormal;
in vec4 vColor;

out vec4 fragColor;

void main() {
    vec4 tex = texture(Sampler0, vUv);
    float a = tex.a * vColor.a;
    if (a < 0.004) {
        discard;
    }
    fragColor = vec4(vColor.rgb * tex.rgb, a);
}
