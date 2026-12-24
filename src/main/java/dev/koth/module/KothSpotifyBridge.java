package dev.koth.module;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;
import dev.koth.visuals.hud.music.media.SpotifySession;

import java.lang.reflect.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;

/** Reuses KOTH's existing Spotify SMTC detector, track interpolation and cover service. */
public final class KothSpotifyBridge {
    public record Song(String title,String artist,long position,long duration,boolean playing,Identifier cover) {
        public float progress(){return duration<=0?0:Math.clamp(position/(float)duration,0,1);}
    }
    private static Class<?> source,detector;
    private static Field track,coverQueue,identifier,process,currentCoverKey;
    private static Method start,stop,coverUpload;
    private static Method title,artist,duration,playing,elapsed,coverKey,coverWidth,coverHeight,coverPixels,setIdentifier;
    private static final Identifier OWN_COVER=Identifier.of("kothclient","hud/music_cover");
    private static boolean ownedCover;
    private static volatile boolean initialized,requested,startedHere,failed,session;
    private static volatile long observed;
    private static long nextRestart;
    private static Song snapshot=new Song("Spotify","No active session",0,0,false,null);
    private static final ExecutorService WORKER=Executors.newSingleThreadExecutor(r->{var t=new Thread(r,"KOTH media bridge");t.setDaemon(true);return t;});
    private KothSpotifyBridge(){}
    private static void init() throws ReflectiveOperationException {
        if(initialized)return;
        // Original name on purpose: relocation renames it in the release jar; runClient keeps it.
        source=Class.forName("dev.koth.engine.categories.visuals.SpotifyHUD");
        detector=Class.forName(source.getName()+"$SpotifyDetector");
        track=field(source,"track");coverQueue=field(source,"ATOMIC_REFERENCE");identifier=field(source,"identifier");process=field(detector,"start");
        start=method(detector,"updateSpotifyDetect");stop=method(detector,"updateStart");
        Class<?> song=Class.forName(source.getName()+"$Track"),cover=Class.forName(source.getName()+"$Cover");
        title=method(song,"title");artist=method(song,"artist");duration=method(song,"durationSec");playing=method(song,"playing");elapsed=method(song,"getMin",long.class);
        coverUpload=method(source,"handleIdentifierTexture",cover);
        currentCoverKey=field(source,"CURRENT_COVER_KEY");coverKey=method(cover,"key");coverWidth=method(cover,"w");coverHeight=method(cover,"h");coverPixels=method(cover,"px");setIdentifier=method(source,"handleIdentifier",Identifier.class);
        initialized=true;
    }
    /** The detector looked at Windows' media controls just now; {@code live} when a player is there. */
    public static void observe(boolean live){observed=System.nanoTime();session=live;}
    public static void request(boolean enabled){
        if(requested==enabled)return;requested=enabled;
        if(enabled)warmCommander();
        WORKER.execute(()->{try{init();if(enabled){
            var current=(Thread)process.get(null);startedHere=current==null||!current.isAlive();start.invoke(null);
        }else if(startedHere&&!KothRuntimeModules.mediaServiceEnabled()){stop.invoke(null);startedHere=false;session=false;}
        }catch(ReflectiveOperationException|RuntimeException error){warn(error);}});
    }
    public static Song snapshot(){return snapshot;}
    public static void tick(){
        if(!initialized||failed)return;
        if(!requested){snapshot=new Song("Spotify","No active session",0,0,false,null);return;}
        try{
            long now=System.nanoTime();
            var current=(Thread)process.get(null);
            if((current==null||!current.isAlive()||observed!=0&&now-observed>8_000_000_000L)&&now>=nextRestart){
                nextRestart=now+5_000_000_000L;
                WORKER.execute(()->{try{if(requested){if(startedHere)stop.invoke(null);start.invoke(null);}}catch(ReflectiveOperationException error){warn(error);}});
            }
            var queue=(AtomicReference<?>)coverQueue.get(null);Object cover=queue.getAndSet(null);if(cover!=null)uploadCover(cover);
            Object value=track.get(null);String name=(String)title.invoke(value);
            boolean live=session && !name.equals("No song yet");
            Identifier art=null;String by=null;
            if(live){by=(String)artist.invoke(value);art=(Identifier)identifier.get(null);if(art==null)art=lookedUpCover(name,by);}
            long position=live?(long)elapsed.invoke(value,System.currentTimeMillis()):0;
            boolean isPlaying=live&&(boolean)playing.invoke(value);
            if(live){
                askRepeat(now);
                // A seek shows at once; the detector's own position takes over once it has caught up.
                long since=now-seekAt;
                if(seekAt!=0&&since<3_000_000_000L){
                    long expected=seekTarget+(isPlaying?since/1_000_000L:0);
                    if(Math.abs(position-expected)>1500)position=expected;else seekAt=0;
                }else seekAt=0;
                String key=name+""+by;
                if(!key.equals(trackKey)){trackKey=key;trackChangedAt=now;}
            }
            snapshot=live?new Song(name,by,position,((int)duration.invoke(value))*1000L,isPlaying,art)
                :new Song("Spotify","No active session",0,0,false,null);
        }catch(ReflectiveOperationException|RuntimeException error){warn(error);}
    }
    private static void uploadCover(Object cover)throws ReflectiveOperationException{
        String key=(String)coverKey.invoke(cover);
        if(!key.equals(((AtomicReference<?>)currentCoverKey.get(null)).get()))return;
        int w=(int)coverWidth.invoke(cover),h=(int)coverHeight.invoke(cover);int[] pixels=(int[])coverPixels.invoke(cover);
        if(w<1||h<1||(long)w*h>4_194_304||pixels.length!=(long)w*h)return;
        var image=new NativeImage(w,h,false);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++)image.setColorArgb(x,y,pixels[y*w+x]);
        ownCoverAccent=dev.koth.config.KothAdaptiveAccent.dominant(pixels,w,h);
        var textures=MinecraftClient.getInstance().getTextureManager();if(ownedCover)textures.destroyTexture(OWN_COVER);
        textures.registerTexture(OWN_COVER,new KothUiTexture(()->"KOTH Spotify artwork",image));ownedCover=true;
        setIdentifier.invoke(null,key.equals(((AtomicReference<?>)currentCoverKey.get(null)).get())?OWN_COVER:null);
    }
    // ---- Album art fallback ---------------------------------------------------------------------------------
    // When the runtime has no artwork for the current song, look it up on iTunes (title + artist only), download
    // the 300x300 cover once per song and show it. Lookups run on their own thread; the upload happens on tick.
    private static final Identifier LOOKUP_COVER=Identifier.of("kothclient","hud/music_cover_lookup");
    private static final ExecutorService ART=Executors.newSingleThreadExecutor(r->{var t=new Thread(r,"KOTH album art");t.setDaemon(true);return t;});
    private static final java.util.Map<String,Object> ART_MISSES=new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile String artRequested;
    private static volatile String artReadyKey; private static volatile NativeImage artReady;
    private static volatile int artReadyAccent, lookupCoverAccent, ownCoverAccent;
    /** Accent colour of the album art on show (Adaptive accent), or 0 without one. */
    public static int coverAccent(){var cover=snapshot.cover();if(cover==null)return 0;if(cover.equals(OWN_COVER))return ownCoverAccent;if(cover.equals(LOOKUP_COVER))return lookupCoverAccent;return 0;}
    private static String artShownKey; private static boolean lookupOwned;
    private static Identifier lookedUpCover(String title,String by){
        String key=title+"\u001f"+by;
        if(artReadyKey!=null){
            var image=artReady;String ready=artReadyKey;artReady=null;artReadyKey=null;
            if(image!=null){var textures=MinecraftClient.getInstance().getTextureManager();if(lookupOwned)textures.destroyTexture(LOOKUP_COVER);
                textures.registerTexture(LOOKUP_COVER,new KothUiTexture(()->"KOTH Spotify artwork lookup",image));lookupOwned=true;artShownKey=ready;lookupCoverAccent=artReadyAccent;}
        }
        if(key.equals(artShownKey))return LOOKUP_COVER;
        if(!key.equals(artRequested)&&!ART_MISSES.containsKey(key)){artRequested=key;ART.execute(()->fetchArt(key,title,by));}
        return null;
    }
    /** Only the album art thread uses it. */
    private static final SpotifySession COVERS=new SpotifySession();
    /**
     * The cover the Spotify app itself publishes to Windows' media controls (the same thumbnail Windows shows in its
     * volume flyout), or null; "changed" when Spotify already moved to another song.
     */
    private static java.awt.image.BufferedImage spotifyArt(String title)throws Exception{
        if(!System.getProperty("os.name","").toLowerCase(java.util.Locale.ROOT).contains("win"))return null;
        var cover=COVERS.cover();
        if(cover==null)return null;
        if(!cover.title().strip().equalsIgnoreCase(title.strip()))throw new IllegalStateException("changed");
        return javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(cover.image()));
    }
    private static void fetchArt(String key,String title,String by){
        try{
            // 1. The Spotify app's own cover.
            java.awt.image.BufferedImage own=null;
            // Right after a track change Spotify may publish the cover a moment later (the last song's until then), so
            // wait a little and try twice.
            for(int attempt=0;attempt<2&&own==null;attempt++){
                Thread.sleep(attempt>0?1500:1000);
                try{own=spotifyArt(title);}
                catch(IllegalStateException changed){return;}   // the song changed meanwhile: the next tick asks again
                catch(Exception error){org.slf4j.LoggerFactory.getLogger("KOTH").debug("Spotify cover unavailable",error);}
            }
            if(own!=null){publishArt(key,own);return;}
            // 2. Fallback for players that publish no cover: look the song up on iTunes.
            var http=java.net.http.HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(5)).followRedirects(java.net.http.HttpClient.Redirect.NORMAL).build();
            String term=java.net.URLEncoder.encode(title+" "+by,java.nio.charset.StandardCharsets.UTF_8);
            var search=http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create("https://itunes.apple.com/search?media=music&entity=song&limit=8&term="+term))
                .timeout(java.time.Duration.ofSeconds(6)).build(),java.net.http.HttpResponse.BodyHandlers.ofString());
            var results=com.google.gson.JsonParser.parseString(search.body()).getAsJsonObject().getAsJsonArray("results");
            if(results==null||results.isEmpty()){ART_MISSES.put(key,Boolean.TRUE);return;}
            // Prefer the exact song (same title, same artist) over remixes and covers; else the first result.
            com.google.gson.JsonObject best=null;int bestScore=-1;
            String wantTitle=title.toLowerCase(java.util.Locale.ROOT).strip(),wantArtist=by.toLowerCase(java.util.Locale.ROOT);
            for(var element:results){var r=element.getAsJsonObject();if(!r.has("artworkUrl100"))continue;
                String t=r.has("trackName")?r.get("trackName").getAsString().toLowerCase(java.util.Locale.ROOT).strip():"";
                String a=r.has("artistName")?r.get("artistName").getAsString().toLowerCase(java.util.Locale.ROOT):"";
                int score=(t.equals(wantTitle)?4:t.startsWith(wantTitle)?2:0)+(!a.isEmpty()&&(wantArtist.contains(a)||a.contains(wantArtist))?3:0);
                if(score>bestScore){bestScore=score;best=r;}}
            if(best==null){ART_MISSES.put(key,Boolean.TRUE);return;}
            String url=best.get("artworkUrl100").getAsString().replace("100x100bb","300x300bb");
            var bytes=http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(url)).timeout(java.time.Duration.ofSeconds(8)).build(),
                java.net.http.HttpResponse.BodyHandlers.ofByteArray()).body();
            var picture=javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes));
            if(picture==null){ART_MISSES.put(key,Boolean.TRUE);return;}
            publishArt(key,picture);
        }catch(Exception error){ART_MISSES.put(key,Boolean.TRUE);org.slf4j.LoggerFactory.getLogger("KOTH").debug("Album art lookup failed",error);}
        finally{if(key.equals(artRequested)&&artReadyKey==null)artRequested=null;}
    }
    private static void publishArt(String key,java.awt.image.BufferedImage picture){
        int w=Math.min(picture.getWidth(),512),h=Math.min(picture.getHeight(),512);
        var image=new NativeImage(w,h,false);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++)image.setColorArgb(x,y,0xFF000000|picture.getRGB(x*picture.getWidth()/w,y*picture.getHeight()/h));
        int accent=dev.koth.config.KothAdaptiveAccent.dominant(picture.getRGB(0,0,picture.getWidth(),picture.getHeight(),null,0,picture.getWidth()),picture.getWidth(),picture.getHeight());
        if(key.equals(artRequested)){var old=artReady;artReadyAccent=accent;artReady=image;artReadyKey=key;if(old!=null)old.close();}else image.close();
    }
    public enum Control{PREVIOUS,TOGGLE,NEXT,PAUSE,PLAY,REPEAT}
    // ---- Track changes and seeking ----------------------------------------------------------------------------
    private static volatile String trackKey;
    private static volatile long trackChangedAt,seekAt,seekTarget;
    /** When the playing song last changed (System.nanoTime), 0 before the first song. */
    public static long trackChangedAt(){return trackChangedAt;}
    /**
     * Jumps the playing song to {@code millis}. The HUD shows the new position at once; it springs back if Spotify
     * refuses the jump. Completes with whether Spotify accepted it.
     */
    public static CompletableFuture<Boolean> seek(long millis){
        long target=Math.max(0,millis);
        seekTarget=target;seekAt=System.nanoTime();
        var result=new CompletableFuture<Boolean>();
        CONTROL.execute(()->{
            boolean accepted=false;
            try{accepted=COMMANDS.seek(target);}
            catch(java.io.IOException error){org.slf4j.LoggerFactory.getLogger("KOTH").warn("Media seek failed",error);}
            result.complete(accepted);
        });
        result.completeOnTimeout(false,6,TimeUnit.SECONDS);
        result.thenAccept(accepted->{if(!accepted)seekAt=0;});
        return result;
    }
    // ---- Media controls -------------------------------------------------------------------------------------
    // The buttons call Windows' media controls directly, on their own thread. The connection is made as soon as a
    // Spotify HUD is enabled, so even the first click is fast.
    private static final ExecutorService CONTROL=Executors.newSingleThreadExecutor(r->{var t=new Thread(r,"KOTH media controls");t.setDaemon(true);return t;});
    /** Only the media controls thread uses it. */
    private static final SpotifySession COMMANDS=new SpotifySession();
    /** Kept for the HUD: commands are never refused now, so the buttons are never greyed out. */
    public static boolean controlBusy(){return false;}
    /** Play state shown right after a click, until the detector catches up. */
    private static volatile long toggledAt; private static volatile boolean toggledPlaying;
    /** Last button pressed and when, for the HUD's press flash. */
    private static volatile Control lastControl; private static volatile long lastControlAt;
    public static Control lastControl(){return lastControl;}
    public static long lastControlAt(){return lastControlAt;}
    public static boolean playing(boolean detected){return System.nanoTime()-toggledAt<2_500_000_000L?toggledPlaying:detected;}
    public static void control(Control action){controlAsync(action);}
    public static CompletableFuture<Boolean> controlAsync(Control action){
        var result=new CompletableFuture<Boolean>();
        lastControl=action;lastControlAt=System.nanoTime();
        if(action==Control.TOGGLE){toggledPlaying=!playing(snapshot.playing());toggledAt=System.nanoTime();}
        else if(action==Control.PAUSE||action==Control.PLAY){toggledPlaying=action==Control.PLAY;toggledAt=System.nanoTime();}
        CONTROL.execute(()->{
            boolean accepted=false;
            try{
                if(action==Control.REPEAT){
                    int mode=COMMANDS.nextRepeatMode();
                    if(mode>=0){repeatMode=mode;accepted=true;}
                }else accepted=COMMANDS.press(switch(action){
                    case PREVIOUS->SpotifySession.Button.PREVIOUS;
                    case NEXT->SpotifySession.Button.NEXT;
                    case PAUSE->SpotifySession.Button.PAUSE;
                    case PLAY->SpotifySession.Button.PLAY;
                    default->SpotifySession.Button.TOGGLE;
                });
            }catch(java.io.IOException error){org.slf4j.LoggerFactory.getLogger("KOTH").warn("Media command failed",error);}
            result.complete(accepted);
        });
        // A command Windows never answers must not stay pending forever.
        result.completeOnTimeout(false,6,TimeUnit.SECONDS);
        return result;
    }
    /** Spotify's repeat mode: 0 off, 1 this song, 2 the whole list, or -1 while unknown. */
    public static int repeatMode(){return repeatMode;}
    private static volatile int repeatMode=-1; private static long repeatAskedAt;
    /** Asks for the repeat mode now and then: it can also be changed in Spotify itself. */
    private static void askRepeat(long now){
        if(now-repeatAskedAt<4_000_000_000L)return;repeatAskedAt=now;
        CONTROL.execute(()->{try{int mode=COMMANDS.repeatMode();if(mode>=0)repeatMode=mode;}
            catch(java.io.IOException error){org.slf4j.LoggerFactory.getLogger("KOTH").debug("Repeat mode unknown",error);}});
    }
    /** Connects to the media controls ahead of the first click. */
    private static void warmCommander(){CONTROL.execute(()->{try{COMMANDS.open();}catch(java.io.IOException error){org.slf4j.LoggerFactory.getLogger("KOTH").debug("Media controls not started",error);}});}
    public static void close(){request(false);CONTROL.execute(COMMANDS::close);ART.execute(COVERS::close);if(ownedCover){MinecraftClient.getInstance().getTextureManager().destroyTexture(OWN_COVER);ownedCover=false;}if(lookupOwned){MinecraftClient.getInstance().getTextureManager().destroyTexture(LOOKUP_COVER);lookupOwned=false;artShownKey=null;}}
    private static Field field(Class<?> owner,String name)throws ReflectiveOperationException{var f=owner.getDeclaredField(name);f.setAccessible(true);return f;}
    private static Method method(Class<?> owner,String name,Class<?>... parameters)throws ReflectiveOperationException{var m=owner.getDeclaredMethod(name,parameters);m.setAccessible(true);return m;}
    private static void warn(Throwable error){if(!failed)org.slf4j.LoggerFactory.getLogger("KOTH").warn("Existing Spotify bridge unavailable",error);failed=true;}
}
