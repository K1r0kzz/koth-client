package dev.koth.engine.utils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class SusLightCorrelation {
   private final ArrayDeque<SusLightCorrelation.Light> pending = new ArrayDeque<>();
   private final Map<Long, Long> lastActivity = new HashMap<>();

   static boolean recordsActivity(int kind) {
      return kind > 7 && kind != 17 && kind != 18;
   }

   private static long key(int cx, int cz) {
      return cx & 4294967295L | (long)cz << 32;
   }

   void activity(int cx, int cz, long timeMs) {
      this.lastActivity.merge(key(cx, cz), timeMs, Math::max);
   }

   void light(SusLightCorrelation.Light light) {
      this.pending.addLast(light);
   }

   List<SusLightCorrelation.Light> drainUnexplained(long now) {
      List<SusLightCorrelation.Light> result = new ArrayList<>();

      while (!this.pending.isEmpty() && this.pending.peekFirst().timeMs() + 1000L <= now) {
         SusLightCorrelation.Light light = this.pending.removeFirst();
         int cx = light.x() >> 4;
         int cz = light.z() >> 4;
         boolean explained = false;
         int dx = -1;

         label43:
         while (true) {
            if (dx <= 1 && !explained) {
               int dz = -1;

               while (true) {
                  if (dz <= 1) {
                     Long time = this.lastActivity.get(key(cx + dx, cz + dz));
                     if (time == null || time < light.timeMs() - 3000L || time > light.timeMs() + 1000L) {
                        dz++;
                        continue;
                     }

                     explained = true;
                  }

                  dx++;
                  continue label43;
               }
            }

            if (!explained) {
               result.add(light);
            }
            break;
         }
      }

      return result;
   }

   void prune(long now) {
      this.lastActivity.entrySet().removeIf(e -> now - e.getValue() > 1800000L);
   }

   void clear() {
      this.pending.clear();
      this.lastActivity.clear();
   }

   record Light(int x, int y, int z, String detail, long timeMs, boolean farAtIngress, int simulationDistance) {
      Light(int x, int y, int z, String detail, long timeMs, boolean farAtIngress) {
         this(x, y, z, detail, timeMs, farAtIngress, 8);
      }

      Light(int x, int y, int z, String detail, long timeMs) {
         this(x, y, z, detail, timeMs, false, 8);
      }
   }
}
