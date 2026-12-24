package dev.koth.visuals.hud.music.media;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import dev.koth.visuals.annotations.Nullable;

public final class MediaManager {
   private static final long LINGER = 4000000000L;
   private static final MediaManager INSTANCE = new MediaManager();
   private final boolean supported = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
   private final ConcurrentLinkedQueue<MediaCommand> commands = new ConcurrentLinkedQueue<>();
   private final ConcurrentLinkedQueue<MediaCommand> audioCommands = new ConcurrentLinkedQueue<>();
   private final Object wake = new Object();
   @Nullable
   private volatile NowPlaying state;
   @Nullable
   private volatile MediaManager.ArtData artwork;
   private volatile MediaManager.ArtState health = MediaManager.ArtState.IDLE;
   private volatile boolean spotifyOnly = true;
   private volatile long wantedUntil;
   private volatile long meterWantedUntil;
   private volatile float volume = -1.0F;
   private volatile boolean muted;
   private volatile float peak;
   @Nullable
   private volatile String lastError;
   @Nullable
   private Consumer<String> log;
   private volatile Thread mediaThread;
   private volatile Thread audioThread;
   private volatile long retryWorkersAt;

   private MediaManager() {
   }

   public static MediaManager get() {
      return INSTANCE;
   }

   public boolean supported() {
      return this.supported;
   }

   public MediaManager.ArtState health() {
      return this.supported ? this.health : MediaManager.ArtState.UNSUPPORTED;
   }

   public void logTo(Consumer<String> log) {
      this.log = log;
   }

   public void spotifyOnly(boolean enabled) {
      this.spotifyOnly = enabled;
   }

   public void keepAlive(boolean meter) {
      if (this.supported) {
         long now = System.nanoTime();
         boolean expired = now > this.wantedUntil;
         this.wantedUntil = now + 4000000000L;
         if (meter) {
            this.meterWantedUntil = now + 4000000000L;
         }

         if (this.mediaThread != null && this.mediaThread.isAlive() && this.audioThread != null && this.audioThread.isAlive()) {
            if (expired) {
               synchronized (this.wake) {
                  this.wake.notifyAll();
               }
            }
         } else if (now >= this.retryWorkersAt) {
            this.startThreads();
         }
      }
   }

   @Nullable
   public NowPlaying state() {
      return this.state;
   }

   @Nullable
   public MediaManager.ArtData artwork() {
      return this.artwork;
   }

   public float volume() {
      return this.volume;
   }

   public boolean muted() {
      return this.muted;
   }

   public float peak() {
      return this.peak;
   }

   @Nullable
   public String lastError() {
      return this.lastError;
   }

   public void send(MediaCommand mediaCommand) {
      if (this.supported) {
         if (!(mediaCommand instanceof MediaCommand.SetVolume) && !(mediaCommand instanceof MediaCommand.SetMuted)) {
            this.commands.add(mediaCommand);
         } else {
            this.audioCommands.add(mediaCommand);
         }

         synchronized (this.wake) {
            this.wake.notifyAll();
         }
      }
   }

   private synchronized void startThreads() {
      if (this.mediaThread == null || !this.mediaThread.isAlive()) {
         this.mediaThread = new Thread(this::runMedia, "KOTH Media");
         this.mediaThread.setDaemon(true);
         this.mediaThread.setUncaughtExceptionHandler((thread, error) -> this.workerFailed("media startup", error));
         this.mediaThread.start();
      }

      if (this.audioThread == null || !this.audioThread.isAlive()) {
         this.audioThread = new Thread(this::runAudio, "KOTH Audio");
         this.audioThread.setDaemon(true);
         this.audioThread.setUncaughtExceptionHandler((thread, error) -> this.workerFailed("audio startup", error));
         this.audioThread.start();
      }
   }

   private void workerFailed(String text, Throwable error) {
      this.retryWorkersAt = System.nanoTime() + 5000000000L;
      if (text.startsWith("media")) {
         this.health = MediaManager.ArtState.FAILED;
      }

      this.fail(text, error);
   }

   private boolean wanted() {
      return System.nanoTime() < this.wantedUntil;
   }

   private void pause(long timeout) {
      synchronized (this.wake) {
         try {
            if (this.commands.isEmpty() || !this.wanted()) {
               this.wake.wait(this.wanted() ? timeout : 1000L);
            }
         } catch (InterruptedException interruptedException) {
            Thread.currentThread().interrupt();
         }
      }
   }

   private void runMedia() {
      MediaSession mediaSession = new MediaSession();
      long nextPoll = 0L;
      long retryAt = 0L;

      while (!Thread.currentThread().isInterrupted()) {
         if (!this.wanted()) {
            this.state = null;
            if (mediaSession.open()) {
               mediaSession.close();
            }

            this.pause(1000L);
         } else {
            long now = System.nanoTime();

            try {
               if (!mediaSession.open()) {
                  if (now < retryAt) {
                     this.pause(250L);
                     continue;
                  }

                  mediaSession.start();
                  this.health = MediaManager.ArtState.READY;
               }

               boolean sent;
               MediaCommand command;
               for (sent = false; (command = this.commands.poll()) != null; sent = true) {
                  mediaSession.send(command);
               }

               if (sent) {
                  nextPoll = now + 1500000000L;
               }

               NowPlaying nowPlaying = mediaSession.poll(this.spotifyOnly, sent);
               byte[] art = mediaSession.art;
               if (art != null && nowPlaying != null) {
                  mediaSession.art = null;
                  this.artwork = new MediaManager.ArtData(nowPlaying.track(), art);
               }

               this.state = nowPlaying;
               this.lastError = null;
               this.pause(now < nextPoll ? 30L : (nowPlaying == null ? 500L : 50L));
            } catch (Throwable error) {
               this.fail("media", error);
               this.state = null;
               mediaSession.close();
               this.health = MediaManager.ArtState.FAILED;
               retryAt = System.nanoTime() + 5000000000L;
               this.pause(1000L);
            }
         }
      }
   }

   private void runAudio() {
      AudioSessions audioSessions = new AudioSessions();
      long nextFind = 0L;
      long nextUpdate = 0L;
      String lastApp = "";

      while (!Thread.currentThread().isInterrupted()) {
         if (!this.wanted()) {
            this.volume = -1.0F;
            this.peak = 0.0F;
            if (audioSessions.open()) {
               audioSessions.close();
            }

            this.sleep(1000L);
         } else {
            long now = System.nanoTime();

            try {
               if (!audioSessions.open()) {
                  audioSessions.start();
               }

               NowPlaying nowPlaying = this.state;
               String app = nowPlaying == null ? "" : nowPlaying.app();
               if (!app.equals(lastApp) || now > nextFind || audioSessions.found() && !audioSessions.alive()) {
                  lastApp = app;
                  audioSessions.find(executables(app));
                  nextFind = now + (audioSessions.found() ? 10000000000L : 2000000000L);
                  nextUpdate = 0L;
               }

               MediaCommand audioCommand;
               for (; (audioCommand = this.audioCommands.poll()) != null; nextUpdate = now + 300000000L) {
                  if (audioCommand instanceof MediaCommand.SetVolume volumeCommand) {
                     audioSessions.setVolume(volumeCommand.level());
                     this.volume = Math.max(0.0F, Math.min(1.0F, volumeCommand.level()));
                  } else if (audioCommand instanceof MediaCommand.SetMuted muteCommand) {
                     audioSessions.setMuted(muteCommand.muted());
                     this.muted = muteCommand.muted();
                  }
               }

               if (now > nextUpdate) {
                  nextUpdate = now + 250000000L;
                  this.volume = audioSessions.volume();
                  this.muted = audioSessions.muted();
               }

               boolean metering = now < this.meterWantedUntil && nowPlaying != null && nowPlaying.playing();
               this.peak = metering ? audioSessions.peak() : 0.0F;
               this.sleep(metering ? 16L : 100L);
            } catch (Throwable error) {
               this.fail("audio", error);
               audioSessions.close();
               this.volume = -1.0F;
               this.peak = 0.0F;
               this.sleep(5000L);
            }
         }
      }
   }

   static Set<String> executables(String app) {
      HashSet<String> executables = new HashSet<>();
      if (app.isEmpty()) {
         return executables;
      } else {
         String lower = app.toLowerCase(Locale.ROOT);
         if (MediaSession.isSpotify(lower)) {
            executables.add("spotify.exe");
         }

         if (lower.endsWith(".exe")) {
            executables.add(lower.substring(Math.max(lower.lastIndexOf(92), lower.lastIndexOf(47)) + 1));
         }

         int bang = lower.lastIndexOf(33);
         executables.add((bang >= 0 ? lower.substring(bang + 1) : lower) + ".exe");
         return executables;
      }
   }

   private void sleep(long millis) {
      try {
         Thread.sleep(millis);
      } catch (InterruptedException interruptedException) {
         Thread.currentThread().interrupt();
      }
   }

   private void fail(String text, Throwable error) {
      String lastError = text + ": " + error;
      if (!lastError.equals(this.lastError)) {
         this.lastError = lastError;
         if (this.log != null) {
            this.log.accept(lastError);
         }
      }
   }

   public record ArtData(long track, byte[] data) {
   }

   public static enum ArtState {
      IDLE,
      READY,
      FAILED,
      UNSUPPORTED;
   }
}
