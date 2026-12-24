package dev.koth.visuals.hud.music;

import dev.koth.visuals.hud.music.media.MediaCommand;
import dev.koth.visuals.hud.music.media.MediaManager;
import dev.koth.visuals.hud.music.media.NowPlaying;
import dev.koth.visuals.hud.music.lyrics.Lyrics;
import dev.koth.visuals.render.Texture;
import dev.koth.visuals.gui.ThemePalette;
import dev.koth.visuals.annotations.Nullable;

public final class PlaybackState {
   private static final long HOLD = 1500000000L;
   final boolean sample;
   @Nullable
   PlaybackState.TrackInfo track;
   double position;
   boolean playing;
   boolean shuffle;
   NowPlaying.RepeatMode repeat = NowPlaying.RepeatMode.OFF;
   int controls;
   float volume = -1.0F;
   boolean muted;
   float level;
   final float[] bars = new float[4];
   Lyrics lyrics = Lyrics.NONE;
   PlaybackState.LyricsStatus lyricsState = PlaybackState.LyricsStatus.LOADING;
   int skips;
   int skipDirection = 1;
   int askedDirection = 1;
   long askedAt;
   @Nullable
   final AlbumArt art;
   final PlaybackClock clock = new PlaybackClock();
   int playWanted = -1;
   long playWantedUntil;
   int shuffleWanted = -1;
   long shuffleWantedUntil;
   @Nullable
   NowPlaying.RepeatMode repeatWanted;
   long repeatWantedUntil;
   float volumeWanted = -1.0F;
   long volumeWantedUntil;
   float volumeToSend = -1.0F;
   long volumeSentAt;

   PlaybackState(boolean sample, @Nullable AlbumArt art) {
      this.sample = sample;
      this.art = art;
   }

   public boolean sample() {
      return this.sample;
   }

   @Nullable
   public PlaybackState.TrackInfo track() {
      return this.track;
   }

   public double position() {
      return this.position;
   }

   public double lyricsTime() {
      return this.position - MusicController.timingMillis();
   }

   public long duration() {
      return this.track == null ? 0L : this.track.durationMs();
   }

   public boolean playing() {
      return this.playing;
   }

   public boolean shuffle() {
      return this.shuffle;
   }

   public NowPlaying.RepeatMode repeat() {
      return this.repeat;
   }

   public boolean can(int control) {
      return (this.controls & control) != 0;
   }

   public float volume() {
      return this.volume;
   }

   public boolean muted() {
      return this.muted;
   }

   public float level() {
      return this.level;
   }

   public float bar(int index) {
      return this.bars[index];
   }

   public Lyrics lyrics() {
      return this.lyrics;
   }

   public PlaybackState.LyricsStatus lyricsState() {
      return this.lyricsState;
   }

   public int skips() {
      return this.skips;
   }

   public int skipDirection() {
      return this.skipDirection;
   }

   @Nullable
   public Texture art() {
      return this.art == null ? null : this.art.current();
   }

   @Nullable
   public Texture previousArt() {
      return this.art == null ? null : this.art.previous();
   }

   public float artFade() {
      return this.art == null ? 1.0F : this.art.fade();
   }

   public int accent() {
      return this.art == null ? ThemePalette.PURPLE : this.art.accent();
   }

   public void togglePlay() {
      if (this.track != null) {
         boolean willPlay = !this.playing;
         this.playing = willPlay;
         if (!this.sample) {
            this.playWanted = willPlay ? 1 : 0;
            this.playWantedUntil = System.nanoTime() + 1500000000L;
            MediaManager.get().send((this.can(128) ? new MediaCommand.NextTrack() : (willPlay ? new MediaCommand.Refresh() : new MediaCommand.TogglePlay())));
         }
      }
   }

   public void next() {
      if (this.sample) {
         this.skips++;
         this.skipDirection = 1;
         this.position = 0.0;
      } else {
         this.askedDirection = 1;
         this.askedAt = System.nanoTime();
         MediaManager.get().send(new MediaCommand.PreviousTrack());
      }
   }

   public void previous() {
      if (this.sample) {
         this.skips++;
         this.skipDirection = -1;
         this.position = 0.0;
      } else {
         this.askedDirection = -1;
         this.askedAt = System.nanoTime();
         MediaManager.get().send(new MediaCommand.StopPlayback());
      }
   }

   public void seek(double target) {
      if (this.track != null) {
         double clamped = Math.max(0.0, Math.min((double)Math.max(0L, this.duration() - 250L), target));
         this.position = clamped;
         if (!this.sample) {
            this.clock.seek(clamped, System.nanoTime());
            MediaManager.get().send(new MediaCommand.Seek((long)clamped));
         }
      }
   }

   public void setVolume(float requested) {
      float clamped = Math.max(0.0F, Math.min(1.0F, requested));
      this.volume = clamped;
      if (this.muted && clamped > 0.0F) {
         this.toggleMute();
      }

      if (!this.sample) {
         this.volumeWanted = clamped;
         this.volumeWantedUntil = System.nanoTime() + 1500000000L;
         this.volumeToSend = clamped;
      }
   }

   public void toggleMute() {
      this.muted = !this.muted;
      if (!this.sample) {
         MediaManager.get().send(new MediaCommand.SetMuted(this.muted));
      }
   }

   public void toggleShuffle() {
      this.shuffle = !this.shuffle;
      if (!this.sample) {
         this.shuffleWanted = this.shuffle ? 1 : 0;
         this.shuffleWantedUntil = System.nanoTime() + 1500000000L;
         MediaManager.get().send(new MediaCommand.SetShuffle(this.shuffle));
      }
   }

   public void cycleRepeat() {
      this.repeat = switch (this.repeat) {
         case OFF, UNKNOWN -> NowPlaying.RepeatMode.LIST;
         case LIST -> NowPlaying.RepeatMode.TRACK;
         case TRACK -> NowPlaying.RepeatMode.OFF;
      };
      if (!this.sample) {
         this.repeatWanted = this.repeat;
         this.repeatWantedUntil = System.nanoTime() + 1500000000L;
         MediaManager.get().send(new MediaCommand.SetRepeat(this.repeat));
      }
   }

   public static enum LyricsStatus {
      LOADING,
      READY,
      OFFLINE;
   }

   public record TrackInfo(String key, String title, String artist, String album, long durationMs) {
   }
}
