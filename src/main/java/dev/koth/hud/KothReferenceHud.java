package dev.koth.hud;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import java.util.*;
import net.minecraft.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.EntityHitResult;

/** Reference HUDs: world-derived data, bounded graph histories and the existing media bridge. */
public final class KothReferenceHud {
    private final KothSettings settings;
    private final KothHudGraph graphs=new KothHudGraph();
    private final float[] speeds=new float[60],gpu=new float[60];
    private int cursor,ticks;
    private long sampledAt;
    private ClientWorld world;
    private double lastX,lastZ;
    private float speed,gpuLoad=Float.NaN;
    private LivingEntity target;
    private long targetSeen;
    private List<? extends PlayerEntity> nearby=List.of();
    private float displayedTarget=-1;private int displayedTargetId;private long targetFrame;
    private String speedLabel="Speed - 0.0 b/s",gpuLabel="GPU Usage - —";
    public KothReferenceHud(KothSettings settings){this.settings=settings;}
    public static boolean handles(KothHud.Widget widget){return switch(widget){case MEDIA,LYRICS,NEARBY,TARGET,SPEED,GPU,VITALS,NETWORK->true;default->false;};}
    public void tick(MinecraftClient client){
        boolean media=client.player!=null&&settings.preferences.showHud&&(!settings.preferences.hud.get(KothHud.Widget.MEDIA).hidden
            ||dev.koth.hud.pill.PillHud.enabled()&&!settings.preferences.hud.get(KothHud.Widget.ISLAND).hidden);
        boolean detect=KothRuntimeModules.settingValue("Spotify HUD","Auto Detect",new com.google.gson.JsonPrimitive(true)).getAsBoolean();
        boolean albumAccent=KothAdaptiveAccent.ALBUM.equals(KothAdaptiveAccent.mode(settings.preferences))&&KothRuntimeModules.mediaServiceEnabled();
        // World Lyrics needs the song too, even with the HUD hidden.
        String lyrics=dev.koth.addon.fx.module.impl.render.WorldLyricsModule.NAME;
        boolean worldLyrics=client.player!=null&&dev.koth.module.combat.KothPvpCombat.owns(lyrics)&&dev.koth.module.combat.KothPvpCombat.enabled(lyrics);
        KothSpotifyBridge.request((media||albumAccent||worldLyrics)&&detect);KothSpotifyBridge.tick();
        if(media)nowPlayingToast();
        KothGpuTelemetry.request(client.player!=null&&settings.preferences.showHud&&!settings.preferences.hud.get(KothHud.Widget.GPU).hidden);
        KothConnection.tick(client,client.player!=null&&!dev.koth.hud.pill.PillHud.enabled()&&settings.preferences.showHud&&!settings.preferences.hud.get(KothHud.Widget.NETWORK).hidden);
        if(client.player==null||client.world==null){world=null;target=null;nearby=List.of();return;}
        double x=client.player.getX(),z=client.player.getZ();
        if(world!=client.world){world=client.world;lastX=x;lastZ=z;Arrays.fill(speeds,0);Arrays.fill(gpu,Float.NaN);target=null;}
        double delta=Math.hypot(x-lastX,z-lastZ);lastX=x;lastZ=z;speed=delta>16?0:(float)(delta*20);
        if(++ticks%2==0){int workload=KothGpuTelemetry.value();gpuLoad=workload>=0?workload:Float.NaN;
            sampledAt=System.nanoTime();speeds[cursor]=speed;gpu[cursor]=gpuLoad;cursor=(cursor+1)%speeds.length;
            speedLabel=String.format(Locale.ROOT,"Speed - %.1f b/s",speed);
            gpuLabel=Float.isFinite(gpuLoad)?"GPU Usage - "+Math.round(gpuLoad)+"%":"GPU Usage - —";
        }
        if(client.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity living && living!=client.player && living.isAlive()){
            target=living;targetSeen=System.nanoTime();
        }
        if(target!=null&&(!target.isAlive()||client.player.distanceTo(target)>32||System.nanoTime()-targetSeen>2_000_000_000L))target=null;
        if(ticks%10==0)nearby=world.getPlayers().stream().filter(player->player!=client.player&&player.isAlive()&&client.player.distanceTo(player)<=64)
            .sorted(Comparator.comparingDouble(player->client.player.distanceTo(player))).toList();
    }
    public boolean empty(KothHud.Widget widget){
        // The lyrics are part of the Spotify card now; the old separate lyrics widget never shows.
        if(widget==KothHud.Widget.LYRICS)return true;
        return widget==KothHud.Widget.MEDIA&&KothSpotifyBridge.snapshot().duration()<=0 || widget==KothHud.Widget.TARGET&&target==null;
    }
    /** Space between the player and its lyrics inside the Spotify card. */
    public static final int LYRICS_GAP=0;
    /** While true the player and lyrics share one plate (drawn once by draw), so neither draws its own. */
    private boolean fused;

    /** In game: lyrics are on and this song has some (or they are loading). */
    private boolean lyricsShownInGame(){
        var song=KothSpotifyBridge.snapshot();
        if(song.duration()<=0||!lyricsAvailable(settings))return false;
        var state=lyricsDoc(song).state();
        return !(state==KothLyrics.State.NONE||state==KothLyrics.State.ERROR||state==KothLyrics.State.OFF);
    }

    /** Height of the Spotify card with its lyrics under the player (preview: the sample lyrics whenever they are on). */
    public int mediaHeight(boolean preview){
        boolean lyrics=preview?lyricsAvailable(settings):lyricsShownInGame();
        return KothHud.Widget.MEDIA.height+(lyrics?LYRICS_GAP+lyricsHeight():0);
    }

    /** Same as {@link #mediaHeight(boolean)} with preview on, for the HUD editor. */
    public static int previewMediaHeight(KothSettings settings){
        return KothHud.Widget.MEDIA.height+(lyricsAvailable(settings)?LYRICS_GAP+lyricsHeight():0);
    }

    public void draw(DrawContext g,KothPaint paint,KothTypography type,KothHud.Widget widget,int accent,int opacity,boolean selected,boolean preview){
        int w=widget.width,h=widget.height;
        if(widget==KothHud.Widget.MEDIA){
            if(!(preview?lyricsAvailable(settings):lyricsShownInGame())){
                media(g,paint,type,accent,opacity,selected,preview);
                return;
            }
            // One card: a single plate behind the player and its lyrics, with only a faint hairline between them.
            int full=KothHud.Widget.MEDIA.height+LYRICS_GAP+lyricsHeight(),tint=cardTint(accent);
            String style=choice("Lyrics Style","Spotify");
            int fill=style.equals("Spotify")?Math.round(Math.max(opacity,85)*2.55f)<<24|spotifyCard(tint)&0xFFFFFF:KothHudCards.surface(tint,opacity);
            paint.hudPlate(g,0,0,w,full,9,fill,selected?accent:0x16FFFFFF,255);
            g.fill(10,KothHud.Widget.MEDIA.height,w-10,KothHud.Widget.MEDIA.height+1,0x14FFFFFF);
            fused=true;
            var pose=g.getMatrices();
            try{
                media(g,paint,type,accent,opacity,selected,preview);
                pose.pushMatrix();
                try{pose.translate(0,KothHud.Widget.MEDIA.height+LYRICS_GAP);lyrics(g,paint,type,accent,opacity,selected,preview);}
                finally{pose.popMatrix();}
            }finally{fused=false;}
            return;
        }
        if(widget!=KothHud.Widget.VITALS&&widget!=KothHud.Widget.MEDIA&&widget!=KothHud.Widget.LYRICS)paint.hudPlate(g,0,0,w,h,8,KothHudCards.surface(accent,opacity),selected?accent:0x16FFFFFF,255);
        switch(widget){
            case MEDIA->media(g,paint,type,accent,opacity,selected,preview);
            case LYRICS->lyrics(g,paint,type,accent,opacity,selected,preview);
            case NEARBY->nearby(g,type,accent,preview);
            case TARGET->target(g,paint,type,accent,preview);
            case SPEED,GPU->{boolean isSpeed=widget==KothHud.Widget.SPEED;
                String label=preview?(isSpeed?"Speed - 4.3 b/s":"GPU Usage - 67%"):isSpeed?speedLabel:gpuLabel;
                KothHudCards.ink(g,type,label,5,3,isSpeed?6:7,0xFFF7F5FA,true);
                g.fill(5,14,w-5,15,0x35FFFFFF);
                graph(g,isSpeed?speeds:gpu,preview,5,19,w-10,h-23,isSpeed?6:100,accent);
            }
            case VITALS->vitals(g,paint,type,preview);
            case NETWORK->network(g,type,w,preview);
            default->throw new IllegalArgumentException(widget.name());
        }
    }
    // ---- Spotify player card ---------------------------------------------------------------------------------
    // Album art on the left; title (scrolls when long) with the "now playing" bars, artist, previous / play / next,
    // then elapsed time, a seekable progress bar and the length. Tinted with the album cover's colour.
    private static final String SPOTIFY="Spotify HUD";
    private int barX0=-1,barX1=-1,barY=46,ctrlY=31,prevX=86,playX=104,nextX=122;
    private long toastSeen,lastToast;

    public static boolean flag(String key,boolean fallback){
        var value=KothRuntimeModules.settingValue(SPOTIFY,key,new com.google.gson.JsonPrimitive(fallback));
        try{return value!=null&&value.isJsonPrimitive()?value.getAsBoolean():fallback;}catch(RuntimeException wrong){return fallback;}
    }
    public static double number(String key,double fallback){
        var value=KothRuntimeModules.settingValue(SPOTIFY,key,new com.google.gson.JsonPrimitive(fallback));
        try{return value!=null&&value.isJsonPrimitive()?value.getAsDouble():fallback;}catch(RuntimeException wrong){return fallback;}
    }
    static String choice(String key,String fallback){
        var value=KothRuntimeModules.settingValue(SPOTIFY,key,new com.google.gson.JsonPrimitive(fallback));
        return value!=null&&value.isJsonPrimitive()?value.getAsString():fallback;
    }
    /** The album cover's colour when Album Colours is on and a cover is showing, else the accent. */
    private static int cardTint(int accent){
        int cover=KothSpotifyBridge.coverAccent();
        return flag("Album Colours",true)&&cover!=0?cover|0xFF000000:accent|0xFF000000;
    }
    private static String clock(long millis){
        long seconds=Math.max(0,millis/1000);
        return seconds/60+":"+(seconds%60<10?"0":"")+seconds%60;
    }
    private static int withAlpha(int color,int alpha){return ((color>>>24)*Math.clamp(alpha,0,255)/255)<<24|color&0xFFFFFF;}
    private static int blend(int from,int to,float amount){
        float t=Math.clamp(amount,0,1);
        int a=Math.round((from>>>24)*(1-t)+(to>>>24)*t),r=Math.round((from>>16&255)*(1-t)+(to>>16&255)*t);
        int gr=Math.round((from>>8&255)*(1-t)+(to>>8&255)*t),b=Math.round((from&255)*(1-t)+(to&255)*t);
        return a<<24|r<<16|gr<<8|b;
    }

    private void media(DrawContext g,KothPaint paint,KothTypography type,int accent,int opacity,boolean selected,boolean preview){
        var song=KothSpotifyBridge.snapshot();
        boolean sample=preview&&song.duration()<=0;
        int w=KothHud.Widget.MEDIA.width,h=KothHud.Widget.MEDIA.height;
        int tint=cardTint(accent);
        if(!fused)paint.hudPlate(g,0,0,w,h,9,KothHudCards.surface(tint,opacity),selected?accent:0x16FFFFFF,255);
        long now=System.nanoTime();
        // A new song: the cover pops in and the text slides into place.
        float pop=settings.preferences.motion&&!sample?1-(float)Math.pow(1-Math.clamp((now-KothSpotifyBridge.trackChangedAt())/340_000_000f,0,1),3):1;
        boolean art=flag("Album Art",true);
        int size=h-8,textX=art?size+11:9,right=w-7,textW=right-textX;
        if(art){
            var pose=g.getMatrices();
            pose.pushMatrix();
            float scale=.88f+.12f*pop;
            pose.translate(4+size/2f,4+size/2f);pose.scale(scale,scale);pose.translate(-size/2f,-size/2f);
            if(song.cover()!=null)KothLiquidGlass.artwork(g,song.cover(),0,0,size,size,5);
            else{paint.fadingPanel(g,0,0,size,size,5,0x35202028,0x30FFFFFF,255);KothHudSymbols.draw(g,KothHudSymbols.Symbol.MUSIC,size/2-10,size/2-10,20,tint);}
            pose.popMatrix();
        }
        String title=sample?"Midnight Drive":song.title(),artist=sample?"Preview Artist":song.artist();
        boolean playing=sample||KothSpotifyBridge.playing(song.playing());
        int slide=Math.round(6*(1-pop));
        int bars=playing?9:0;
        drawTitle(g,type,title==null?"":title,textX+slide,5,textW-bars-(bars>0?3:0),now);
        if(bars>0)equalizer(g,right-bars+1,6,tint,now);
        type.draw(g,type.fit(artist==null?"":artist,textW,6,false),textX+slide,17,6,KothHudCards.mix(0xFFB3B3B3,tint,.14f),false);
        // Previous / play-pause / next, clickable with the chat open: they brighten under the cursor, the pressed one
        // flashes, and play/pause swaps at once. Play sits in a white circle, like Spotify's own button.
        boolean busy=KothSpotifyBridge.controlBusy();
        long since=now-KothSpotifyBridge.lastControlAt();
        var pressed=since<350_000_000L?KothSpotifyBridge.lastControl():null;
        int flash=pressed==null?0:Math.round(255*(1-since/350_000_000f));
        int cx=textX+textW/2,cy=31;
        prevX=cx-19;playX=cx;nextX=cx+19;ctrlY=cy;
        mediaButton(g,paint,prevX,cy,5,KothHudSymbols.Symbol.PREVIOUS,hovered(prevX,cy,7),pressed==KothSpotifyBridge.Control.PREVIOUS?flash:0,tint,busy);
        boolean overPlay=hovered(playX,cy,8);
        paint.fadingPanel(g,playX-7,cy-7,15,15,7,0xFFFFFFFF,0,busy?150:overPlay?255:232);
        if(pressed==KothSpotifyBridge.Control.TOGGLE&&flash>0)paint.fadingPanel(g,playX-9,cy-9,19,19,9,0,tint,flash);
        KothHudSymbols.draw(g,playing?KothHudSymbols.Symbol.PAUSE:KothHudSymbols.Symbol.PLAY,playX-3,cy-4,8,0xFF121212);
        mediaButton(g,paint,nextX,cy,5,KothHudSymbols.Symbol.NEXT,hovered(nextX,cy,7),pressed==KothSpotifyBridge.Control.NEXT?flash:0,tint,busy);
        if(now-volumeShownAt<1_400_000_000L){
            // Spotify's own volume after a scroll over the buttons, shown on the cover.
            float volume=KothSpotifyVolume.volume();
            String label=volume<0?"Vol  —":"Vol  "+Math.round(volume*100)+"%";
            int labelW=type.width(label,5,true)+8;
            paint.fadingPanel(g,art?4+(size-labelW)/2:textX,art?h-18:4,labelW,11,4,0xE6101014,0,255);
            type.draw(g,label,(art?4+(size-labelW)/2:textX)+4,art?h-17:5,5,0xFFFFFFFF,true);
        }
        if(!flag("Progress Bar",true)){barX0=barX1=-1;return;}
        long position=sample?83_000:song.position(),duration=sample?214_000:song.duration();
        float progress=duration<=0?0:Math.clamp(position/(float)duration,0,1);
        int by=h-7,x0=textX,x1=right;
        if(flag("Time Labels",true)){
            String elapsed=clock(position),total=clock(duration);
            int totalW=type.width(total,5,false);
            type.draw(g,elapsed,textX,by-4,5,0xFFB3B3B3,false);
            type.draw(g,total,right-totalW,by-4,5,0xFFB3B3B3,false);
            x0=textX+type.width(elapsed,5,false)+4;x1=right-totalW-4;
        }
        barX0=x0;barX1=x1;barY=by;
        boolean seekable=!sample&&flag("Click To Seek",true);
        boolean overBar=seekable&&hoverX>=x0-2&&hoverX<=x1+2&&Math.abs(hoverY-by)<=4;
        paint.fadingPanel(g,x0,by-1,x1-x0,3,1,0x4DFFFFFF,0,255);
        int fill=Math.round((x1-x0)*progress);
        if(fill>0)paint.fadingPanel(g,x0,by-1,fill,3,1,overBar?KothHudCards.mix(tint,0xFFFFFFFF,.3f):0xFFFFFFFF,0,255);
        if(overBar){
            paint.fadingPanel(g,x0+fill-3,by-3,7,7,3,0xFFFFFFFF,0,255);
            // Where a click would jump to.
            int at=(int)Math.round(Math.clamp(hoverX,x0,x1));
            String tip=clock(Math.round(duration*Math.clamp((at-x0)/(double)Math.max(1,x1-x0),0,1)));
            int tipW=type.width(tip,5,true)+6;
            paint.fadingPanel(g,Math.clamp(at-tipW/2,0,w-tipW),by-14,tipW,9,3,0xE0101014,0,255);
            type.draw(g,tip,Math.clamp(at-tipW/2,0,w-tipW)+3,by-13,5,0xFFFFFFFF,true);
        }
    }

    /** The song title; one that does not fit glides sideways (with soft edges) after a short rest. */
    private void drawTitle(DrawContext g,KothTypography type,String title,int x,int y,int room,long now){
        int width=type.width(title,8,true);
        if(width<=room||room<20||!flag("Scrolling Title",true)){KothHudCards.ink(g,type,type.fit(title,room,8,true),x,y,8,0xFFFFFFFF,true);return;}
        int gap=24,loop=width+gap;
        double speed=20,rest=2.2,cycle=loop/speed+rest;
        double phase=((now-KothSpotifyBridge.trackChangedAt())/1e9)%cycle;
        int offset=phase<rest?0:(int)Math.round((phase-rest)*speed);
        for(int copy=0;copy<2;copy++){
            int start=x-offset+copy*loop;
            if(start>x+room||start+width<x)continue;
            type.drawShaded(g,title,start,y,8,true,column->{
                int at=start+column-x;
                float fade=Math.min(1,Math.min(at/6f,(room-at)/6f));
                return fade<=0?0:Math.round(255*fade)<<24|0xFFFFFF;
            });
        }
    }

    /** Spotify's little "now playing" bars. */
    private static void equalizer(DrawContext g,int x,int y,int tint,long now){
        double t=now/1e9;
        int color=KothHudCards.mix(tint,0xFFFFFFFF,.35f);
        for(int i=0;i<3;i++){
            double wave=Math.abs(Math.sin(t*(4.6+i*1.9)+i*1.3));
            int bar=2+(int)Math.round(5*wave);
            g.fill(x+i*3,y+7-bar,x+i*3+2,y+7,color);
        }
    }

    /** A short notice when the song changes (not for the first song after joining). */
    private void nowPlayingToast(){
        var song=KothSpotifyBridge.snapshot();
        long changed=KothSpotifyBridge.trackChangedAt();
        if(changed==toastSeen||song.duration()<=0)return;
        boolean first=toastSeen==0;
        toastSeen=changed;
        long now=System.nanoTime();
        if(first||!flag("Now Playing Toast",true)||now-lastToast<3_000_000_000L)return;
        lastToast=now;
        String artist=song.artist()==null||song.artist().isBlank()?"":"  ·  "+song.artist();
        settings.notices.add("now-playing","♪  "+song.title()+artist,true);
    }

    // ---- Lyrics card ----------------------------------------------------------------------------------------
    // Synced lyrics from KothLyrics: the line being sung fills from left to right, sung lines fade, the next ones
    // wait below, and the card glides from line to line. Pauses show breathing dots. "Spotify" style colours the
    // card with the album, like Spotify's lyrics view.
    private float lyricScroll=Float.NaN;
    private String lyricKey="";
    private long lyricFrame;
    private static final KothLyrics.Doc SAMPLE_LYRICS=new KothLyrics.Doc("sample",KothLyrics.State.FOUND,List.of(
        new KothLyrics.Line(0,"Lights on the highway, nowhere to be"),new KothLyrics.Line(2600,"Chasing the sound of the night"),
        new KothLyrics.Line(5200,"Every beat pulls me closer to you"),new KothLyrics.Line(7900,""),
        new KothLyrics.Line(10000,"Hold on, we're almost there"),new KothLyrics.Line(12600,"Sing it back one more time")),true);

    public static int lyricsLines(){return (int)Math.clamp(Math.round(number("Lyrics Lines",2)),1,5);}
    public static int lyricsHeight(){return 8+lyricsLines()*12;}
    /** Lyrics are on and the Spotify card itself is shown. */
    public static boolean lyricsAvailable(KothSettings settings){
        return flag("Lyrics",true)&&!settings.preferences.hud.get(KothHud.Widget.MEDIA).hidden;
    }
    private static KothLyrics.Doc lyricsDoc(KothSpotifyBridge.Song song){
        return KothLyrics.get(song.title(),song.artist(),song.duration(),flag("Online Lyrics",true));
    }
    private static int spotifyCard(int color){
        float[] hsb=java.awt.Color.RGBtoHSB(color>>16&255,color>>8&255,color&255,null);
        if(hsb[1]<.08f)return 0xFF2A2A2E;
        return 0xFF000000|java.awt.Color.HSBtoRGB(hsb[0],Math.clamp(hsb[1]*1.05f,.32f,.78f),.50f)&0xFFFFFF;
    }

    private void lyrics(DrawContext g,KothPaint paint,KothTypography type,int accent,int opacity,boolean selected,boolean preview){
        var song=KothSpotifyBridge.snapshot();
        boolean sample=song.duration()<=0;
        int w=KothHud.Widget.LYRICS.width,lines=lyricsLines(),h=lyricsHeight();
        String style=choice("Lyrics Style","Spotify");
        int tint=cardTint(accent);
        boolean coloured=style.equals("Spotify"),minimal=style.equals("Minimal");
        int card=spotifyCard(tint);
        if(fused){}
        else if(coloured)paint.hudPlate(g,0,0,w,h,9,Math.round(Math.max(opacity,85)*2.55f)<<24|card&0xFFFFFF,selected?accent:0x1AFFFFFF,255);
        else if(!minimal)paint.hudPlate(g,0,0,w,h,9,KothHudCards.surface(tint,opacity),selected?accent:0x16FFFFFF,255);
        else if(selected)paint.hudPlate(g,0,0,w,h,9,0x14FFFFFF,accent,255);
        int sung=coloured?0xB8FFFFFF:0x99FFFFFF,current=0xFFFFFFFF;
        int upcoming=coloured?KothHudCards.mix(card,0xFF000000,.62f):0x80FFFFFF;
        long now=System.nanoTime();
        KothLyrics.Doc doc;
        long position;
        if(sample){doc=SAMPLE_LYRICS;position=System.currentTimeMillis()%15600;}
        else{doc=lyricsDoc(song);position=song.position()+Math.round(number("Lyrics Offset",0));}
        if(doc.state()!=KothLyrics.State.FOUND||doc.lines().isEmpty()){
            String message=switch(doc.state()){
                case LOADING->"Finding lyrics";
                case INSTRUMENTAL->"♪  Instrumental";
                default->"No lyrics for this song";
            };
            int y=(h-9)/2;
            if(doc.state()==KothLyrics.State.LOADING){
                type.draw(g,message,8,y,7,sung,true);
                dots(g,paint,10+type.width(message,7,true),y+5,0xFFFFFFFF,200,now);
            }else type.draw(g,message,8,y,7,sung,true);
            return;
        }
        int count=doc.lines().size();
        int index=doc.synced()?doc.index(position):(int)Math.floor(song.progress()*Math.max(0,count-1));
        // Glide toward the current line; jumps (a seek, a new song) snap.
        float dt=lyricFrame==0?1:Math.min(.1f,(now-lyricFrame)/1e9f);
        lyricFrame=now;
        if(!doc.key().equals(lyricKey)||Float.isNaN(lyricScroll)||Math.abs(index-lyricScroll)>4||!settings.preferences.motion){lyricScroll=index;lyricKey=doc.key();}
        else lyricScroll+=(index-lyricScroll)*(1-(float)Math.exp(-dt*11));
        boolean karaoke=doc.synced()&&flag("Karaoke Fill",true);
        boolean intro=doc.synced()&&doc.lines().getFirst().start()>2500;
        int anchor=lines>=3?1:0,pitch=12,top=5,room=w-16;
        int first=(int)Math.floor(lyricScroll)-anchor-1;
        for(int i=Math.max(intro?-1:0,first);i<=Math.min(count-1,first+lines+2);i++){
            float slot=i-lyricScroll+anchor;
            float fade=Math.clamp(Math.min(slot+.5f,lines-.5f-slot)/.5f,0,1);
            int alpha=Math.round(255*fade);
            if(alpha<=4)continue;
            int y=top+Math.round(slot*pitch);
            boolean isCurrent=i==index;
            String text=i<0?"":doc.lines().get(i).text();
            if(text.isEmpty()){
                // A pause (or the intro): breathing dots while it lasts, a quiet note otherwise.
                if(isCurrent)dots(g,paint,9,y+4,0xFFFFFFFF,alpha,now);
                else type.draw(g,"♪",8,y,7,withAlpha(i<index?sung:upcoming,alpha),true);
                continue;
            }
            int size=isCurrent?8:7;
            while(size>6&&type.width(text,size,true)>room)size--;
            String shown=type.fit(text,room,size,true);
            int base=i<index?sung:i>index?upcoming:current;
            if(minimal)type.draw(g,shown,8,y+1,size,withAlpha(0x70000000,alpha),true);
            if(isCurrent&&karaoke){
                var line=doc.lines().get(i);
                long span=Math.min(doc.end(i,song.duration())-line.start(),shown.length()*95L+400);
                float fill=Math.clamp((position-line.start())/(float)Math.max(1,span),0,1);
                int edge=Math.round(type.width(shown,size,true)*fill);
                int done=withAlpha(current,alpha),todo=withAlpha(coloured?upcoming:0x8CFFFFFF,alpha);
                type.drawShaded(g,shown,8,y,size,true,column->column<=edge-3?done:column>=edge+3?todo:blend(done,todo,(column-edge+3)/6f));
            }else type.draw(g,shown,8,y,size,withAlpha(base,alpha),true);
        }
        if(!doc.synced())type.draw(g,"not synced",w-8-type.width("not synced",5,false),3,5,withAlpha(sung,160),false);
    }

    /** Three dots that breathe one after another (Spotify's pause marker). */
    private static void dots(DrawContext g,KothPaint paint,int x,int y,int color,int alpha,long now){
        for(int d=0;d<3;d++){
            double wave=.5+.5*Math.sin(now/1e9*4.2-d*.8);
            paint.fadingPanel(g,x+d*6,y,4,4,2,color,0,Math.round(alpha*(float)(.3+.7*wave)));
        }
    }

    /** Connection card: TPS and ping on top, jitter (or how long the server has been silent) below. */
    private void network(DrawContext g,KothTypography type,int w,boolean preview){
        double tps=preview?19.9:KothConnection.tps();long ping=preview?42:KothConnection.ping();double jitter=preview?3:KothConnection.jitter();
        long silence=preview?0:KothConnection.silence();
        type.draw(g,"TPS",5,4,6,0xFFB9B0C2,true);
        String tpsText=Double.isNaN(tps)?"—":String.format(Locale.ROOT,"%.1f",tps);
        KothHudCards.ink(g,type,tpsText,9+type.width("TPS",6,true),3,7,Double.isNaN(tps)?0xFFD1C8D8:tps>=19?0xFF6FD39A:tps>=15?0xFFE8C65E:0xFFF06A6A,true);
        String pingText=ping<0?"— ms":ping+" ms";
        KothHudCards.ink(g,type,pingText,w-5-type.width(pingText,7,true),3,7,ping<0?0xFFD1C8D8:ping<80?0xFF6FD39A:ping<150?0xFFE8C65E:0xFFF06A6A,true);
        g.fill(5,14,w-5,15,0x35FFFFFF);
        if(silence>1500){
            String lag=String.format(Locale.ROOT,"Server silent %.1fs",silence/1000.0);
            type.draw(g,lag,5,18,6,0xFFF06A6A,true);
        }else{
            String jitterText=jitter<0?"Jitter —":String.format(Locale.ROOT,"Jitter %d ms",Math.round(jitter));
            type.draw(g,jitterText,5,18,6,jitter<0?0xFFD1C8D8:jitter<10?0xFFD1C8D8:jitter<30?0xFFE8C65E:0xFFF06A6A,false);
        }
    }
    private double hoverX=-1,hoverY=-1;
    /** Cursor position in widget units while the chat is open, or -1. */
    public void mediaHover(double x,double y){hoverX=x;hoverY=y;}
    private boolean hovered(int cx,int cy,int r){return hoverX>=0&&Math.abs(hoverX-cx)<=r+2&&Math.abs(hoverY-cy)<=r;}
    private static void mediaButton(DrawContext g,KothPaint paint,int cx,int cy,int r,KothHudSymbols.Symbol symbol,boolean hover,int flash,int accent,boolean busy){
        if(hover)paint.fadingPanel(g,cx-r-2,cy-r-1,2*r+5,2*r+3,r+1,0x30FFFFFF,0,255);
        if(flash>0)paint.fadingPanel(g,cx-r-2,cy-r-1,2*r+5,2*r+3,r+1,accent|0xFF000000,0,Math.round(flash*.45f));
        int color=busy?0xFF8A8192:hover?0xFFFFFFFF:0xFFE4DEEA;
        KothHudSymbols.draw(g,symbol,cx-4,cy-4,9,color);
    }
    /** Media buttons in the 5px slot at (x, y): -1 previous, 0 pause, 1 play, 2 next. */
    private static void transport(DrawContext g,int x,int y,int mode,int color){
        var symbol=switch(mode){case -1->KothHudSymbols.Symbol.PREVIOUS;case 0->KothHudSymbols.Symbol.PAUSE;case 1->KothHudSymbols.Symbol.PLAY;default->KothHudSymbols.Symbol.NEXT;};
        KothHudSymbols.draw(g,symbol,x-2,y-2,9,color);
    }
    private void nearby(DrawContext g,KothTypography type,int accent,boolean preview){
        KothHudCards.ink(g,type,"NEARBY PLAYERS",5,4,6,0xFFF6F3F9,true);
        type.draw(g,"("+nearby.size()+")",8+type.width("NEARBY PLAYERS",6,true),5,5,KothHudCards.mix(0xFFB6ADB9,accent,.3f),false);
        g.fill(5,13,115,14,0x45FFFFFF);
        var client=MinecraftClient.getInstance();int row=0;
        for(var player:nearby){if(row==6)break;int y=19+12*row++;
            head(g,player,5,y,8);String name=type.fit(player.getName().getString(),70,6,true);
            KothHudCards.ink(g,type,name,17,y,6,0xFFF6F3F9,true);
            String distance=Math.round(client.player.distanceTo(player))+"m";
            type.draw(g,distance,114-type.width(distance,6,false),y,6,accent,false);
        }
    }
    private void target(DrawContext g,KothPaint paint,KothTypography type,int accent,boolean preview){
        LivingEntity entity=preview||target==null?MinecraftClient.getInstance().player:target;
        if(entity==null)return;
        if(entity instanceof PlayerEntity player)head(g,player,5,5,20);
        else {paint.fadingPanel(g,4,4,24,24,4,0x58000000,0,255);KothHudCards.Icon.COMBAT.draw(g,10,10,12,accent);}
        String name=type.fit(entity.getName().getString(),83,11,true);
        KothHudCards.ink(g,type,name,31,3,11,0xFFF7F4FB,true);
        float ratio=entity.getHealth()/Math.max(1,entity.getMaxHealth());
        long now=System.nanoTime();float dt=targetFrame==0?1:Math.min(.1f,(now-targetFrame)/1_000_000_000f);targetFrame=now;
        if(displayedTarget<0||displayedTargetId!=entity.getId()||!settings.preferences.motion)displayedTarget=ratio;
        else displayedTarget+=(ratio-displayedTarget)*(1-(float)Math.exp(-14*dt));
        displayedTargetId=entity.getId();ratio=displayedTarget;
        int color=ratio>.5f?0xFF39D442:ratio>.2f?0xFFF4C449:0xFFF05A62;
        paint.fadingPanel(g,31,22,70,5,2,0x78080D08,0,255);
        if(ratio>0)paint.hudFill(g,31,22,Math.max(1,Math.round(70*Math.clamp(ratio,0,1))),5,2,color);
    }
    private void vitals(DrawContext g,KothPaint paint,KothTypography type,boolean preview){
        var p=MinecraftClient.getInstance().player;if(p==null)return;
        int armor=p.getArmor(),food=p.getHungerManager().getFoodLevel();float health=p.getHealth(),maximum=p.getMaxHealth(),absorption=p.getAbsorptionAmount();
        bar(g,paint,type,0,0,132,9,armor/20f,0xFFC7CFD9,armor+"/20");
        bar(g,paint,type,0,13,132,9,health/Math.max(1,maximum),0xFF35D343,Math.round(health)+"/"+Math.round(maximum));
        if(absorption>0){int amount=Math.round(132*Math.clamp(absorption/Math.max(1,maximum+absorption),0,1));paint.hudFill(g,132-amount,13,Math.max(2,amount),9,4,0xFFF0C92F);
            String text=Math.round(health)+"/"+Math.round(maximum);KothHudCards.ink(g,type,text,(132-type.width(text,7,true))/2,12,7,0xFFF8F6FC,true);
        }
        bar(g,paint,type,142,13,132,9,food/20f,0xFFC08B55,food+"/20");
        bar(g,paint,type,0,27,274,7,p.experienceProgress,settings.accent(),"");
    }
    private static void bar(DrawContext g,KothPaint paint,KothTypography type,int x,int y,int w,int h,float value,int color,String label){
        paint.hudPlate(g,x,y,w,h,h/2,0xB840353A,0,255);
        int amount=Math.round(w*Math.clamp(value,0,1));if(amount>0)paint.hudFill(g,x,y,Math.max(2,amount),h,h/2,color);
        if(!label.isEmpty())KothHudCards.ink(g,type,label,x+(w-type.width(label,7,true))/2,y-1,7,0xFFF8F6FC,true);
    }
    private void graph(DrawContext g,float[] values,boolean preview,int x,int y,int w,int h,float maximum,int color){
        graphs.draw(g,maximum==100?1:0,values,cursor,preview,x,y,w,h,maximum,color,sampledAt,settings.preferences.motion);
    }

    public static void head(DrawContext g,PlayerEntity player,int x,int y,int size){
        var c=MinecraftClient.getInstance();var entry=c.getNetworkHandler()==null?null:c.getNetworkHandler().getPlayerListEntry(player.getUuid());
        var skin=entry==null?DefaultSkinHelper.getSkinTextures(player.getUuid()):entry.getSkinTextures();PlayerSkinDrawer.draw(g,skin,x,y,size);
    }
    private long volumeShownAt;
    /** Scrolling over the Spotify card's buttons changes Spotify's own volume (Windows mixer) when Scroll Volume is on. */
    public boolean mediaScroll(double x,double y,double amount){
        if(amount==0||!flag("Scroll Volume",true)||Math.abs(y-ctrlY)>9||x<prevX-10||x>nextX+10)return false;
        KothSpotifyVolume.refresh();
        KothSpotifyVolume.adjust(amount>0?.05f:-.05f);
        volumeShownAt=System.nanoTime();
        return true;
    }

    /** A click on the Spotify card (widget units): the buttons, or the progress bar to jump in the song. */
    public boolean mediaClick(double x,double y){
        if(Math.abs(y-ctrlY)<=8){
            if(Math.abs(x-prevX)<=8){KothSpotifyBridge.control(KothSpotifyBridge.Control.PREVIOUS);return true;}
            if(Math.abs(x-playX)<=9){KothSpotifyBridge.control(KothSpotifyBridge.Control.TOGGLE);return true;}
            if(Math.abs(x-nextX)<=8){KothSpotifyBridge.control(KothSpotifyBridge.Control.NEXT);return true;}
        }
        if(barX0>=0&&barX1>barX0&&flag("Click To Seek",true)&&Math.abs(y-barY)<=4&&x>=barX0-2&&x<=barX1+2){
            var song=KothSpotifyBridge.snapshot();
            if(song.duration()<=0)return true;
            double at=Math.clamp((x-barX0)/(barX1-barX0),0,1);
            KothSpotifyBridge.seek(Math.round(song.duration()*at)).thenAccept(accepted->{
                if(!accepted)MinecraftClient.getInstance().execute(()->settings.notices.add("spotify-seek","Spotify didn't accept the jump",false));
            });
            return true;
        }
        return false;
    }
    public void closePreview(){graphs.close();}
    public void close(){graphs.close();KothSpotifyBridge.close();KothGpuTelemetry.request(false);}
}
