package dev.koth.engine.utils;

import java.util.HashMap;
import java.util.Map;

final class SusMobMotionTracker {
   private static final int MAX_TRACKS = 4096;
   private final Map<Integer, SusMobMotionTracker.Track> tracks = new HashMap<>();

   boolean observe(int id, double x, double y, double z, long now, int pcx, int pcz, int simulationDistance) {
      SusMobMotionTracker.Track track = this.tracks.get(id);
      int cx = (int)Math.floor(x) >> 4;
      int cz = (int)Math.floor(z) >> 4;
      if (Math.max(Math.abs(cx - pcx), Math.abs(cz - pcz)) <= simulationDistance + 2) {
         this.tracks.remove(id);
         return false;
      } else if (track != null && now - track.lastSeen <= 2500L && Math.max(Math.abs(pcx - track.playerChunkX), Math.abs(pcz - track.playerChunkZ)) <= 1) {
         track.lastSeen = now;
         if (now - track.baselineTime < 2000L) {
            return false;
         } else {
            double dx = x - track.x;
            double dy = y - track.y;
            double dz = z - track.z;
            if (dx * dx + dy * dy + dz * dz < 2.25) {
               return false;
            } else {
               track.reset(x, y, z, now, pcx, pcz);
               return true;
            }
         }
      } else {
         if (track == null) {
            if (this.tracks.size() >= 4096) {
               return false;
            }

            track = new SusMobMotionTracker.Track();
            this.tracks.put(id, track);
         }

         track.reset(x, y, z, now, pcx, pcz);
         return false;
      }
   }

   void prune(long now) {
      this.tracks.entrySet().removeIf(entry -> now - entry.getValue().lastSeen > 15000L);
   }

   void clear() {
      this.tracks.clear();
   }

   int size() {
      return this.tracks.size();
   }

   private static final class Track {
      double x;
      double y;
      double z;
      long baselineTime;
      long lastSeen;
      int playerChunkX;
      int playerChunkZ;

      void reset(double x, double y, double z, long now, int pcx, int pcz) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.baselineTime = this.lastSeen = now;
         this.playerChunkX = pcx;
         this.playerChunkZ = pcz;
      }
   }
}
