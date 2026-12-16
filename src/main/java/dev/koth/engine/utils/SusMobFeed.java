package dev.koth.engine.utils;

final class SusMobFeed {
   private final int[] ids = new int[4096];
   private final SusMobMotionTracker motion = new SusMobMotionTracker();
   private int count;
   private int cursor;
   private int ticksSinceScan = 10;

   void tick(SusMobFeed.Source source, int playerCx, int playerCz, int simulationDistance, long now, SusMobFeed.Sink sink) {
      this.ticksSinceScan++;
      this.motion.prune(now);
      if (this.cursor >= this.count) {
         if (this.ticksSinceScan < 10) {
            return;
         }

         this.ticksSinceScan = 0;
         this.cursor = 0;
         this.count = source.collect(this.ids);
         if (this.count < 0 || this.count > this.ids.length) {
            throw new IllegalStateException("invalid mob snapshot size");
         }
      }

      int budget = Math.max(16, Math.min(128, (this.count + 9) / 10));

      for (int i = 0; i < budget && this.cursor < this.count; i++) {
         SusMobFeed.Sample sample = source.find(this.ids[this.cursor++]);
         if (sample != null && this.motion.observe(sample.id(), sample.x(), sample.y(), sample.z(), now, playerCx, playerCz, simulationDistance)) {
            sink.accept(sample, now);
         }
      }
   }

   void clear() {
      this.motion.clear();
      this.count = this.cursor = 0;
      this.ticksSinceScan = 10;
   }

   int trackedCount() {
      return this.motion.size();
   }

   record Sample(int id, double x, double y, double z) {
   }

   interface Sink {
      void accept(SusMobFeed.Sample var1, long var2);
   }

   interface Source {
      int collect(int[] var1);

      SusMobFeed.Sample find(int var1);
   }
}
