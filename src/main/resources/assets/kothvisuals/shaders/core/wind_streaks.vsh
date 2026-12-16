#version 330
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>
in vec3 Position;
in vec2 UV0;
in vec4 Color;
out vec2 uv;
out vec4 color;
out vec3 viewPosition;
void main(){
 vec4 view=ModelViewMat*vec4(Position,1.0);
 gl_Position=ProjMat*view;viewPosition=view.xyz;uv=UV0;color=Color;
}
