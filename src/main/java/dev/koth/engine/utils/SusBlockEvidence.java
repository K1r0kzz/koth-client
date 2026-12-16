package dev.koth.engine.utils;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

final class SusBlockEvidence {
   static final int BREAK = 0;
   static final int PLACE = 1;
   static final int MOB = 2;
   private static final int LIMIT = 8192;
   private final Map<SusBlockEvidence.Pos, Long>[] positions = new Map[]{new HashMap(), new HashMap(), new HashMap()};
   private final SusBlockEvidence.Explosion[] explosions = new SusBlockEvidence.Explosion[16];
   private int explosionIndex;

   synchronized void record(int type, int x, int y, int z, long now) {
      Map<SusBlockEvidence.Pos, Long> map = this.positions[type];
      if (map.size() >= 8192) {
         map.values().removeIf(time -> now - time > 5000L);
         if (map.size() >= 8192) {
            map.clear();
         }
      }

      map.merge(new SusBlockEvidence.Pos(x, y, z), now, Math::max);
   }

   synchronized boolean recent(int type, int x, int y, int z, long now, long window) {
      Long time = this.positions[type].get(new SusBlockEvidence.Pos(x, y, z));
      return time != null && now - time <= window;
   }

   synchronized void recordMob(int x, int y, int z, long now) {
      this.record(2, x, y - 1, z, now);
      this.record(2, x, y, z, now);
      this.record(2, x, y + 1, z, now);
   }

   synchronized void explosion(double x, double y, double z, double radius, long now) {
      this.explosions[this.explosionIndex] = new SusBlockEvidence.Explosion(x, y, z, radius, now);
      this.explosionIndex = (this.explosionIndex + 1) % this.explosions.length;
   }

   synchronized boolean explosionNear(int x, int y, int z, long now, long window) {
      for (SusBlockEvidence.Explosion e : this.explosions) {
         if (e != null && now - e.time() <= window) {
            double radius = e.radius() * 1.75 + 1.0;
            double dx = x + 0.5 - e.x();
            double dy = y + 0.5 - e.y();
            double dz = z + 0.5 - e.z();
            if (dx * dx + dy * dy + dz * dz <= radius * radius) {
               return true;
            }
         }
      }

      return false;
   }

   synchronized boolean backsTransition(int kind, int x, int y, int z, long now) {
      return kind == 11 && (this.recent(0, x, y, z, now, 1500L) || this.explosionNear(x, y, z, now, 1500L))
         || kind == 12 && this.recent(1, x, y, z, now, 1500L);
   }

   synchronized void prune(long now) {
      for (Map<SusBlockEvidence.Pos, Long> map : this.positions) {
         map.values().removeIf(time -> now - time > 5000L);
      }
   }

   synchronized void clear() {
      for (Map<SusBlockEvidence.Pos, Long> map : this.positions) {
         map.clear();
      }

      Arrays.fill(this.explosions, null);
      this.explosionIndex = 0;
   }

   private record Explosion(double x, double y, double z, double radius, long time) {
   }

   private record Pos(int x, int y, int z) {
   }
}
