package dev.koth.engine.utils;

import java.util.ArrayDeque;

public final class BloodhoundSelfHistory {
   private final ArrayDeque<BloodhoundSelfHistory.Position> points = new ArrayDeque<>();

   public void record(double x, double y, double z, long now) {
      BloodhoundSelfHistory.Position last = this.points.peekLast();
      if (last != null && now < last.time()) {
         this.points.clear();
      }

      last = this.points.peekLast();
      if (last == null || now - last.time() >= 250L) {
         this.points.addLast(new BloodhoundSelfHistory.Position(x, y, z, now));
      }

      while (!this.points.isEmpty() && (now - this.points.peekFirst().time() > 10000L || this.points.size() > 128)) {
         this.points.removeFirst();
      }
   }

   public boolean wasNearby(double x, double y, double z, long time, double radius, long toleranceMs) {
      double limit = radius * radius;

      for (BloodhoundSelfHistory.Position p : this.points) {
         if (Math.abs(time - p.time()) <= toleranceMs) {
            double dx = x - p.x();
            double dy = y - p.y();
            double dz = z - p.z();
            if (dx * dx + dy * dy + dz * dz <= limit) {
               return true;
            }
         }
      }

      return false;
   }

   public void clear() {
      this.points.clear();
   }

   private record Position(double x, double y, double z, long time) {
   }
}
