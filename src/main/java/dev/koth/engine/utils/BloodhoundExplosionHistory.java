package dev.koth.engine.utils;

import java.util.ArrayDeque;

public final class BloodhoundExplosionHistory {
   private final ArrayDeque<BloodhoundExplosionHistory.Explosion> explosions = new ArrayDeque<>();

   public void record(double x, double y, double z, double radius, long now) {
      if (this.explosions.size() >= 16) {
         this.explosions.removeFirst();
      }

      this.explosions.addLast(new BloodhoundExplosionHistory.Explosion(x, y, z, Math.max(0.0, radius), now));
   }

   public boolean contains(double x, double y, double z, long now) {
      this.explosions.removeIf(ex -> now < ex.time || now - ex.time > 1500L);

      for (BloodhoundExplosionHistory.Explosion e : this.explosions) {
         double dx = x - e.x;
         double dy = y - e.y;
         double dz = z - e.z;
         double r = e.radius * 1.75 + 1.0;
         if (dx * dx + dy * dy + dz * dz <= r * r) {
            return true;
         }
      }

      return false;
   }

   public void clear() {
      this.explosions.clear();
   }

   private record Explosion(double x, double y, double z, double radius, long time) {
   }
}
