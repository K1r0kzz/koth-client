package dev.koth.engine.utils;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public final class BloodhoundStationaryTracker {
   private final Map<UUID, BloodhoundStationaryTracker.Entry> entries = new LinkedHashMap<>(256, 0.75F, true);

   public boolean observe(UUID id, double x, double y, double z, long now) {
      BloodhoundStationaryTracker.Entry e = this.entries.get(id);
      if (e == null) {
         if (this.entries.size() >= 4096) {
            this.entries.remove(this.entries.keySet().iterator().next());
         }

         e = new BloodhoundStationaryTracker.Entry();
         e.x = e.lastX = x;
         e.y = e.lastY = y;
         e.z = e.lastZ = z;
         e.since = e.last = e.lastMovement = now;
         this.entries.put(id, e);
         return false;
      } else if (now <= e.last) {
         return now == e.last && now - e.since >= 60000L;
      } else {
         double dx = x - e.x;
         double dy = y - e.y;
         double dz = z - e.z;
         double mx = x - e.lastX;
         double my = y - e.lastY;
         double mz = z - e.lastZ;
         double elapsedTicks = Math.max(1.0, (now - e.last) / 50.0);
         if (now - e.last > 5000L || Math.sqrt(mx * mx + my * my + mz * mz) / elapsedTicks >= 0.05) {
            e.lastMovement = now;
         }

         e.lastX = x;
         e.lastY = y;
         e.lastZ = z;
         if (now - e.last > 5000L || dx * dx + dy * dy + dz * dz >= 0.36) {
            e.x = x;
            e.y = y;
            e.z = z;
            e.since = now;
         }

         e.last = now;
         return now - e.since >= 60000L;
      }
   }

   public boolean quietFor(UUID id, double x, double y, double z, long now, long duration) {
      this.observe(id, x, y, z, now);
      BloodhoundStationaryTracker.Entry entry = this.entries.get(id);
      return entry != null && now >= entry.lastMovement && now - entry.lastMovement >= duration;
   }

   public void prune(long now) {
      Iterator<BloodhoundStationaryTracker.Entry> it = this.entries.values().iterator();

      while (it.hasNext()) {
         BloodhoundStationaryTracker.Entry e = it.next();
         if (now < e.last || now - e.last > 15000L) {
            it.remove();
         }
      }
   }

   public void clear() {
      this.entries.clear();
   }

   private static final class Entry {
      double x;
      double y;
      double z;
      double lastX;
      double lastY;
      double lastZ;
      long since;
      long last;
      long lastMovement;
   }
}
