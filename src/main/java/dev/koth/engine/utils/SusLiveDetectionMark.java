package dev.koth.engine.utils;

import java.util.List;

public record SusLiveDetectionMark(
   long packedChunkPos, int chunkX, int chunkZ, int minY, int maxY, float score, double centerX, double centerZ, List<SusLiveChunkState.Position> positions
) {
   public static SusLiveDetectionMark from(SusLiveTracker.Find find) {
      int chunkX = find.chunkX();
      int chunkZ = find.chunkZ();
      long key = chunkX & 4294967295L | (long)chunkZ << 32;
      SusLiveChunkState.SpatialSnapshot spatial = find.spatial();
      return new SusLiveDetectionMark(
         key, chunkX, chunkZ, spatial.minY(), spatial.maxY(), find.score(), spatial.centerX(), spatial.centerZ(), spatial.positions()
      );
   }

   public int roundedScore() {
      return Math.round(this.score);
   }
}
