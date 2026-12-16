#version 150
in vec4 tint;in vec2 uv;out vec4 fragColor;
void main(){
 float alpha;
 if(uv.x<0.)alpha=smoothstep(0.,.25,uv.y)*(1.-smoothstep(.75,1.,uv.y));
 else{float r=length(uv-.5)*2.;alpha=exp(-r*r*8.)*.5+(1.-smoothstep(.02,.22,r))*.5;alpha*=1.-smoothstep(.75,1.,r);}
 if(alpha<.003)discard;fragColor=vec4(tint.rgb,tint.a*alpha);
}
