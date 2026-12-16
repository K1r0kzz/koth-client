#version 150
in vec2 texCoord;
in vec4 vertexColor;
out vec4 fragColor;
void main() {
  float d=abs(length(texCoord)-0.85);
  float a=1.0-smoothstep(0.018,0.105,d);
  if(a<0.005) discard;
  fragColor=vec4(vertexColor.rgb,vertexColor.a*a);
}
