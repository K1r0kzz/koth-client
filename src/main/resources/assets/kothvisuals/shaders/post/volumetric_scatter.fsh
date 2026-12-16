#version 330
uniform sampler2D DepthSampler;
layout(std140) uniform LightConfig {mat4 InvVP;mat4 VP;vec4 Light;vec4 Config;vec4 Tint;vec4 Quality;};

in vec2 texCoord;out vec4 fragColor;
vec3 position(vec2 uv,float z){vec4 p=InvVP*vec4(uv*2.-1.,z*2.-1.,1);return p.xyz/p.w;}
float lit(vec3 point){
 bool sky=false;float visibility=1.;
 for(int j=0;j<6;j++){
  float distance=Config.z*(exp2(float(j)+1.)-1.)/63.;
  vec3 test=point+Light.xyz*distance;vec4 clip=VP*vec4(test,1);
  if(clip.w<=.01)return 0.;vec3 ndc=clip.xyz/clip.w;vec2 uv=ndc.xy*.5+.5;
  if(any(lessThan(uv,vec2(.002)))||any(greaterThan(uv,vec2(.998))))return 0.;
  float z=texture(DepthSampler,uv).r;
  if(z>.99999){sky=true;continue;}
  float scene=length(position(uv,z)),along=length(test);
  // Any known solid surface before the sun ray blocks it. Feather only the contact boundary.
  float margin=scene-along;float v=Tint.w>.5?smoothstep(-.03,.12,margin):step(0.,margin);
  visibility=min(visibility,v);if(visibility<.001)return 0.;
 }
 return sky?visibility:0.;
}
void main(){
 float depth=texture(DepthSampler,texCoord).r;vec3 scene=position(texCoord,min(depth,.99999));float sceneDistance=length(scene);
 float end=min(max(0.,sceneDistance-.08),min(Config.z,Config.w));
 fragColor=vec4(0,0,0,min(sceneDistance/Config.w,1.));if(end<.2||Light.w<=0.||Config.x<=0.||Config.y<=0.)return;
 vec3 ray=normalize(scene);float phase=.18+.82*pow(max(0.,dot(ray,Light.xyz)),4.);
 float sum=0.;int count=int(Quality.x);float stepSize=end/float(count);
 // Fixed stratification avoids random-frame shimmer and keeps transitions stable.
 for(int i=0;i<32;i++){if(i>=count)break;float distance=(float(i)+.5)*stepSize;
  vec3 point=ray*distance;float attenuation=exp(-distance*.025*Config.y)*(1.-smoothstep(Config.w*.65,Config.w,distance));
  sum+=lit(point)*attenuation*stepSize;
 }
 float scattering=(1.-exp(-sum*.025*Config.y))*phase*Light.w*Config.x;
 fragColor.rgb=Tint.rgb*min(scattering,.5);
}
