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
    public static void observe(String line){observed=System.nanoTime();session=line!=null&&line.startsWith("T\u001f");}
    public static void request(boolean enabled){
        if(requested==enabled)return;requested=enabled;
        if(enabled)warmCommander();
        WORKER.execute(()->{try{init();if(enabled){
            var current=(Process)process.get(null);startedHere=current==null||!current.isAlive();start.invoke(null);
        }else if(startedHere&&!KothRuntimeModules.mediaServiceEnabled()){stop.invoke(null);startedHere=false;session=false;}
        }catch(ReflectiveOperationException|RuntimeException error){warn(error);}});
    }
    public static Song snapshot(){return snapshot;}
    public static void tick(){
        if(!initialized||failed)return;
        if(!requested){snapshot=new Song("Spotify","No active session",0,0,false,null);return;}
        try{
            long now=System.nanoTime();
            var current=(Process)process.get(null);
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
    /**
     * Reads the cover the Spotify app itself publishes to Windows' media controls (the same thumbnail Windows
     * shows in its volume flyout). Prints the title and the image as base64; Java checks the title still matches.
     */
    private static final String SPOTIFY_ART_SCRIPT=String.join(System.lineSeparator(),
        "$ErrorActionPreference = 'SilentlyContinue'",
        "Add-Type -AssemblyName System.Runtime.WindowsRuntime",
        "$asTaskGeneric = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]",
        "function Await($op, $type) { $t = $asTaskGeneric.MakeGenericMethod($type).Invoke($null, @($op)); $t.Wait(-1) | Out-Null; $t.Result }",
        "$null = [Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType=WindowsRuntime]",
        "$mgrType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType=WindowsRuntime]",
        "$mgr = Await ($mgrType::RequestAsync()) $mgrType",
        "$s = $mgr.GetSessions() | Where-Object { $_.SourceAppUserModelId -like '*Spotify*' } | Select-Object -First 1",
        "if (-not $s) { $s = $mgr.GetCurrentSession() }",
        "if ($s) {",
        "  $m = Await ($s.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])",
        "  if ($m.Thumbnail) {",
        "    $st = Await ($m.Thumbnail.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])",
        "    $read = [System.IO.WindowsRuntimeStreamExtensions].GetMethod('AsStreamForRead', [type[]]@([Windows.Storage.Streams.IInputStream, Windows.Storage.Streams, ContentType=WindowsRuntime]))",
        "    $io = $read.Invoke($null, @($st)); $ms = New-Object System.IO.MemoryStream; $io.CopyTo($ms)",
        "    [Console]::Out.Write('A' + [char]31 + $m.Title + [char]31 + [Convert]::ToBase64String($ms.ToArray()))",
        "  }",
        "}");
    /** The cover from the Spotify app, or null; "changed" when Spotify already moved to another song. */
    private static java.awt.image.BufferedImage spotifyArt(String title)throws Exception{
        if(!System.getProperty("os.name","").toLowerCase(java.util.Locale.ROOT).contains("win"))return null;
        Process child=new ProcessBuilder("powershell","-NoProfile","-NonInteractive","-WindowStyle","Hidden","-Command",SPOTIFY_ART_SCRIPT).redirectErrorStream(true).start();
        byte[] out;
        try{
            if(!child.waitFor(10,TimeUnit.SECONDS)){child.destroyForcibly();return null;}
            out=child.getInputStream().readAllBytes();
        }finally{if(child.isAlive())child.destroyForcibly();}
        String text=new String(out,java.nio.charset.StandardCharsets.UTF_8).trim();
        int start=text.lastIndexOf("A\u001f");if(start<0)return null;
        String[] parts=text.substring(start).split("\u001f",3);if(parts.length<3||parts[2].isBlank())return null;
        if(!parts[1].strip().equalsIgnoreCase(title.strip()))throw new IllegalStateException("changed");
        return javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(java.util.Base64.getDecoder().decode(parts[2].strip())));
    }
    private static void fetchArt(String key,String title,String by){
        try{
            // 1. The Spotify app's own cover.
            java.awt.image.BufferedImage own=null;
            // Right after a track change Spotify may publish the cover a moment later, so try twice.
            for(int attempt=0;attempt<2&&own==null;attempt++){
                if(attempt>0)Thread.sleep(1500);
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
    public enum Control{PREVIOUS,TOGGLE,NEXT,PAUSE,PLAY}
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
            try{
                if(!commanderReady())startCommander();
                pending.add(result);
                commandInput.write("seek "+target+System.lineSeparator());commandInput.flush();
            }catch(Exception error){
                pending.remove(result);result.complete(false);stopCommander();
                org.slf4j.LoggerFactory.getLogger("KOTH").warn("Media seek failed",error);
            }
        });
        result.completeOnTimeout(false,6,TimeUnit.SECONDS);
        result.thenAccept(accepted->{if(!accepted)seekAt=0;});
        return result;
    }
    // ---- Media controls -------------------------------------------------------------------------------------
    // One PowerShell stays open with the media manager already loaded and reads one command per line, so a
    // click reaches Spotify in a few milliseconds instead of waiting 1-2 s for a new PowerShell every time.
    // It is started as soon as a Spotify HUD is enabled, so even the first click is fast.
    private static final ExecutorService CONTROL=Executors.newSingleThreadExecutor(r->{var t=new Thread(r,"KOTH media controls");t.setDaemon(true);return t;});
    private static volatile Process commandProcess;
    private static java.io.Writer commandInput;
    private static final java.util.concurrent.ConcurrentLinkedQueue<CompletableFuture<Boolean>> pending=new java.util.concurrent.ConcurrentLinkedQueue<>();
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
        String command=switch(action){case PREVIOUS->"prev";case TOGGLE->"toggle";case NEXT->"next";case PAUSE->"pause";case PLAY->"play";};
        CONTROL.execute(()->{
            try{
                if(!commanderReady())startCommander();
                pending.add(result);
                commandInput.write(command+System.lineSeparator());commandInput.flush();
            }catch(Exception error){
                pending.remove(result);result.complete(false);stopCommander();
                org.slf4j.LoggerFactory.getLogger("KOTH").warn("Media command failed",error);
            }
        });
        // A command Windows never answers must not stay pending forever.
        result.completeOnTimeout(false,6,TimeUnit.SECONDS);
        return result;
    }
    /** Starts the media command process ahead of the first click. */
    private static void warmCommander(){CONTROL.execute(()->{try{if(!commanderReady())startCommander();}catch(Exception error){org.slf4j.LoggerFactory.getLogger("KOTH").debug("Media controls not started",error);}});}
    private static boolean commanderReady(){var child=commandProcess;return child!=null&&child.isAlive()&&commandInput!=null;}
    /** Runs on the CONTROL thread only. */
    private static void startCommander()throws Exception{
        stopCommander();
        init();String script=(String)field(detector,"ERROR_ACTION_PREFERENCE").get(null);
        String setup=script.substring(0,script.indexOf("$sep ="));
        String loop=String.join(System.lineSeparator(),
            "while ($null -ne ($line = [Console]::In.ReadLine())) {",
            "  $ok = $false",
            "  try {",
            "    $s = $mgr.GetSessions() | Where-Object { $_.SourceAppUserModelId -like '*Spotify*' } | Select-Object -First 1",
            "    if (-not $s) { $s = $mgr.GetCurrentSession() }",
            "    if ($s) {",
            "      $cmd = $line.Trim()",
            "      if ($cmd.StartsWith('seek ')) { $op = $s.TryChangePlaybackPositionAsync([long]$cmd.Substring(5) * 10000) }",
            "      else { $op = switch ($cmd) { 'prev' { $s.TrySkipPreviousAsync() } 'toggle' { $s.TryTogglePlayPauseAsync() } 'next' { $s.TrySkipNextAsync() } 'pause' { $s.TryPauseAsync() } 'play' { $s.TryPlayAsync() } } }",
            "      if ($op) { $ok = Await $op ([bool]) }",
            "    }",
            "  } catch { $ok = $false }",
            "  [Console]::Out.WriteLine('R' + [string]$ok)",
            "  [Console]::Out.Flush()",
            "}","");
        // The script runs from a file so stdin carries only the commands.
        var file=java.nio.file.Files.createTempFile("koth_media",".ps1");file.toFile().deleteOnExit();
        java.nio.file.Files.writeString(file,setup+loop,java.nio.charset.StandardCharsets.UTF_8);
        Process child=new ProcessBuilder("powershell","-NoProfile","-NonInteractive","-ExecutionPolicy","Bypass","-WindowStyle","Hidden","-File",file.toString()).redirectErrorStream(true).start();
        commandProcess=child;
        commandInput=new java.io.OutputStreamWriter(child.getOutputStream(),java.nio.charset.StandardCharsets.US_ASCII);
        var reader=new Thread(()->readAnswers(child),"KOTH media answers");reader.setDaemon(true);reader.start();
    }
    private static void readAnswers(Process child){
        try(var in=new java.io.BufferedReader(new java.io.InputStreamReader(child.getInputStream(),java.nio.charset.StandardCharsets.UTF_8))){
            for(String line;(line=in.readLine())!=null;){
                if(!line.startsWith("R"))continue;
                var next=pending.poll();if(next!=null)next.complete(line.equalsIgnoreCase("RTrue"));
            }
        }catch(java.io.IOException ignored){}
        finally{if(commandProcess==child){for(CompletableFuture<Boolean> left;(left=pending.poll())!=null;)left.complete(false);}}
    }
    private static void stopCommander(){
        var child=commandProcess;commandProcess=null;
        try{if(commandInput!=null)commandInput.close();}catch(java.io.IOException ignored){}
        commandInput=null;
        if(child!=null)child.destroyForcibly();
        for(CompletableFuture<Boolean> left;(left=pending.poll())!=null;)left.complete(false);
    }
    public static void close(){request(false);CONTROL.execute(KothSpotifyBridge::stopCommander);if(ownedCover){MinecraftClient.getInstance().getTextureManager().destroyTexture(OWN_COVER);ownedCover=false;}if(lookupOwned){MinecraftClient.getInstance().getTextureManager().destroyTexture(LOOKUP_COVER);lookupOwned=false;artShownKey=null;}}
    private static Field field(Class<?> owner,String name)throws ReflectiveOperationException{var f=owner.getDeclaredField(name);f.setAccessible(true);return f;}
    private static Method method(Class<?> owner,String name,Class<?>... parameters)throws ReflectiveOperationException{var m=owner.getDeclaredMethod(name,parameters);m.setAccessible(true);return m;}
    private static void warn(Throwable error){if(!failed)org.slf4j.LoggerFactory.getLogger("KOTH").warn("Existing Spotify bridge unavailable",error);failed=true;}
}
