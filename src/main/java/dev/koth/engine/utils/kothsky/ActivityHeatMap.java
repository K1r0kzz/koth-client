package dev.koth.engine.utils.kothsky;

import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.LongPredicate;

public final class ActivityHeatMap {
   private final Map<Long, ActivityHeatMap.Evidence> sources = new HashMap<>();
   private final Map<Long, Integer>[] heat = new Map[7];
   private final Map<Long, Integer>[] vetoes = new Map[7];
   private int radius;

   public ActivityHeatMap(int radius) {
      for (int i = 0; i < 7; i++) {
         this.heat[i] = new HashMap<>();
         this.vetoes[i] = new HashMap<>();
      }

      this.setRadius(radius);
   }

   public void setRadius(int value) {
      if (value >= 0 && value <= 16) {
         if (this.radius != value || this.sources.isEmpty() && !this.heat[0].isEmpty()) {
            this.radius = value;

            for (int i = 0; i < 7; i++) {
               this.heat[i].clear();
               this.vetoes[i].clear();
            }

            this.sources.forEach((key, evidence) -> this.spread(key, evidence, 1));
         }
      } else {
         throw new IllegalArgumentException("radius");
      }
   }

   public void update(long key, int[] grown, int vetoMask, boolean hasPacket) {
      if (grown != null && grown.length == 7) {
         for (int n : grown) {
            if (n < 0) {
               throw new IllegalArgumentException("grown count");
            }
         }

         ActivityHeatMap.Evidence old = this.sources.remove(key);
         if (old != null) {
            this.spread(key, old, -1);
         }

         ActivityHeatMap.Evidence next = new ActivityHeatMap.Evidence((int[])grown.clone(), vetoMask, hasPacket);
         this.sources.put(key, next);
         this.spread(key, next, 1);
      } else {
         throw new IllegalArgumentException("grown");
      }
   }

   public void remove(long key) {
      ActivityHeatMap.Evidence old = this.sources.remove(key);
      if (old != null) {
         this.spread(key, old, -1);
      }
   }

   public void clear() {
      this.sources.clear();

      for (int i = 0; i < 7; i++) {
         this.heat[i].clear();
         this.vetoes[i].clear();
      }
   }

   private static int x(long k) {
      return (int)k;
   }

   private static int z(long k) {
      return (int)(k >>> 32);
   }

   private void spread(long key, ActivityHeatMap.Evidence evidence, int sign) {
      int cx = x(key);
      int cz = z(key);

      for (int kind = 0; kind < 7; kind++) {
         int amount = evidence.grown()[kind] * sign;
         int veto = (evidence.vetoMask() & 1 << kind) != 0 ? sign : 0;
         if (amount != 0 || veto != 0) {
            for (int dx = -this.radius; dx <= this.radius; dx++) {
               for (int dz = -this.radius; dz <= this.radius; dz++) {
                  long cell = TerrainHeatMap.key(cx + dx, cz + dz);
                  change(this.heat[kind], cell, amount);
                  change(this.vetoes[kind], cell, veto);
               }
            }
         }
      }
   }

   private static void change(Map<Long, Integer> map, long cell, int amount) {
      if (amount != 0) {
         int value = map.getOrDefault(cell, 0) + amount;
         if (value <= 0) {
            map.remove(cell);
         } else {
            map.put(cell, value);
         }
      }
   }

   public Map<Long, Integer> visible(int sensitivity, LongPredicate loaded) {
      Map<Long, Integer> total = new HashMap<>();

      for (int kind = 0; kind < 7; kind++) {
         for (Entry<Long, Integer> entry : this.heat[kind].entrySet()) {
            if (!this.vetoes[kind].containsKey(entry.getKey())) {
               total.merge(entry.getKey(), entry.getValue(), Integer::sum);
            }
         }
      }

      Map<Long, Integer> eligible = new HashMap<>();

      for (Entry<Long, Integer> entryx : total.entrySet()) {
         long key = entryx.getKey();
         int neighbours = 0;

         for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
               if ((dx != 0 || dz != 0) && this.sources.containsKey(TerrainHeatMap.key(x(key) + dx, z(key) + dz))) {
                  neighbours++;
               }
            }
         }

         if (neighbours >= 3 && loaded.test(key)) {
            eligible.put(key, entryx.getValue());
         }
      }

      Map<Long, Integer> result = new HashMap<>();

      for (Entry<Long, Integer> entryx : eligible.entrySet()) {
         long key = entryx.getKey();
         int value = entryx.getValue();
         ActivityHeatMap.Evidence own = this.sources.get(key);
         int amethyst = this.vetoes[0].containsKey(key) ? 0 : this.heat[0].getOrDefault(key, 0);
         if (value >= sensitivity || own != null && !own.hasPacket() && amethyst >= 1) {
            boolean peak = true;

            for (int dx = -this.radius; dx <= this.radius && peak; dx++) {
               for (int dzx = -this.radius; dzx <= this.radius; dzx++) {
                  if ((dx != 0 || dzx != 0) && eligible.getOrDefault(TerrainHeatMap.key(x(key) + dx, z(key) + dzx), 0) > value) {
                     peak = false;
                     break;
                  }
               }
            }

            if (peak) {
               result.put(key, value);
            }
         }
      }

      return result;
   }

   private record Evidence(int[] grown, int vetoMask, boolean hasPacket) {
   }
}
