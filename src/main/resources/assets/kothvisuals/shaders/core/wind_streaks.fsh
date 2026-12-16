#version 330
#moj_import <minecraft:fog.glsl>
in vec2 uv;
in vec4 color;
in vec3 viewPosition;
out vec4 fragColor;
void main(){
 float taper=sin(clamp(uv.x,0.0,1.0)*3.14159265);
 float crossSection=abs(uv.y*2.0-1.0)/max(.02,sqrt(taper));
 float core=1.0-smoothstep(.12,.65,crossSection);
 float soft=(1.0-smoothstep(.1,1.0,crossSection))*.25;
 float alpha=color.a*taper*max(core,soft);
 if(alpha<.002)discard;
 fragColor=apply_fog(vec4(color.rgb,alpha),length(viewPosition),max(length(viewPosition.xz),abs(viewPosition.y)),FogEnvironmentalStart,FogEnvironmentalEnd,FogRenderDistanceStart,FogRenderDistanceEnd,FogColor);
}
