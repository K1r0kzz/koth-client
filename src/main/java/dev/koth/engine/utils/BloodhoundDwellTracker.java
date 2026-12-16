package dev.koth.engine.utils;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class BloodhoundDwellTracker {
   private final Map<UUID, BloodhoundDwellTracker.Entry> entries = new HashMap<>();

   public BloodhoundDwellTracker.Hit observe(UUID id, int x, int y, int z, int depth, long now) {
      if (y <= 0 && (depth == Integer.MIN_VALUE || depth >= 4)) {
         BloodhoundDwellTracker.Entry e = this.entries.get(id);
         if (e == null) {
            if (this.entries.size() < 64) {
               this.entries.put(id, new BloodhoundDwellTracker.Entry(x, y, z, now));
            }

            return null;
         } else if (now >= e.last
            && now - e.last <= 10000L
            && Math.max(e.maxX, x) - Math.min(e.minX, x) <= 16
            && Math.max(e.maxY, y) - Math.min(e.minY, y) <= 16
            && Math.max(e.maxZ, z) - Math.min(e.minZ, z) <= 16) {
            e.minX = Math.min(e.minX, x);
            e.maxX = Math.max(e.maxX, x);
            e.minY = Math.min(e.minY, y);
            e.maxY = Math.max(e.maxY, y);
            e.minZ = Math.min(e.minZ, z);
            e.maxZ = Math.max(e.maxZ, z);
            e.lastX = x;
            e.lastZ = z;
            e.last = now;
            if (now - e.since >= 90000L && !e.straight() && (e.emitted == 0L || now - e.emitted >= 60000L)) {
               e.emitted = now;
               return new BloodhoundDwellTracker.Hit(
                  Math.floorDiv(e.minX + e.maxX, 2), Math.floorDiv(e.minY + e.maxY, 2), Math.floorDiv(e.minZ + e.maxZ, 2), e.since
               );
            } else {
               return null;
            }
         } else {
            e.reset(x, y, z, now);
            return null;
         }
      } else {
         this.entries.remove(id);
         return null;
      }
   }

   public void prune(long now) {
      this.entries.values().removeIf(e -> now < e.last || now - e.last > 10000L);
   }

   public void clear() {
      this.entries.clear();
   }

   private static final class Entry {
      int minX;
      int maxX;
      int minY;
      int maxY;
      int minZ;
      int maxZ;
      int startX;
      int startZ;
      int lastX;
      int lastZ;
      long since;
      long last;
      long emitted;

      Entry(int x, int y, int z, long now) {
         this.reset(x, y, z, now);
      }

      void reset(int x, int y, int z, long now) {
         this.minX = this.maxX = this.startX = this.lastX = x;
         this.minY = this.maxY = y;
         this.minZ = this.maxZ = this.startZ = this.lastZ = z;
         this.since = this.last = now;
         this.emitted = 0L;
      }

      boolean straight() {
         int dx = this.maxX - this.minX;
         int dz = this.maxZ - this.minZ;
         return this.maxY - this.minY <= 3
            && (dx >= 6 && dz <= 2 && Math.abs(this.lastX - this.startX) >= dx - 2 || dz >= 6 && dx <= 2 && Math.abs(this.lastZ - this.startZ) >= dz - 2);
      }
   }

   public record Hit(int x, int y, int z, long startedAt) {
   }
}
