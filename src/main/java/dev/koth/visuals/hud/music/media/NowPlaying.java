package dev.koth.visuals.hud.music.media;

public record NowPlaying(
   String app,
   long track,
   String title,
   String artist,
   String album,
   long durationMs,
   long positionMs,
   long anchorNanos,
   NowPlaying.PlaybackStatus status,
   int shuffle,
   NowPlaying.RepeatMode repeat,
   int controls
) {
   public static final int PLAY = 1;
   public static final int PAUSE = 2;
   public static final int NEXT = 4;
   public static final int PREVIOUS = 8;
   public static final int SEEK = 16;
   public static final int SHUFFLE = 32;
   public static final int REPEAT = 64;
   public static final int TOGGLE = 128;

   public boolean playing() {
      return this.status == NowPlaying.PlaybackStatus.PLAYING;
   }

   public boolean can(int mask) {
      return (this.controls & mask) != 0;
   }

   public long positionAt(long nowNanos) {
      long projectedMs = this.positionMs;
      if (this.playing()) {
         projectedMs += (nowNanos - this.anchorNanos) / 1000000L;
      }

      return this.durationMs > 0L ? Math.max(0L, Math.min(this.durationMs, projectedMs)) : Math.max(0L, projectedMs);
   }

   public boolean sameTrack(NowPlaying nowPlaying) {
      return nowPlaying != null && this.track == nowPlaying.track;
   }

   public static enum RepeatMode {
      OFF,
      TRACK,
      LIST,
      UNKNOWN;

      static NowPlaying.RepeatMode of(int repeatMode) {
         return switch (repeatMode) {
            case 0 -> OFF;
            case 1 -> TRACK;
            case 2 -> LIST;
            default -> UNKNOWN;
         };
      }

      int winrt() {
         return switch (this) {
            case TRACK -> 1;
            case LIST -> 2;
            default -> 0;
         };
      }
   }

   public static enum PlaybackStatus {
      CLOSED,
      OPENED,
      CHANGING,
      STOPPED,
      PLAYING,
      PAUSED;

      static NowPlaying.PlaybackStatus of(int index) {
         NowPlaying.PlaybackStatus[] statuses = values();
         return index >= 0 && index < statuses.length ? statuses[index] : CLOSED;
      }
   }
}
