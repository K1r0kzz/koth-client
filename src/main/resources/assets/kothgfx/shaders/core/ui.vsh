#version 330

#moj_import <kothgfx:frame.glsl>

in vec4 PosLocal;
in vec4 UvSize;
in vec4 Radii;
in vec4 Params;
in vec4 Clip;
in vec4 Extra;
in vec4 Color;
in vec4 Color2;

out vec2 vLocal;
out vec2 vUv;
out vec2 vScreen;
out vec4 vColor;
out vec4 vColor2;
flat out vec2 vHalf;
flat out vec4 vRadii;
flat out vec4 vParams;
flat out vec4 vClip;
flat out vec4 vExtra;

void main() {
    gl_Position = ProjMat * vec4(PosLocal.xy, 0.0, 1.0);

    vScreen = PosLocal.xy;
    vLocal = PosLocal.zw;
    vUv = UvSize.xy;
    vHalf = UvSize.zw;
    vRadii = Radii;
    vParams = Params;
    vClip = Clip;
    vExtra = Extra;

    vColor = vec4(Color.rgb * Color.a, Color.a);
    vColor2 = vec4(Color2.rgb * Color2.a, Color2.a);
}
