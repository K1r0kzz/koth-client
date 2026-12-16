package dev.koth.engine.utils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class BloodhoundMachineHistory {
   private final List<BloodhoundMachineHistory.Run> runs = new ArrayList<>();

   public BloodhoundMachineHistory.Observation observe(int x, int y, int z, long time) {
      BloodhoundMachineHistory.Run run = null;

      for (BloodhoundMachineHistory.Run candidate : this.runs) {
         if (Math.abs((long)candidate.x - x) <= 6L && Math.abs((long)candidate.y - y) <= 6L && Math.abs((long)candidate.z - z) <= 6L) {
            run = candidate;
            break;
         }
      }

      if (run == null) {
         if (this.runs.size() >= 64) {
            this.runs.remove(this.runs.stream().min(Comparator.comparingLong(r -> r.last)).orElseThrow());
         }

         run = new BloodhoundMachineHistory.Run(x, y, z, time);
         this.runs.add(run);
      } else if (time < run.last || time - run.last > 1800000L) {
         run.first = time;
         run.count = 0;
         run.locations.clear();
         run.tooManyLocations = false;
      }

      BloodhoundMachineHistory.Point point = new BloodhoundMachineHistory.Point(x, y, z);
      if (!run.locations.contains(point)) {
         if (run.locations.size() < 4) {
            run.locations.add(point);
         } else {
            run.tooManyLocations = true;
         }
      }

      run.last = time;
      if (run.count < Integer.MAX_VALUE) {
         run.count++;
      }

      return new BloodhoundMachineHistory.Observation(!run.tooManyLocations && run.count >= 8 && time - run.first >= 60000L, run.x, run.y, run.z);
   }

   public boolean hasOwnChanges(BloodhoundMachineHistory.Observation observation, BloodhoundOwnChanges changes, long time) {
      for (BloodhoundMachineHistory.Run run : this.runs) {
         if (run.x == observation.x() && run.y == observation.y() && run.z == observation.z()) {
            for (BloodhoundMachineHistory.Point pos : run.locations) {
               if (changes.near(pos.x(), pos.y(), pos.z(), 1, time)) {
                  return true;
               }
            }
            break;
         }
      }

      return false;
   }

   public void prune(long time) {
      this.runs.removeIf(run -> time < run.last || time - run.last > 1800000L);
   }

   public void clear() {
      this.runs.clear();
   }

   public record Observation(boolean sustained, int x, int y, int z) {
   }

   private record Point(int x, int y, int z) {
   }

   private static final class Run {
      final int x;
      final int y;
      final int z;
      final List<BloodhoundMachineHistory.Point> locations = new ArrayList<>();
      boolean tooManyLocations;
      long first;
      long last;
      int count;

      Run(int x, int y, int z, long time) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.first = time;
         this.last = time;
      }
   }
}
