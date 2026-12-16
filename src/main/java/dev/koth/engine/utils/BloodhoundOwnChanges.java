package dev.koth.engine.utils;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map.Entry;

public final class BloodhoundOwnChanges {
   private final LinkedHashMap<BloodhoundOwnChanges.Pos, Long> changes = new LinkedHashMap<>();

   public void record(int x, int y, int z, long now) {
      BloodhoundOwnChanges.Pos pos = new BloodhoundOwnChanges.Pos(x, y, z);
      this.changes.remove(pos);
      this.changes.put(pos, now);

      while (this.changes.size() > 2048) {
         this.changes.remove(this.changes.keySet().iterator().next());
      }
   }

   public boolean near(int x, int y, int z, int radius, long now) {
      for (int dx = -radius; dx <= radius; dx++) {
         for (int dy = -radius; dy <= radius; dy++) {
            for (int dz = -radius; dz <= radius; dz++) {
               Long time = this.changes.get(new BloodhoundOwnChanges.Pos(x + dx, y + dy, z + dz));
               if (time != null && now >= time && now - time <= 180000L) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   public void prune(long now) {
      Iterator<Entry<BloodhoundOwnChanges.Pos, Long>> it = this.changes.entrySet().iterator();

      while (it.hasNext()) {
         long t = it.next().getValue();
         if (now < t || now - t > 180000L) {
            it.remove();
         }
      }
   }

   public void clear() {
      this.changes.clear();
   }

   private record Pos(int x, int y, int z) {
   }
}
