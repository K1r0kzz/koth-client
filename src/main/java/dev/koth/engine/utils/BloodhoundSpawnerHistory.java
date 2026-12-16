package dev.koth.engine.utils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class BloodhoundSpawnerHistory {
   private final List<BloodhoundSpawnerHistory.Run> runs = new ArrayList<>();

   public BloodhoundSpawnerHistory.Observation observe(int x, int y, int z, long now, boolean ownNearby) {
      BloodhoundSpawnerHistory.Run run = null;

      for (BloodhoundSpawnerHistory.Run item : this.runs) {
         if (Math.abs((long)item.x - x) <= 1L && Math.abs((long)item.y - y) <= 1L && Math.abs((long)item.z - z) <= 1L) {
            run = item;
            break;
         }
      }

      if (run == null) {
         if (this.runs.size() >= 64) {
            this.runs.remove(this.runs.stream().min(Comparator.comparingLong(r -> r.last)).orElseThrow());
         }

         run = new BloodhoundSpawnerHistory.Run(x, y, z, now);
         this.runs.add(run);
      } else if (now < run.last || now - run.last > 1800000L) {
         run.first = now;
         run.last = Long.MIN_VALUE;
         run.count = 0;
         run.ownVisit = false;
      }

      run.ownVisit |= ownNearby;
      if (run.last == Long.MIN_VALUE || now - run.last >= 1000L) {
         run.last = now;
         run.count++;
      }

      return new BloodhoundSpawnerHistory.Observation(run.count >= 10 && run.last - run.first >= 300000L, run.ownVisit, run.x, run.y, run.z);
   }

   public List<BloodhoundSpawnerHistory.Observation> visit(double x, double y, double z) {
      List<BloodhoundSpawnerHistory.Observation> newlyOwned = new ArrayList<>();

      for (BloodhoundSpawnerHistory.Run run : this.runs) {
         double dx = x - run.x;
         double dy = y - run.y;
         double dz = z - run.z;
         if (!run.ownVisit && dx * dx + dy * dy + dz * dz <= 576.0) {
            run.ownVisit = true;
            newlyOwned.add(new BloodhoundSpawnerHistory.Observation(false, true, run.x, run.y, run.z));
         }
      }

      return newlyOwned;
   }

   public boolean activeNear(int x, int y, int z, long now) {
      for (BloodhoundSpawnerHistory.Run run : this.runs) {
         if (run.last != Long.MIN_VALUE
            && now >= run.last
            && now - run.last <= 1800000L
            && Math.abs((long)run.x - x) <= 16L
            && Math.abs((long)run.y - y) <= 16L
            && Math.abs((long)run.z - z) <= 16L) {
            return true;
         }
      }

      return false;
   }

   public void prune(long now) {
      this.runs.removeIf(run -> run.last != Long.MIN_VALUE && (now < run.last || now - run.last > 1800000L));
   }

   public void clear() {
      this.runs.clear();
   }

   public record Observation(boolean sustained, boolean ownVisit, int x, int y, int z) {
   }

   private static final class Run {
      final int x;
      final int y;
      final int z;
      long first;
      long last;
      int count;
      boolean ownVisit;

      Run(int x, int y, int z, long now) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.first = now;
         this.last = Long.MIN_VALUE;
      }
   }
}
