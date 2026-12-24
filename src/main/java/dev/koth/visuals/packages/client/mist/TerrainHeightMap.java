package dev.koth.visuals.packages.client.mist;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Comparator;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.Heightmap.Type;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import dev.koth.visuals.annotations.Nullable;

final class TerrainHeightMap {
   static final int SIZE = 512;
   static final int CHUNKS = 32;
   static final int BELOW = 100;
   private static final int REBASE = 40;
   private static final int NEW_PER_FRAME = 40;
   private static final float AGAIN_PER_SECOND = 1440.0F;
   private static final float NEAR_PER_SECOND = 360.0F;
   private static final int AGAIN_MAX = 96;
   private static final int NEAR = 3;
   private static final int[] SPIRAL = spiral();
   private final short[] ground = new short[262144];
   private final short[] canopy = new short[262144];
   private final byte[] flags = new byte[262144];
   static final byte KNOWN = 1;
   static final byte WATER = 2;
   private final long[] slotChunk = new long[1024];
   private final long[] slotHash = new long[1024];
   private static final long EMPTY = Long.MIN_VALUE;
   @Nullable
   private ClientWorld level;
   private int base = Integer.MIN_VALUE;
   private int cursor;
   private int nearCursor;
   private float owed;
   private float nearOwed;
   private int heldX = Integer.MIN_VALUE;
   private int heldZ;
   private final int[] dirty = new int[1024];
   private int dirtyCount;
   private boolean allDirty = true;
   private float regional = 64.0F;
   private boolean regionalKnown;

   TerrainHeightMap() {
      Arrays.fill(this.slotChunk, Long.MIN_VALUE);
   }

   int base() {
      return this.base;
   }

   float regionalGround() {
      return this.regional;
   }

   boolean allDirty() {
      return this.allDirty;
   }

   int dirtyCount() {
      return this.dirtyCount;
   }

   int dirty(int dirtyIndex) {
      return this.dirty[dirtyIndex];
   }

   void uploaded() {
      this.allDirty = false;
      this.dirtyCount = 0;
   }

   void forget() {
      this.level = null;
      Arrays.fill(this.slotChunk, Long.MIN_VALUE);
      Arrays.fill(this.flags, (byte)0);
      this.allDirty = true;
      this.dirtyCount = 0;
      this.regionalKnown = false;
      this.heldX = Integer.MIN_VALUE;
   }

   void update(ClientWorld world, double camX, double camY, double camZ, float deltaNow) {
      if (world != this.level) {
         this.forget();
         this.level = world;
      }

      int regional = this.regionalKnown ? Math.round(this.regional) : (int)Math.floor(camY);
      if (this.base == Integer.MIN_VALUE || Math.abs(regional - (this.base + 100)) > 40) {
         this.base = regional - 100;
         this.allDirty = true;
      }

      int heldX = (int)Math.floor(camX) >> 4;
      int heldZ = (int)Math.floor(camZ) >> 4;
      if (heldX != this.heldX || heldZ != this.heldZ) {
         int count = 0;

         for (int i = 0; i < SPIRAL.length && count < 40; i++) {
            int chunkX = heldX + unpackX(SPIRAL[i]);
            int chunkZ = heldZ + unpackZ(SPIRAL[i]);
            int slot = slot(chunkX, chunkZ);
            long time = ChunkPos.toLong(chunkX, chunkZ);
            if (this.slotChunk[slot] != time) {
               this.read(world, chunkX, chunkZ, slot, time, true);
               count++;
            }
         }

         if (count < 40) {
            this.heldX = heldX;
            this.heldZ = heldZ;
         }
      }

      for (this.owed = Math.min(this.owed + deltaNow * 1440.0F, 96.0F); this.owed >= 1.0F; this.owed--) {
         this.cursor = (this.cursor + 1) % SPIRAL.length;
         this.again(world, heldX + unpackX(SPIRAL[this.cursor]), heldZ + unpackZ(SPIRAL[this.cursor]));
      }

      int side = 49;

      for (this.nearOwed = Math.min(this.nearOwed + deltaNow * 360.0F, 96.0F); this.nearOwed >= 1.0F; this.nearOwed--) {
         this.nearCursor = (this.nearCursor + 1) % side;
         this.again(world, heldX + unpackX(SPIRAL[this.nearCursor]), heldZ + unpackZ(SPIRAL[this.nearCursor]));
      }

      this.regional(camX, camZ);
   }

   private void again(ClientWorld world, int heldX, int heldZ) {
      int slotChunkIndex = slot(heldX, heldZ);
      long time = ChunkPos.toLong(heldX, heldZ);
      this.read(world, heldX, heldZ, slotChunkIndex, time, this.slotChunk[slotChunkIndex] != time);
   }

   private void read(ClientWorld world, int chunkX, int chunkZ, int slot, long time, boolean shouldFloorMod) {
      WorldChunk chunk = world.getChunkManager().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
      if (chunk == null) {
         if (shouldFloorMod || this.slotHash[slot] != 0L) {
            this.slotChunk[slot] = time;
            this.slotHash[slot] = 0L;
            int floorMod = Math.floorMod(chunkX, 32) * 16;
            int readFloorMod = Math.floorMod(chunkZ, 32) * 16;

            for (int i = 0; i < 16; i++) {
               Arrays.fill(this.flags, (readFloorMod + i) * 512 + floorMod, (readFloorMod + i) * 512 + floorMod + 16, (byte)0);
            }

            this.markDirty(slot);
         }
      } else {
         Heightmap heightmap = chunk.getHeightmap(Type.MOTION_BLOCKING_NO_LEAVES);
         Heightmap readHeightmap = chunk.getHeightmap(Type.MOTION_BLOCKING);
         long hash = hash(heightmap.asLongArray(), readHeightmap.asLongArray());
         if (shouldFloorMod || this.slotChunk[slot] != time || this.slotHash[slot] != hash) {
            this.slotChunk[slot] = time;
            this.slotHash[slot] = hash;
            int floorMod = Math.floorMod(chunkX, 32) * 16;
            int readFloorMod = Math.floorMod(chunkZ, 32) * 16;
            ChunkSection[] sectionArray = chunk.getSectionArray();
            int bottomY = chunk.getBottomY();

            for (int j = 0; j < 16; j++) {
               for (int k = 0; k < 16; k++) {
                  int maxBottomY = heightmap.get(k, j);
                  int surface = readHeightmap.get(k, j);
                  int otherFloorMod = (readFloorMod + j) * 512 + floorMod + k;
                  this.ground[otherFloorMod] = (short)maxBottomY;
                  this.canopy[otherFloorMod] = (short)Math.max(maxBottomY, surface);
                  int flagBits = 1;
                  int sectionArrayIndex = maxBottomY - 1 - bottomY >> 4;
                  if (maxBottomY > bottomY && sectionArrayIndex >= 0 && sectionArrayIndex < sectionArray.length) {
                     ChunkSection chunkSection = sectionArray[sectionArrayIndex];
                     if (!chunkSection.isEmpty() && !chunkSection.getFluidState(k, maxBottomY - 1 & 15, j).isEmpty()) {
                        flagBits = (byte)(flagBits | 2);
                     }
                  }

                  this.flags[otherFloorMod] = (byte) flagBits;
               }
            }

            this.markDirty(slot);
         }
      }
   }

   private void markDirty(int slot) {
      if (!this.allDirty) {
         for (int i = 0; i < this.dirtyCount; i++) {
            if (this.dirty[i] == slot) {
               return;
            }
         }

         this.dirty[this.dirtyCount++] = slot;
      }
   }

   private void regional(double camX, double camZ) {
      int endCamX = (int)Math.floor(camX);
      int endCamZ = (int)Math.floor(camZ);
      double total = 0.0;
      int count = 0;

      for (int i = -24; i <= 24; i += 3) {
         for (int j = -24; j <= 24; j += 3) {
            int floorMod = Math.floorMod(endCamZ + i, 512) * 512 + Math.floorMod(endCamX + j, 512);
            if ((this.flags[floorMod] & 1) != 0) {
               total += this.ground[floorMod];
               count++;
            }
         }
      }

      if (count > 0) {
         float regional = (float)(total / count);
         this.regional = this.regionalKnown ? this.regional + (regional - this.regional) * 0.05F : regional;
         this.regionalKnown = true;
      }
   }

   void encode(int dirtyIndex, ByteBuffer regionBuffer) {
      int encodeDirtyIndex = dirtyIndex % 32 * 16;
      int otherDirtyIndex = dirtyIndex / 32 * 16;

      for (int i = 0; i < 16; i++) {
         this.encodeRow((otherDirtyIndex + i) * 512 + encodeDirtyIndex, 16, regionBuffer);
      }
   }

   void encodeRow(int dirtyIndex, int rows, ByteBuffer wholeBuffer) {
      for (int i = dirtyIndex; i < dirtyIndex + rows; i++) {
         byte data = this.flags[i];
         boolean shouldRelative = (data & 1) != 0;
         wholeBuffer.put((byte)(shouldRelative ? relative(this.ground[i], this.base) : 0));
         wholeBuffer.put((byte)(shouldRelative ? relative(this.canopy[i], this.base) : 0));
         wholeBuffer.put((byte)((data & 2) != 0 ? 255 : 0));
         wholeBuffer.put((byte)(shouldRelative ? 255 : 0));
      }
   }

   static int relative(int height, int base) {
      return Math.clamp((long)(height - base), 0, 255);
   }

   static int slot(int chunkX, int chunkZ) {
      return Math.floorMod(chunkX, 32) + Math.floorMod(chunkZ, 32) * 32;
   }

   private static long hash(long[] longArray, long[] hashLongArray) {
      long time = -3750763034362895579L;

      for (long first : longArray) {
         time = (time ^ first) * 1099511628211L;
      }

      for (long second : hashLongArray) {
         time = (time ^ second) * 1099511628211L;
      }

      return time == 0L ? 1L : time;
   }

   private static int[] spiral() {
      int radius = 16;
      Integer[] numbers = new Integer[1024];
      int count = 0;

      for (int j = -radius; j < radius; j++) {
         for (int k = -radius; k < radius; k++) {
            numbers[count++] = pack(k, j);
         }
      }

      Arrays.sort(numbers, Comparator.comparingInt(number -> {
         int endUnpackX = unpackX(number);
         int endUnpackZ = unpackZ(number);
         return endUnpackX * endUnpackX + endUnpackZ * endUnpackZ;
      }));
      int[] spiral = new int[numbers.length];

      for (int i = 0; i < numbers.length; i++) {
         spiral[i] = numbers[i];
      }

      return spiral;
   }

   private static int pack(int k, int j) {
      return k + 128 << 8 | j + 128;
   }

   static int unpackX(int packed) {
      return (packed >> 8) - 128;
   }

   static int unpackZ(int packed) {
      return (packed & 0xFF) - 128;
   }
}
