package dev.koth.engine.utils;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public final class BloodhoundBlockMarkers {
   private final Map<BloodhoundBlockMarkers.Key, Long> markers = new HashMap<>();
   private final Map<BloodhoundBlockMarkers.Key, BloodhoundBlockMarkers.Actor> actors = new HashMap<>();

   public synchronized void record(int x, int y, int z, boolean placed, long now) {
      if (this.markers.size() >= 8192) {
         this.markers.values().removeIf(time -> now < time || now - time > 5000L);
         if (this.markers.size() >= 8192) {
            this.markers.clear();
         }
      }

      this.markers.put(new BloodhoundBlockMarkers.Key(x, y, z, placed), now);
   }

   public synchronized boolean recent(int x, int y, int z, boolean placed, long now) {
      Long time = this.markers.get(new BloodhoundBlockMarkers.Key(x, y, z, placed));
      return time != null && now >= time && now - time <= 1500L;
   }

   public synchronized void recordProgress(int x, int y, int z, int entityId, long now) {
      this.record(x, y, z, false, now);
      if (this.actors.size() >= 8192) {
         this.actors.values().removeIf(actor -> now < actor.time || now - actor.time > 5000L);
         if (this.actors.size() >= 8192) {
            this.actors.clear();
         }
      }

      this.actors.put(new BloodhoundBlockMarkers.Key(x, y, z, false), new BloodhoundBlockMarkers.Actor(entityId, now));
   }

   public synchronized int[] recentActors(int x, int y, int z, long now) {
      int[] result = new int[3];
      int count = 0;

      for (int dy = -1; dy <= 1; dy++) {
         BloodhoundBlockMarkers.Actor actor = this.actors.get(new BloodhoundBlockMarkers.Key(x, y + dy, z, false));
         if (actor != null && now >= actor.time && now - actor.time <= 3000L) {
            result[count++] = actor.id;
         }
      }

      return Arrays.copyOf(result, count);
   }

   public synchronized void clear() {
      this.markers.clear();
      this.actors.clear();
   }

   private record Actor(int id, long time) {
   }

   private record Key(int x, int y, int z, boolean placed) {
   }
}
