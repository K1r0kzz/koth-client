package dev.koth.engine.utils;

import java.util.HashMap;
import java.util.Map;

final class SusQuietWindows {
   private final SusQuietWindows.QuietMap explosions = new SusQuietWindows.QuietMap();
   private final SusQuietWindows.QuietMap fire = new SusQuietWindows.QuietMap();
   private final SusQuietWindows.QuietMap mechanisms = new SusQuietWindows.QuietMap();
   private final SusQuietWindows.QuietMap mobs = new SusQuietWindows.QuietMap();

   void observe(int kind, String detail, int x, int y, int z, long time) {
      String name = detail == null ? "" : detail;
      int cx = x >> 4;
      int cz = z >> 4;
      if (kind == 18) {
         this.explosions.add(cx, cz, time - 2000L, time + 2000L, Integer.MIN_VALUE, Integer.MAX_VALUE);
      }

      if ((kind == 8 || kind == 11 || kind == 12 || kind == 13 || kind == 14) && name.contains("fire")) {
         this.fire.add(cx, cz, time - 5000L, time + 30000L, y - 16, y + 16);
      }

      if ((kind == 2 || kind == 10) && SusLiveEventCodec.suppressible(kind, name)) {
         this.mechanisms.add(cx, cz, time - 3000L, time + 3000L, Integer.MIN_VALUE, Integer.MAX_VALUE);
      }

      if (kind == 19) {
         this.mobs.add(cx, cz, time - 3000L, time + 3000L, Integer.MIN_VALUE, Integer.MAX_VALUE);
      }
   }

   boolean suppress(int signal, String detail, int x, int y, int z, long time) {
      int cx = x >> 4;
      int cz = z >> 4;
      if (this.explosions.contains(cx, cz, time)) {
         return true;
      } else if ((signal == 11 || signal == 12 && fireSensitive(detail)) && this.fire.contains(cx, cz, time, y)) {
         return true;
      } else {
         return (signal == 8 || signal == 7 || signal == 6 || signal == 11) && this.mechanisms.contains(cx, cz, time)
            ? true
            : (signal == 12 || signal == 11 || signal == 7 || signal == 8) && this.mobs.contains(cx, cz, time);
      }
   }

   private static boolean fireSensitive(String name) {
      return name == null
         ? false
         : name.endsWith("torch")
            || name.endsWith("lantern") && !name.equals("sea_lantern") && !name.equals("jack_o_lantern")
            || name.equals("ladder")
            || name.endsWith("_sign")
            || name.endsWith("_carpet")
            || name.endsWith("_button")
            || name.equals("lever")
            || name.endsWith("_pressure_plate")
            || name.endsWith("_banner")
            || name.endsWith("candle")
            || name.endsWith("cake")
            || name.equals("bell")
            || name.equals("iron_door")
            || name.equals("tripwire_hook");
   }

   void prune(long now) {
      this.explosions.prune(now);
      this.fire.prune(now);
      this.mechanisms.prune(now);
      this.mobs.prune(now);
   }

   void clear() {
      this.explosions.clear();
      this.fire.clear();
      this.mechanisms.clear();
      this.mobs.clear();
   }

   private static final class QuietMap {
      private final Map<Long, long[]> windows = new HashMap<>();

      private static long key(int cx, int cz) {
         return cx & 4294967295L | (long)cz << 32;
      }

      void add(int cx, int cz, long from, long until, int yMin, int yMax) {
         for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
               long key = key(cx + dx, cz + dz);
               long[] old = this.windows.get(key);
               if (old == null) {
                  if (this.windows.size() >= 8192) {
                     this.windows.clear();
                  }

                  this.windows.put(key, new long[]{from, until, yMin, yMax});
               } else {
                  if (from > old[1]) {
                     old[0] = from;
                     old[2] = yMin;
                     old[3] = yMax;
                  } else {
                     old[0] = Math.min(old[0], from);
                     old[2] = Math.min(old[2], (long)yMin);
                     old[3] = Math.max(old[3], (long)yMax);
                  }

                  old[1] = Math.max(old[1], until);
               }
            }
         }
      }

      boolean contains(int cx, int cz, long time) {
         long[] w = this.windows.get(key(cx, cz));
         return w != null && time >= w[0] && time <= w[1];
      }

      boolean contains(int cx, int cz, long time, int y) {
         long[] w = this.windows.get(key(cx, cz));
         return w != null && time >= w[0] && time <= w[1] && y >= w[2] && y <= w[3];
      }

      void prune(long now) {
         this.windows.entrySet().removeIf(e -> e.getValue()[1] < now - 60000L);
      }

      void clear() {
         this.windows.clear();
      }
   }
}
