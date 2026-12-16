package dev.koth.engine.utils;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

final class SusOwnActions {
   static final long RETENTION_MS = 1800000L;
   static final int CAPACITY = 16384;
   private final LinkedHashMap<SusOwnActions.Pos, Long> uses = new LinkedHashMap<>();
   private final LinkedHashMap<SusOwnActions.Pos, Long> mining = new LinkedHashMap<>();

   void record(boolean miningAction, int x, int y, int z, long now) {
      LinkedHashMap<SusOwnActions.Pos, Long> map = miningAction ? this.mining : this.uses;
      SusOwnActions.Pos pos = new SusOwnActions.Pos(x, y, z);
      Long previous = map.remove(pos);
      map.put(pos, previous == null ? now : Math.max(previous, now));
      if (map.size() > 16384) {
         map.remove(map.keySet().iterator().next());
      }
   }

   boolean hasNearby(boolean miningAction, int x, int y, int z, int radius) {
      LinkedHashMap<SusOwnActions.Pos, Long> map = miningAction ? this.mining : this.uses;

      for (SusOwnActions.Pos pos : map.keySet()) {
         if (Math.abs((long)pos.x() - x) <= radius && Math.abs((long)pos.y() - y) <= radius && Math.abs((long)pos.z() - z) <= radius) {
            return true;
         }
      }

      return false;
   }

   boolean suppressNear(int kind, String detail, int x, int y, int z) {
      if (kind != 0 && kind != 1 && kind != 2 && kind != 5) {
         return true;
      } else if (kind != 5 || !detail.contains("beacon") && !detail.contains("respawn_anchor")) {
         if (kind != 2 || !detail.contains("pressure_plate") && !detail.contains("tripwire")) {
            int useRadius = kind != 1 && kind != 2 ? 1 : 6;
            return this.hasNearby(false, x, y, z, useRadius) || kind == 2 && this.hasNearby(true, x, y, z, 0);
         } else {
            return true;
         }
      } else {
         return true;
      }
   }

   void prune(long now) {
      prune(this.uses, now);
      prune(this.mining, now);
   }

   private static void prune(Map<SusOwnActions.Pos, Long> map, long now) {
      Iterator<Long> it = map.values().iterator();

      while (it.hasNext()) {
         if (now - it.next() > 1800000L) {
            it.remove();
         }
      }
   }

   void clear() {
      this.uses.clear();
      this.mining.clear();
   }

   record Pos(int x, int y, int z) {
   }
}
