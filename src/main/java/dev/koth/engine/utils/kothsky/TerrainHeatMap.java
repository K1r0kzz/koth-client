package dev.koth.engine.utils.kothsky;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.function.LongPredicate;

public final class TerrainHeatMap {
   private static final int[] DX = new int[]{1, -1, 0, 0};
   private static final int[] DZ = new int[]{0, 0, 1, -1};
   private final Map<Long, Integer> weights = new HashMap<>();
   private final Map<Long, Integer> heat = new HashMap<>();
   private int radius;

   public TerrainHeatMap(int radius) {
      this.setRadius(radius);
   }

   public static long key(int x, int z) {
      return x & 4294967295L | (z & 4294967295L) << 32;
   }

   private static int x(long key) {
      return (int)key;
   }

   private static int z(long key) {
      return (int)(key >>> 32);
   }

   public void setRadius(int radius) {
      if (radius < 0 || radius > 16) {
         throw new IllegalArgumentException("radius");
      } else if (this.radius != radius || this.heat.isEmpty()) {
         this.radius = radius;
         this.heat.clear();

         for (Entry<Long, Integer> entry : this.weights.entrySet()) {
            this.spread(entry.getKey(), entry.getValue());
         }
      }
   }

   public void update(long chunk, int stackCount) {
      if (stackCount < 0) {
         throw new IllegalArgumentException("stackCount");
      } else {
         Integer old = this.weights.remove(chunk);
         if (old != null) {
            this.spread(chunk, -old);
         }

         if (stackCount > 0) {
            this.weights.put(chunk, stackCount);
            this.spread(chunk, stackCount);
         }
      }
   }

   public void clear() {
      this.weights.clear();
      this.heat.clear();
   }

   private void spread(long chunk, int amount) {
      int cx = x(chunk);
      int cz = z(chunk);

      for (int dx = -this.radius; dx <= this.radius; dx++) {
         for (int dz = -this.radius; dz <= this.radius; dz++) {
            long target = key(cx + dx, cz + dz);
            int result = this.heat.getOrDefault(target, 0) + amount;
            if (result <= 0) {
               this.heat.remove(target);
            } else {
               this.heat.put(target, result);
            }
         }
      }
   }

   public Set<Long> visible(LongPredicate loaded) {
      Map<Long, Integer> candidates = new HashMap<>();

      for (Entry<Long, Integer> entry : this.heat.entrySet()) {
         if (loaded.test(entry.getKey())) {
            candidates.put(entry.getKey(), entry.getValue());
         }
      }

      if (this.radius == 0) {
         return new HashSet<>(candidates.keySet());
      } else {
         Set<Long> result = new HashSet<>();
         Set<Long> seen = new HashSet<>();
         ArrayDeque<Long> queue = new ArrayDeque<>();
         ArrayList<Long> patch = new ArrayList<>();

         for (long start : candidates.keySet()) {
            if (seen.add(start)) {
               patch.clear();
               queue.add(start);
               int maximum = 0;

               while (!queue.isEmpty()) {
                  long chunk = queue.remove();
                  patch.add(chunk);
                  maximum = Math.max(maximum, candidates.get(chunk));

                  for (int side = 0; side < 4; side++) {
                     long neighbour = key(x(chunk) + DX[side], z(chunk) + DZ[side]);
                     if (candidates.containsKey(neighbour) && seen.add(neighbour)) {
                        queue.add(neighbour);
                     }
                  }
               }

               for (long chunk : patch) {
                  if (candidates.get(chunk) == maximum) {
                     result.add(chunk);
                  }
               }
            }
         }

         return result;
      }
   }
}
