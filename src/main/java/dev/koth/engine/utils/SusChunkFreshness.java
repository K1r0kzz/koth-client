package dev.koth.engine.utils;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiFunction;

final class SusChunkFreshness {
   private static final long GRACE_MS = 45000L;
   private static final int LIMIT = 4096;
   private final Map<Long, SusChunkFreshness.Seen> chunks = new HashMap<>();
   private final Map<Long, Long> grace = new HashMap<>();

   private static long key(int x, int z) {
      return x & 4294967295L | (long)z << 32;
   }

   void observe(int x, int z, Object identity, long now) {
      this.observe(x, z, identity, now, null);
   }

   void observe(int x, int z, Object identity, long now, BiFunction<Integer, Integer, Object> lookup) {
      if (identity != null) {
         long key = key(x, z);
         SusChunkFreshness.Seen seen = this.chunks.get(key);
         if (seen == null || seen.identity().get() != identity) {
            if (seen == null && this.chunks.size() >= 4096) {
               if (lookup != null) {
                  this.prune(lookup);
               }

               if (this.chunks.size() >= 4096) {
                  this.chunks.clear();
               }
            }

            this.chunks.put(key, new SusChunkFreshness.Seen(new WeakReference<>(identity)));
            this.grace.merge(key, now + 45000L, Math::max);
         }
      }
   }

   void prune(BiFunction<Integer, Integer, Object> lookup) {
      this.chunks.entrySet().removeIf(entry -> {
         long key = entry.getKey();
         Object identity = entry.getValue().identity().get();
         return identity == null || lookup.apply((int)key, (int)(key >>> 32)) != identity;
      });
   }

   boolean suppress(int x, int z, long eventTime) {
      Long until = this.grace.get(key(x, z));
      return until != null && eventTime <= until;
   }

   void pruneGrace(long now) {
      this.grace.values().removeIf(until -> until < now);
   }

   void clear() {
      this.chunks.clear();
      this.grace.clear();
   }

   static boolean relevant(int kind, String detail) {
      if (kind >= 8 && kind <= 14) {
         return true;
      } else {
         return kind == 0
            ? detail.indexOf(46) < 0 && detail.contains("barrel")
            : kind == 2 && detail.indexOf(46) < 0 && (detail.contains("door") || detail.contains("gate"));
      }
   }

   private record Seen(WeakReference<Object> identity) {
   }
}
