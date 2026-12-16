package dev.koth.engine.utils;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Map;

final class SusLiveFindAdmissionPolicy {
   static final long CHUNK_COOLDOWN_MS = 600000L;
   static final long FRESH_WINDOW_MS = 60000L;
   static final int MAX_FRESH_PER_WINDOW = 3;
   static final int MAX_VISITED_CHUNKS = 4096;
   private final Map<Long, Long> admittedAt = new HashMap<>();
   private final LinkedHashSet<Long> visited = new LinkedHashSet<>();
   private final ArrayDeque<Long> freshAdmissionTimes = new ArrayDeque<>();
   private long lastCooldownPrune = Long.MIN_VALUE;

   boolean coolingDown(int chunkX, int chunkZ, long now) {
      this.pruneCooldowns(now);
      Long admitted = this.admittedAt.get(key(chunkX, chunkZ));
      return admitted != null && (now < admitted || now - admitted < 600000L);
   }

   SusLiveFindAdmissionPolicy.Freshness classify(int chunkX, int chunkZ, long now) {
      while (!this.freshAdmissionTimes.isEmpty()) {
         long first = this.freshAdmissionTimes.peekFirst();
         if (now >= first && now - first >= 60000L) {
            this.freshAdmissionTimes.removeFirst();
            continue;
         }
         break;
      }

      for (int dx = -2; dx <= 2; dx++) {
         for (int dz = -2; dz <= 2; dz++) {
            if (this.visited.contains(key(chunkX + dx, chunkZ + dz))) {
               return SusLiveFindAdmissionPolicy.Freshness.NEARBY;
            }
         }
      }

      return this.freshAdmissionTimes.size() >= 3 ? SusLiveFindAdmissionPolicy.Freshness.RATE_LIMITED : SusLiveFindAdmissionPolicy.Freshness.FRESH;
   }

   void recordAdmission(int chunkX, int chunkZ, long now, SusLiveFindAdmissionPolicy.Freshness freshness) {
      if (freshness == SusLiveFindAdmissionPolicy.Freshness.RATE_LIMITED) {
         throw new IllegalArgumentException("rate-limited candidate cannot be admitted");
      } else {
         long key = key(chunkX, chunkZ);
         this.admittedAt.put(key, now);
         if (this.visited.add(key) && this.visited.size() > 4096) {
            Iterator<Long> iterator = this.visited.iterator();
            iterator.next();
            iterator.remove();
         }

         if (freshness == SusLiveFindAdmissionPolicy.Freshness.FRESH) {
            this.freshAdmissionTimes.addLast(now);
         }
      }
   }

   private void pruneCooldowns(long now) {
      if (this.lastCooldownPrune == Long.MIN_VALUE || now < this.lastCooldownPrune || now - this.lastCooldownPrune >= 5000L) {
         this.lastCooldownPrune = now;
         this.admittedAt.entrySet().removeIf(entry -> now >= entry.getValue() && now - entry.getValue() > 600000L);
      }
   }

   void clear() {
      this.admittedAt.clear();
      this.visited.clear();
      this.freshAdmissionTimes.clear();
      this.lastCooldownPrune = Long.MIN_VALUE;
   }

   private static long key(int x, int z) {
      return x & 4294967295L | (long)z << 32;
   }

   static enum Freshness {
      FRESH,
      NEARBY,
      RATE_LIMITED;
   }
}
