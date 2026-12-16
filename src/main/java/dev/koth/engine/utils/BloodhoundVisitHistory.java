package dev.koth.engine.utils;

import java.util.ArrayDeque;

public final class BloodhoundVisitHistory {
   private final ArrayDeque<BloodhoundVisitHistory.Position> visits = new ArrayDeque<>();

   public BloodhoundVisitHistory.Position observe(int x, int y, int z, long now) {
      if (y > 0) {
         return null;
      } else {
         this.visits.removeIf(vx -> now < vx.time || now - vx.time > 7200000L);
         BloodhoundVisitHistory.Position match = null;

         for (BloodhoundVisitHistory.Position v : this.visits) {
            double dx = (double)v.x - x;
            double dy = (double)v.y - y;
            double dz = (double)v.z - z;
            if (now - v.time >= 600000L && dx * dx + dy * dy + dz * dz <= 256.0) {
               match = v;
               break;
            }
         }

         if (this.visits.size() >= 64) {
            this.visits.removeFirst();
         }

         this.visits.addLast(new BloodhoundVisitHistory.Position(x, y, z, now));
         return match;
      }
   }

   public void clear() {
      this.visits.clear();
   }

   public record Position(int x, int y, int z, long time) {
   }
}
