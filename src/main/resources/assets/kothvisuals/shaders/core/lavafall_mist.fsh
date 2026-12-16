#version 330
layout(std140) uniform Projection { mat4 ProjMat; };
layout(std140) uniform Fog { vec4 FogColor; float FogEnvironmentalStart; float FogEnvironmentalEnd; float FogRenderDistanceStart; float FogRenderDistanceEnd; float FogSkyEnd; float FogCloudsEnd; };
uniform sampler2D SceneDepth;
in vec2 uv;
in vec4 color;
in float distanceToCamera;
flat in vec2 options;
out vec4 fragColor;
float linearDepth(float z){return abs(ProjMat[3][2]/(2.0*z-1.0+ProjMat[2][2]));}
float hash(vec2 p){return fract(sin(dot(p,vec2(127.1,311.7)))*43758.5453);}
float noise(vec2 p){vec2 i=floor(p),f=fract(p);f=f*f*(3.0-2.0*f);return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),mix(hash(i+vec2(0,1)),hash(i+1.0),f.x),f.y);}
void main(){
 float scene=texture(SceneDepth,gl_FragCoord.xy/vec2(textureSize(SceneDepth,0))).r;
 if(scene<gl_FragCoord.z)discard;
 float soft=scene>.999999?1.0:smoothstep(0.0,.55,linearDepth(scene)-linearDepth(gl_FragCoord.z));
 float index=floor(uv.x/4.0);bool ember=mod(index,2.0)>0.5;float seed=floor(index*.5);
 vec2 p=vec2(mod(uv.x,4.0),uv.y)*2.0-1.0;float radius=length(p),a;
 if(ember){float core=1.0-smoothstep(.05,options.y>.5?.22:.7,radius);float halo=options.y>.5?exp(-radius*radius*6.0)*.35:0.0;a=max(core,halo)*(1.0-smoothstep(.75,1.0,radius));}
 else{float n=noise(p*3.0+vec2(seed,options.x*.18));float n2=noise(p*6.0-vec2(options.x*.1,seed));a=(1.0-smoothstep(.2,1.0,radius))*(.35+.45*n+.2*n2);}
 float fog=1.0-smoothstep(FogEnvironmentalStart,max(FogEnvironmentalStart+.01,FogEnvironmentalEnd),distanceToCamera);
 a*=color.a*soft*fog;if(a<.002)discard;fragColor=vec4(color.rgb,a);
}
