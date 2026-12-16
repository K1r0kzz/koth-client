#version 330
uniform sampler2D InSampler;
uniform sampler2D DepthSampler;
layout(std140) uniform SamplerInfo { vec2 OutSize; vec2 InSize; vec2 DepthSize; };
layout(std140) uniform ReflectionConfig {
 mat4 VP;mat4 InvVP;vec4 Config;vec4 Options;vec4 Flags;
 vec4 Bounds[96];vec4 Entities[64];
};
in vec2 texCoord;out vec4 fragColor;
vec3 unproject(vec2 uv,float depth){vec4 v=InvVP*vec4(uv*2.0-1.0,depth*2.0-1.0,1.0);return v.xyz/v.w;}
bool project(vec3 p,out vec2 uv){vec4 v=VP*vec4(p,1);uv=v.xy/v.w*.5+.5;return v.w>0.0&&all(greaterThan(uv,vec2(.002)))&&all(lessThan(uv,vec2(.998)));}
bool entity(vec3 p){for(int i=0;i<32;i++){if(i>=int(Flags.z))break;if(all(greaterThanEqual(p,Entities[i*2].xyz))&&all(lessThanEqual(p,Entities[i*2+1].xyz)))return true;}return false;}
vec3 sampleReflection(vec2 uv,float rough){
 vec3 color=texture(InSampler,uv).rgb;
 if(Flags.y>.5&&rough>.01){vec2 delta=(1.0+rough*4.0)/InSize;float center=texture(DepthSampler,uv).r;float total=1.;
  for(int i=0;i<4;i++){vec2 off=vec2(i==0?1:i==1?-1:0,i==2?1:i==3?-1:0)*delta;vec2 at=clamp(uv+off,vec2(.001),vec2(.999));float d=texture(DepthSampler,at).r;float weight=1.-smoothstep(.0005,.008,abs(center-d));color+=texture(InSampler,at).rgb*weight;total+=weight;}color/=total;
 }return color;
}
void main(){
 vec3 original=texture(InSampler,texCoord).rgb;fragColor=vec4(original,1);
 float depth=texture(DepthSampler,texCoord).r;vec3 scene=unproject(texCoord,min(depth,.99999));vec3 dir=normalize(scene);float sceneDistance=length(scene);
 float nearest=Config.w;vec3 normal=vec3(0);float material=0.;
 vec3 invDir=1./(sign(dir)*max(abs(dir),vec3(.000001))+vec3(.00000001));
 for(int i=0;i<48;i++){
  if(i>=int(Config.x))break;
  vec3 lo=Bounds[i*2].xyz,hi=Bounds[i*2+1].xyz;
  vec3 a=lo*invDir,b=hi*invDir;vec3 near3=min(a,b),far3=max(a,b);
  float start=max(max(near3.x,near3.y),near3.z),end=min(min(far3.x,far3.y),far3.z);
  float type=Bounds[i*2].w;
  // Match a displaced water top to its actual scene depth rather than rejecting it
  // against the static fluid plane. Keep solid occluders and unrelated pixels strict.
  bool displacedWater=type==1.&&dir.y<-.001&&depth<.99999&&abs(scene.y-hi.y)<.18
      &&all(greaterThanEqual(scene.xz,lo.xz))&&all(lessThanEqual(scene.xz,hi.xz));
  if(displacedWater)start=sceneDistance;
  if(start<=.02||end<start||start>=nearest||start>sceneDistance+.05)continue;
  vec3 n=near3.x>=near3.y&&near3.x>=near3.z?vec3(-sign(dir.x),0,0):near3.y>=near3.z?vec3(0,-sign(dir.y),0):vec3(0,0,-sign(dir.z));
  if(displacedWater)n=vec3(0,1,0);
  if(type==1.&&n.y<.5)continue;
  nearest=start;normal=n;material=type;
 }
 if(material==0.)return;
 vec3 origin=dir*nearest;
 float rough=clamp(Options.x*(material==2.? .45:material==4.? .35:material==5.? .65:1.),0.,1.);
 if(material==1.)normal=normalize(normal+vec3(sin(Options.y)*.025,0,cos(Options.y*.8)*.025));
 vec3 reflected=reflect(dir,normal);vec3 start=origin+normal*.06;vec2 hitUV=vec2(0);float confidence=0.;
 float stepSize=Config.w/Config.y,previousT=.05;
 for(int i=0;i<48;i++){
  if(i>=int(Config.y))break;
  float t=.1+(float(i)+1.)*stepSize;vec3 at=start+reflected*t;vec2 uv;
  if(!project(at,uv))break;
  float z=texture(DepthSampler,uv).r;
  if(z>.99999){previousT=t;continue;}
  vec3 there=unproject(uv,z);float gap=length(at)-length(there);
  if(gap>0.&&gap<stepSize*1.8){
   float low=previousT,high=t;
   for(int j=0;j<5;j++){float mid=(low+high)*.5;vec2 testUV;if(!project(start+reflected*mid,testUV))break;float dd=texture(DepthSampler,testUV).r;vec3 hit=unproject(testUV,dd);if(length(start+reflected*mid)>length(hit))high=mid;else low=mid;}
   vec3 finalPoint=start+reflected*high;vec2 finalUV;if(!project(finalPoint,finalUV))break;
   vec3 hit=unproject(finalUV,texture(DepthSampler,finalUV).r);
   if(length(hit-finalPoint)<.12+high*.015&&distance(hit,origin)>.15){
    if(Options.z<.5&&entity(hit))break;
    hitUV=finalUV;confidence=1.-smoothstep(Config.w*.65,Config.w,high);break;
   }
  }previousT=t;
 }
 // Only use sky pixels actually available in the scene; otherwise retain diffuse shading.
 if(confidence==0.&&Options.w>.5){vec2 uv;if(project(start+reflected*Config.w,uv)&&texture(DepthSampler,uv).r>.99999){hitUV=uv;confidence=.65;}}
 if(confidence<=0.)return;
 float edge=min(min(hitUV.x,1.-hitUV.x),min(hitUV.y,1.-hitUV.y));confidence*=smoothstep(0.,.09,edge);
 float f0=material==4.? .62:material==5.? .12:material==1.? .02:.04;
 float fresnel=Flags.x>.5? f0+(1.-f0)*pow(1.-max(0.,dot(-dir,normal)),5.):(material==4.?.7:.45);
 float weight=Config.z*confidence*fresnel*(1.-rough*.75)*(1.-smoothstep(Config.w*.7,Config.w,nearest));
 // Transparent water/glass never becomes a solid mirror; diffuse lighting remains visible.
 weight=min(weight,material==1.||material==3.?.45:.65);
 fragColor=vec4(mix(original,sampleReflection(hitUV,rough),weight),1);
}
