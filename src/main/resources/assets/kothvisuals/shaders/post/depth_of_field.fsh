#version 330
uniform sampler2D InSampler;uniform sampler2D DepthSampler;
layout(std140) uniform SamplerInfo { vec2 OutSize;vec2 InSize;vec2 DepthSize; };
layout(std140) uniform FocusConfig {mat4 Inverse;vec4 Focus;vec4 Options;vec4 Forward;vec4 Reserved;};
in vec2 texCoord;out vec4 fragColor;
float depthAt(vec2 uv){float d=texture(DepthSampler,uv).r;if(d>.99999)return 512.;vec4 p=Inverse*vec4(uv*2.-1.,d*2.-1.,1);return max(.01,dot(p.xyz/p.w,Forward.xyz));}
float coc(float d){float diff=d-Focus.x;if(diff<0.&&Options.x<.5||diff>=0.&&Options.y<.5)return 0.;return smoothstep(Focus.y*.5,Focus.y*2.5,abs(diff));}
void main(){
 vec3 original=texture(InSampler,texCoord).rgb;float centerDepth=depthAt(texCoord);float blur=coc(centerDepth);
 if(blur<.005){fragColor=vec4(original,1);return;}
 vec3 sum=original;float total=1.;vec2 inset=.5/InSize;
 float radius=Focus.z*blur*min(2.,InSize.y/1080.);
 for(int i=0;i<24;i++){
  if(i>=int(Focus.w))break;
  float r=sqrt((float(i)+.5)/Focus.w),angle=float(i)*2.39996323;
  vec2 uv=clamp(texCoord+vec2(cos(angle),sin(angle))*r*radius/InSize,inset,1.-inset);
  float d=depthAt(uv);float sampleBlur=coc(d);float weight=1.;
  // Preserve focused foreground silhouettes instead of smearing them into the background.
  if(d<centerDepth-max(.15,Focus.y*.15))weight=sampleBlur*.15;
  if(centerDepth<Focus.x&&d>centerDepth+max(.15,Focus.y*.2))weight=.1;
  vec3 color=texture(InSampler,uv).rgb;
  float highlight=smoothstep(.65,1.,dot(color,vec3(.2126,.7152,.0722)));
  weight*=1.+highlight*Options.z*.6;
  sum+=color*weight;total+=weight;
 }
 fragColor=vec4(sum/total,1);
}
