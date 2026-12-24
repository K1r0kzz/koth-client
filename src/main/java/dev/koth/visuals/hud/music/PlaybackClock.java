package dev.koth.visuals.hud.music;

public final class PlaybackClock {
   private static final double JUMP_MS = 400.0;
   private static final double CORRECTION = 4.0;
   private static final double CONFIRM_MS = 1500.0;
   private static final long SEEK_HOLD = 2500000000L;
   private boolean started;
   private double shown;
   private long shownAt;
   private double reported;
   private long reportedAt;
   private boolean playing;
   private double seekTo = Double.NaN;
   private long seekUntil;

   public void report(double positionMs, boolean isPlaying, long nowNs) {
      if (!Double.isNaN(this.seekTo)) {
         if (nowNs < this.seekUntil && Math.abs(positionMs - this.seekTo) > 1500.0) {
            this.playing = isPlaying;
            return;
         }

         this.seekTo = Double.NaN;
      }

      this.reported = positionMs;
      this.reportedAt = nowNs;
      this.playing = isPlaying;
   }

   public void seek(double positionMs, long nowNs) {
      this.seekTo = positionMs;
      this.seekUntil = nowNs + 2500000000L;
      this.reported = positionMs;
      this.reportedAt = nowNs;
      this.shown = positionMs;
      this.shownAt = nowNs;
      this.started = true;
   }

   public void reset() {
      this.started = false;
      this.seekTo = Double.NaN;
   }

   public boolean playing() {
      return this.playing;
   }

   public double update(long nowNs) {
      double currentMs = this.reported + (this.playing ? Math.max(0L, nowNs - this.reportedAt) / 1000000.0 : 0.0);
      if (this.started && this.playing) {
         double elapsedMs = Math.max(0L, nowNs - this.shownAt) / 1000000.0;
         double projectedMs = this.shown + elapsedMs;
         double deltaMs = currentMs - projectedMs;
         if (Math.abs(deltaMs) > 400.0) {
            this.shown = currentMs;
         } else {
            double factor = Math.min(1.0, 4.0 * elapsedMs / 1000.0);
            this.shown = Math.max(this.shown, projectedMs + deltaMs * factor);
         }

         this.shownAt = nowNs;
         return this.shown;
      } else {
         this.started = true;
         this.shown = currentMs;
         this.shownAt = nowNs;
         return currentMs;
      }
   }
}
