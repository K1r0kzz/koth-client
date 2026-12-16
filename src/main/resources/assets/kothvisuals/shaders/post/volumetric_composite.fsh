#version 330
uniform sampler2D InSampler;uniform sampler2D RaysSampler;uniform sampler2D DepthSampler;
layout(std140) uniform LightConfig {mat4 InvVP;mat4 VP;vec4 Light;vec4 Config;vec4 Tint;vec4 Quality;};

in vec2 texCoord;out vec4 fragColor;
vec3 position(vec2 uv,float z){vec4 p=InvVP*vec4(uv*2.-1.,z*2.-1.,1);return p.xyz/p.w;}
void main(){
 vec4 original=texture(InSampler,texCoord);float depth=texture(DepthSampler,texCoord).r;
 float distance=min(length(position(texCoord,min(depth,.99999)))/Config.w,1.);
 vec3 rays=vec3(0);float weights=0.;vec2 pixel=1./vec2(textureSize(RaysSampler,0));
 for(int i=0;i<5;i++){
  if(Tint.w<.5&&i>0)break;vec2 offset=i==1?vec2(1,0):i==2?vec2(-1,0):i==3?vec2(0,1):i==4?vec2(0,-1):vec2(0);
  vec4 tap=texture(RaysSampler,texCoord+offset*pixel);float weight=exp(-abs(tap.a-distance)*300.)*(i==0?2.:1.);
  rays+=tap.rgb*weight;weights+=weight;
 }
 rays/=max(weights,.0001);fragColor=vec4(original.rgb+rays*(1.-clamp(original.rgb,0.,1.)),original.a);
}
