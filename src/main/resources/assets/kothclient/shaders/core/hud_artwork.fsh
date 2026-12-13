#version 330
uniform sampler2D Sampler0;
in vec2 panelUV; in vec4 vertexColor; flat in float cornerRadius;
out vec4 fragColor;
void main(){vec2 size=1.0/max(fwidth(panelUV),vec2(.0001));vec2 p=(panelUV-.5)*size;float r=min(cornerRadius,min(size.x,size.y)*.5);vec2 q=abs(p)-size*.5+r;float d=min(max(q.x,q.y),0.0)+length(max(q,vec2(0)))-r;float mask=1.0-smoothstep(-.5,.5,d);vec4 color=texture(Sampler0,panelUV)*vertexColor;fragColor=vec4(color.rgb,color.a*mask);}
