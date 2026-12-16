package dev.koth.engine.utils;

import java.util.HashMap;
import java.util.Map;

final class SusSyntheticZoneCache {
   private final int maxEntries;
   private final int maxAnalysesPerTick;
   private final Map<Long, SusSyntheticZoneCache.Entry> entries = new HashMap<>();
   private Object world;
   private long gameTime = Long.MIN_VALUE;
   private int analysesThisTick;

   SusSyntheticZoneCache(int maxEntries, int maxAnalysesPerTick) {
      if (maxEntries > 0 && maxAnalysesPerTick > 0) {
         this.maxEntries = maxEntries;
         this.maxAnalysesPerTick = maxAnalysesPerTick;
      } else {
         throw new IllegalArgumentException("limits must be positive");
      }
   }

   Integer get(Object world, long key, Object chunk) {
      this.bindWorld(world);
      SusSyntheticZoneCache.Entry entry = this.entries.get(key);
      return entry != null && entry.chunk() == chunk ? entry.flags() : null;
   }

   boolean tryAcquireAnalysis(Object world, long tick) {
      this.bindWorld(world);
      if (this.gameTime != tick) {
         this.gameTime = tick;
         this.analysesThisTick = 0;
      }

      if (this.analysesThisTick >= this.maxAnalysesPerTick) {
         return false;
      } else {
         this.analysesThisTick++;
         return true;
      }
   }

   void put(Object world, long key, Object chunk, int flags) {
      this.bindWorld(world);
      if (!this.entries.containsKey(key) && this.entries.size() >= this.maxEntries) {
         this.entries.clear();
      }

      this.entries.put(key, new SusSyntheticZoneCache.Entry(chunk, flags));
   }

   void invalidate(Object world, long key) {
      if (world == this.world) {
         this.entries.remove(key);
      }
   }

   boolean isBoundTo(Object world) {
      return world == this.world;
   }

   int size() {
      return this.entries.size();
   }

   void clear() {
      this.entries.clear();
      this.world = null;
      this.gameTime = Long.MIN_VALUE;
      this.analysesThisTick = 0;
   }

   private void bindWorld(Object world) {
      if (this.world != world) {
         this.entries.clear();
         this.world = world;
         this.gameTime = Long.MIN_VALUE;
         this.analysesThisTick = 0;
      }
   }

   private record Entry(Object chunk, int flags) {
   }
}
