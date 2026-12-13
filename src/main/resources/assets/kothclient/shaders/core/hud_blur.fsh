#version 330
uniform sampler2D Sampler0;
in vec2 texCoord;out vec4 fragColor;
void main(){
#ifdef HORIZONTAL
 vec2 stepUV=vec2(1.5,0.0)/vec2(textureSize(Sampler0,0));
#else
 vec2 stepUV=vec2(0.0,0.75)/vec2(textureSize(Sampler0,0));
#endif
 const float w[5]=float[5](70.0,56.0,28.0,8.0,1.0);
 vec4 c=texture(Sampler0,texCoord)*w[0];
 for(int i=1;i<5;i++)c+=(texture(Sampler0,texCoord+float(i)*stepUV)+texture(Sampler0,texCoord-float(i)*stepUV))*w[i];
 fragColor=c/256.0;
}
