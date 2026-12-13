#version 330
layout(std140) uniform DynamicTransforms { mat4 ModelViewMat; vec4 ColorModulator; vec3 ModelOffset; mat4 TextureMat; };
layout(std140) uniform Projection { mat4 ProjMat; };
in vec3 Position; in vec2 UV0; in vec4 Color;
out vec2 sceneUV; out vec2 panelUV; out vec4 vertexColor; flat out float cornerRadius; flat out float panelMargin; flat out float panelFocus;
void main(){gl_Position=ProjMat*ModelViewMat*vec4(Position,1.0);sceneUV=gl_Position.xy/gl_Position.w*.5+.5;cornerRadius=floor(UV0.x*.5+.0001);float metadata=floor(UV0.y*.5+.0001);panelMargin=mod(metadata,64.0);panelFocus=floor(metadata/64.0);panelUV=vec2(UV0.x-2.0*cornerRadius,UV0.y-2.0*metadata);vertexColor=Color*ColorModulator;}
