package dev.koth.engine.utils;

import java.util.concurrent.ConcurrentHashMap;

public final class BloodhoundChunkActivity {
   private final ConcurrentHashMap<Long, Long> changes = new ConcurrentHashMap<>();

   private static long key(int x, int z) {
      return x & 4294967295L | (long)z << 32;
   }

   public void record(int x, int z, long now) {
      if (this.changes.size() >= 8192) {
         this.changes.entrySet().removeIf(e -> now < e.getValue() || now - e.getValue() > 30000L);
         if (this.changes.size() >= 8192) {
            this.changes.clear();
         }
      }

      this.changes.put(key(x, z), now);
   }

   public boolean recentlyChanged(int x, int z, long now) {
      Long time = this.changes.get(key(x, z));
      return time != null && Math.abs(now - time) <= 10000L;
   }

   public void clear() {
      this.changes.clear();
   }
}
