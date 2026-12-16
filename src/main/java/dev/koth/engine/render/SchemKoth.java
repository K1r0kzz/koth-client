package dev.koth.engine.render;

import net.minecraft.client.render.BlockRenderLayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

final class SchemKoth implements AutoCloseable {
   BufferGpu kothSchemOverlay;
   int visitedChunkCount;
   final int matrixStackValue;
   int bufferCloseValue;
   int[] intArray;
   BufferGpu kothSchemGhostChest;
   BufferGpu kothSchemOutline;
   double distanceSq;
   final long longValue;
   private static final int[] schemKothTable = new int[0];
   long[] longArray;
   int chunkArrayCount;
   final int arrayHashValue;
   int[] hashOpenTable = schemKothTable;
   final int schemKothValue;
   boolean fmsRebuildActive;
   byte[] unpackExtraTable;
   private static final byte[] table = new byte[0];
   int fmsRebuildCount;
   boolean chunkArrayActive;
   boolean hashOpenActive;
   final Box box;
   final BufferGpu[] transformsDynamicBufferGpus;
   int schemKothCount;
   static final long[] chunkArrayTable = new long[0];
   int chunkArrayRebuiltCount;
   int arrayHashCount;

   BufferGpu getSchemOverlay() {
      if (this.kothSchemOverlay == null) {
         this.kothSchemOverlay = new BufferGpu("koth_schem_overlay");
      }

      return this.kothSchemOverlay;
   }

   double getAmount(double schemKothValue, double schemKothValue2, double schemKothValue3) {
      double schemKothFactor = this.schemKothValue + 8.0 - schemKothValue;
      double schemKothFactor2 = this.matrixStackValue + 8.0 - schemKothValue2;
      double schemKothFactor3 = this.arrayHashValue + 8.0 - schemKothValue3;
      return schemKothFactor * schemKothFactor + schemKothFactor2 * schemKothFactor2 + schemKothFactor3 * schemKothFactor3;
   }

   @Override
   public void close() {
      for (int i = 0; i < this.transformsDynamicBufferGpus.length; i++) {
         if (this.transformsDynamicBufferGpus[i] != null) {
            this.transformsDynamicBufferGpus[i].close();
            this.transformsDynamicBufferGpus[i] = null;
         }
      }

      if (this.kothSchemGhostChest != null) {
         this.kothSchemGhostChest.close();
         this.kothSchemGhostChest = null;
      }

      if (this.kothSchemOverlay != null) {
         this.kothSchemOverlay.close();
         this.kothSchemOverlay = null;
      }

      if (this.kothSchemOutline != null) {
         this.kothSchemOutline.close();
         this.kothSchemOutline = null;
      }
   }

   BufferGpu getGhostSchem() {
      if (this.kothSchemGhostChest == null) {
         this.kothSchemGhostChest = new BufferGpu("koth_schem_ghost_chest");
      }

      return this.kothSchemGhostChest;
   }

   BufferGpu getGpusTransforms(BlockRenderLayer blockRenderLayer) {
      int ordinal = blockRenderLayer.ordinal();
      BufferGpu gpusTransforms = this.transformsDynamicBufferGpus[ordinal];
      if (gpusTransforms == null) {
         gpusTransforms = new BufferGpu("koth_schem_ghost_" + blockRenderLayer.getName());
         this.transformsDynamicBufferGpus[ordinal] = gpusTransforms;
      }

      return gpusTransforms;
   }

   SchemKoth(long longValue, int value, int value2, int value3) {
      this.unpackExtraTable = table;
      this.intArray = schemKothTable;
      this.longArray = chunkArrayTable;
      this.hashOpenActive = true;
      this.transformsDynamicBufferGpus = new BufferGpu[BlockRenderLayer.values().length];
      this.longValue = longValue;
      this.schemKothValue = value;
      this.matrixStackValue = value2;
      this.arrayHashValue = value3;
      this.box = new Box(value, value2, value3, value + 16, value2 + 16, value3 + 16);
   }

   static long getTime(int schemKothValue, int schemKothValue2, int schemKothValue3) {
      return BlockPos.asLong(schemKothValue >> 4, schemKothValue2 >> 4, schemKothValue3 >> 4);
   }

   boolean isSchemKoth() {
      for (BufferGpu bufferGpu : this.transformsDynamicBufferGpus) {
         if (bufferGpu != null && !bufferGpu.isBuffer()) {
            return false;
         }
      }

      return this.kothSchemGhostChest != null && !this.kothSchemGhostChest.isBuffer()
         ? false
         : (this.kothSchemOverlay == null || this.kothSchemOverlay.isBuffer()) && (this.kothSchemOutline == null || this.kothSchemOutline.isBuffer());
   }

   BufferGpu getSchemOutline() {
      if (this.kothSchemOutline == null) {
         this.kothSchemOutline = new BufferGpu("koth_schem_outline");
      }

      return this.kothSchemOutline;
   }
}
