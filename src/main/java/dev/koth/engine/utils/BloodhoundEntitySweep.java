package dev.koth.engine.utils;

public final class BloodhoundEntitySweep {
   private final long[] observedAt = new long[2];
   private long revision = Long.MIN_VALUE;
   private long countChangedAt;
   private int count = -1;
   private int snapshots;

   public void reset() {
      this.revision = Long.MIN_VALUE;
      this.countChangedAt = 0L;
      this.count = -1;
      this.snapshots = 0;
      this.observedAt[0] = this.observedAt[1] = 0L;
   }

   public void observe(long revision, int count, long now) {
      if (revision != this.revision) {
         this.revision = revision;
         this.observedAt[this.snapshots++ % 2] = now;
         if (count != this.count) {
            this.count = count;
            this.countChangedAt = now;
         }
      }
   }

   public boolean settled(long startedAt, long now) {
      return now - startedAt >= 6000L && this.count >= 0 && now - this.countChangedAt >= 2000L && this.snapshots >= 2
         ? this.observedAt[0] > startedAt && this.observedAt[1] > startedAt
         : false;
   }
}
