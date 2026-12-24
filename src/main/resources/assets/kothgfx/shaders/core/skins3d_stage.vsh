#version 330

layout(std140) uniform SkinStage {
    mat4 ViewProj;
    mat4 View;
    mat4 Parts[7];
    vec4 Depth[2];
    vec4 Rim;
    vec4 Params;
};

in vec3 Position;
in vec2 UV0;
in vec4 Color;
in vec3 Normal;

out vec2 vUv;
out vec3 vNormal;
out float vShade;

void main() {
    int code = int(Color.g * 255.0 + 0.5);
    int part = code & 7;
    int dir = int(Color.b * 255.0 + 0.5);
    vec3 grow = vec3(float(dir % 3), float((dir / 3) % 3), float(dir / 9)) - 1.0;
    float thickness = part < 4 ? Depth[0][part] : Depth[1][part - 4];
    vec3 local = Position + grow * thickness;
    mat4 toStage = Parts[part];
    gl_Position = ViewProj * (toStage * vec4(local, 1.0));
    vUv = UV0;
    vNormal = mat3(View) * (mat3(toStage) * Normal);
    vShade = Color.r;
}
