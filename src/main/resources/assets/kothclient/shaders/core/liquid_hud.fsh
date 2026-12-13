#version 330
uniform sampler2D Sampler0;
in vec2 sceneUV; in vec2 panelUV; in vec4 vertexColor; flat in float cornerRadius; flat in float panelMargin; flat in float panelFocus;
out vec4 fragColor;

// Apple-style liquid glass: a clear slab you see straight through. The flat face barely touches the scene;
// the rounded rim acts as a thick lens that bends and splits the scene, and a thin specular line traces the
// edge on two opposite corners. Nothing here makes the panel milky or dark.
vec3 sceneAt(vec2 uv){ return texture(Sampler0,clamp(uv,vec2(.0005),vec2(.9995))).rgb; }

void main(){
    vec2 size=1.0/max(fwidth(panelUV),vec2(.0001));
    vec2 p=(panelUV-.5)*size;                        // physical pixels from the centre, y down
    vec2 halfSize=max(vec2(.5),size*.5-vec2(panelMargin));
    float radius=min(cornerRadius,min(halfSize.x,halfSize.y));
    vec2 corner=abs(p)-(halfSize-vec2(.45))+radius;
    float distance=min(max(corner.x,corner.y),0.0)+length(max(corner,vec2(0)))-radius;
    float inset=-distance;                            // pixels inside the rim
    float mask=smoothstep(-.6,.6,inset);

    vec2 q=max(corner,vec2(0));
    vec2 normal=length(q)>.0001?normalize(q)*sign(p):(corner.x>corner.y?vec2(sign(p.x),0):vec2(0,sign(p.y)));

    // Lens profile: a quarter-circle bevel. slope is 0 on the flat face and rises steeply at the edge.
    float bevel=clamp(min(halfSize.x,halfSize.y)*.6,3.0,16.0);
    float x=clamp(1.0-inset/bevel,0.0,1.0);
    float slope=x/sqrt(max(1.0-x*x*.96,.04));
    float edge=x*x;

    vec2 px=fwidth(sceneUV);
    vec2 n=vec2(normal.x,-normal.y);
    vec2 uv=sceneUV;
#ifdef STATIC_SCENE
    uv.y=1.0-uv.y;
    n.y=-n.y;
#endif
    // The rim pulls the scene from further inside, so it looks compressed and wrapped around the edge.
    vec2 bend=-n*slope*bevel*.55*px;
    vec2 split=-n*edge*1.6*px;
    vec3 seen=vec3(sceneAt(uv+bend+split).r,sceneAt(uv+bend).g,sceneAt(uv+bend-split).b);

    vec3 tint=vertexColor.rgb;
    float luma=dot(seen,vec3(.2126,.7152,.0722));
    // Faint vibrancy and a whisper of theme colour; the scene keeps its own brightness.
    vec3 glass=mix(vec3(luma),seen,1.08);
    glass=mix(glass,tint*max(luma,.15)*1.6,.04);
    // Only near-white backgrounds are held back so white HUD text still reads.
    glass*=mix(1.0,.82/max(.001,luma),smoothstep(.82,1.0,luma));

    // Specular rim: a thin bright line, strongest on the top-left and bottom-right edges.
    float line=exp(-abs(inset-.9)*1.6);
    float facing=dot(normal,normalize(vec2(-.62,-.78)));
    float light=pow(abs(facing),3.0)*(facing>0.0?1.0:.55);
    glass+=vec3(line*(.10+.55*light));
    // Soft inner glow just inside the rim, like light caught in the thickness of the glass.
    glass+=vec3(.06*edge*(.35+.65*light));
    glass+=tint*line*.35*panelFocus;

    // Very light contact shadow outside the edge so the slab sits on the scene.
    vec2 shadowCorner=abs(p-vec2(0,1.5))-(halfSize-vec2(.45))+radius;
    float shadowDistance=min(max(shadowCorner.x,shadowCorner.y),0.0)+length(max(shadowCorner,vec2(0)))-radius;
    float shadow=.10*exp(-max(shadowDistance,0.0)*1.1)*(1.0-mask);
    float total=(mask+shadow)*vertexColor.a;
    if(total<.001)discard;
    fragColor=vec4(glass*mask/max(.001,mask+shadow),min(total,1.0));
}
