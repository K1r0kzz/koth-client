package dev.koth.engine.utils;

import java.util.HashMap;
import java.util.Map;

public final class SusGrowthBaseline {
   private static final int MAX_CHUNKS = 16384;
   private final int[] jumps;
   private final Map<Long, int[]> chunks = new HashMap<>();

   public SusGrowthBaseline(int... jumps) {
      this.jumps = (int[])jumps.clone();
   }

   public void clear() {
      this.chunks.clear();
   }

   public void prune(int centerX, int centerZ, int radius) {
      this.chunks.keySet().removeIf(key -> Math.max(Math.abs((long)((int)key.longValue()) - centerX), Math.abs((long)((int)(key >> 32)) - centerZ)) > radius);
   }

   public int[] observe(int chunkX, int chunkZ, int chunkIdentity, int[] counts) {
      int size = this.jumps.length;
      int[] growth = new int[size];
      long key = chunkX & 4294967295L | (long)chunkZ << 32;
      int[] entry = this.chunks.get(key);
      if (entry == null) {
         if (this.chunks.size() >= 16384) {
            this.chunks.clear();
         }

         entry = new int[1 + 2 * size];
         entry[0] = chunkIdentity;

         for (int i = 0; i < size; i++) {
            int count = i < counts.length ? counts[i] : 0;
            entry[1 + i] = count;
            entry[1 + size + i] = count;
            if (this.jumps[i] == -1) {
               growth[i] = count;
            }
         }

         this.chunks.put(key, entry);
         return growth;
      } else {
         boolean sameChunk = entry[0] == chunkIdentity;
         entry[0] = chunkIdentity;

         for (int ix = 0; ix < size; ix++) {
            int count = ix < counts.length ? counts[ix] : 0;
            if (this.jumps[ix] == -1) {
               growth[ix] = count;
            } else {
               int baseline = entry[1 + ix];
               int previous = entry[1 + size + ix];
               if (sameChunk && count - previous > this.jumps[ix]) {
                  baseline = count - Math.max(0, previous - baseline);
               }

               entry[1 + ix] = baseline;
               entry[1 + size + ix] = count;
               growth[ix] = Math.max(0, count - baseline);
            }
         }

         return growth;
      }
   }
}
