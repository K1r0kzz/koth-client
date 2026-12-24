package dev.koth.visuals.packages.client.mist;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Comparator;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkNibbleArray;
import net.minecraft.world.chunk.light.ChunkLightingView;
import dev.koth.visuals.annotations.Nullable;

final class LightAtlas {
   static final int CELLS = 64;
   static final int LAYERS = 32;
   static final int TILE = 66;
   static final int TILES_X = 8;
   static final int TILES_Y = 4;
   static final int WIDTH = 528;
   static final int HEIGHT = 264;
   private static final int SECTIONS = 8;
   private static final int SECTIONS_UP = 4;
   private static final int NEW_PER_FRAME = 24;
   private static final int AGAIN_MAX = 48;
   private static final float AGAIN_PER_SECOND = 720.0F;
   final byte[] atlas = new byte[139392];
   private final long[] slotSection = new long[256];
   private final long[] slotHash = new long[256];
   private static final long EMPTY = Long.MIN_VALUE;
   private int originX;
   private int originY;
   private int originZ;
   private int lit;
   private boolean changed = true;
   private int cursor;
   private float owed;
   @Nullable
   private Object level;
   private static final int[] ORDER = order();

   LightAtlas() {
      Arrays.fill(this.slotSection, Long.MIN_VALUE);
   }

   void forget() {
      this.level = null;
      Arrays.fill(this.slotSection, Long.MIN_VALUE);
      Arrays.fill(this.atlas, (byte)0);
      this.lit = 0;
      this.changed = true;
   }

   boolean takeChanged() {
      boolean wasChanged = this.changed;
      this.changed = false;
      return wasChanged;
   }

   boolean any() {
      return this.lit > 0;
   }

   int cellX() {
      return this.originX * 8;
   }

   int cellY() {
      return this.originY * 8;
   }

   int cellZ() {
      return this.originZ * 8;
   }

   void update(ClientWorld world, double camX, double camY, double camZ, float deltaSeconds) {
      this.update(world, world.getLightingProvider().get(LightType.BLOCK), camX, camY, camZ, deltaSeconds);
   }

   void update(Object item, ChunkLightingView chunkLightingView, double camX, double camY, double camZ) {
      this.update(item, chunkLightingView, camX, camY, camZ, 0.016666668F);
   }

   void update(Object item, ChunkLightingView chunkLightingView, double camX, double camY, double camZ, float deltaSeconds) {
      if (item != this.level) {
         this.forget();
         this.level = item;
      }

      this.originX = origin(camX, 8);
      this.originY = origin(camY, 4);
      this.originZ = origin(camZ, 8);
      int newCount = 0;

      for (int i = 0; i < ORDER.length && newCount < 24; i++) {
         int sectionX = this.originX + (ORDER[i] & 0xFF);
         int sectionY = this.originY + (ORDER[i] >> 8 & 0xFF);
         int sectionZ = this.originZ + (ORDER[i] >> 16);
         int slotIndex = slot(sectionX, sectionY, sectionZ);
         long sectionKey = ChunkSectionPos.asLong(sectionX, sectionY, sectionZ);
         if (this.slotSection[slotIndex] != sectionKey) {
            this.read(chunkLightingView, sectionX, sectionY, sectionZ, slotIndex, sectionKey, true);
            newCount++;
         }
      }

      for (this.owed = Math.min(this.owed + deltaSeconds * 720.0F, 48.0F); this.owed >= 1.0F; this.owed--) {
         this.cursor = (this.cursor + 1) % ORDER.length;
         int sectionX = this.originX + (ORDER[this.cursor] & 0xFF);
         int sectionY = this.originY + (ORDER[this.cursor] >> 8 & 0xFF);
         int sectionZ = this.originZ + (ORDER[this.cursor] >> 16);
         int slotIndex = slot(sectionX, sectionY, sectionZ);
         long sectionKey = ChunkSectionPos.asLong(sectionX, sectionY, sectionZ);
         this.read(chunkLightingView, sectionX, sectionY, sectionZ, slotIndex, sectionKey, this.slotSection[slotIndex] != sectionKey);
      }
   }

   private void read(ChunkLightingView chunkLightingView, int sectionX, int sectionY, int sectionZ, int slotIndex, long sectionKey, boolean force) {
      ChunkNibbleArray lightSection = chunkLightingView.getLightSection(ChunkSectionPos.from(sectionX, sectionY, sectionZ));
      int uniformLight = -1;
      byte[] nibbles = null;
      long contentHash;
      if (lightSection == null) {
         contentHash = 0L;
         uniformLight = 0;
      } else if (lightSection.isArrayUninitialized()) {
         uniformLight = lightSection.get(0, 0, 0);
         contentHash = uniformLight == 0 ? 0L : -7046029254386353131L * (uniformLight + 1);
      } else {
         nibbles = lightSection.asByteArray();
         contentHash = hash(nibbles);
      }

      boolean wasLit = this.slotSection[slotIndex] != Long.MIN_VALUE && this.slotHash[slotIndex] != 0L;
      if (force || this.slotSection[slotIndex] != sectionKey || this.slotHash[slotIndex] != contentHash) {
         this.slotSection[slotIndex] = sectionKey;
         this.slotHash[slotIndex] = contentHash;
         boolean isLit = contentHash != 0L;
         this.lit += (isLit ? 1 : 0) - (wasLit ? 1 : 0);
         if (isLit || wasLit) {
            for (int i = 0; i < 8; i++) {
               int layer = Math.floorMod(sectionY * 8 + i, 32);
               int tileX = layer % 8 * 66;
               int tileY = layer / 8 * 66;

               for (int j = 0; j < 8; j++) {
                  int localZ = Math.floorMod(sectionZ * 8 + j, 64);

                  for (int k = 0; k < 8; k++) {
                     int localX = Math.floorMod(sectionX * 8 + k, 64);
                     int lightSum;
                     if (nibbles == null) {
                        lightSum = uniformLight * 8;
                     } else {
                        lightSum = 0;

                        for (int index = 0; index < 2; index++) {
                           for (int count = 0; count < 2; count++) {
                              int voxelIndex = i * 2 + index << 8 | j * 2 + count << 4 | k * 2;
                              int packed = nibbles[voxelIndex >> 1] & 255;
                              lightSum += (packed & 15) + (packed >> 4);
                           }
                        }
                     }

                     byte lightValue = (byte)Math.min(255, Math.round(lightSum * 2.125F));
                     this.put(tileX, tileY, localX, localZ, lightValue);
                  }
               }
            }

            this.changed = true;
         }
      }
   }

   private void put(int tileX, int tileY, int localX, int localZ, byte lightValue) {
      this.atlas[(tileY + 1 + localZ) * 528 + tileX + 1 + localX] = lightValue;
      if (localX == 0) {
         this.atlas[(tileY + 1 + localZ) * 528 + tileX + 1 + 64] = lightValue;
      }

      if (localZ == 0) {
         this.atlas[(tileY + 1 + 64) * 528 + tileX + 1 + localX] = lightValue;
         if (localX == 0) {
            this.atlas[(tileY + 1 + 64) * 528 + tileX + 1 + 64] = lightValue;
         }
      }
   }

   void encode(ByteBuffer clear) {
      clear.put(this.atlas);
   }

   static int origin(double coordinate, int span) {
      int block = (int)Math.floor(coordinate);
      int section = ChunkSectionPos.getSectionCoord(block);
      return section - span / 2 + ((block & 15) >= 8 ? 1 : 0);
   }

   static int slot(int sectionX, int sectionY, int sectionZ) {
      return Math.floorMod(sectionX, 8) + Math.floorMod(sectionZ, 8) * 8 + Math.floorMod(sectionY, 4) * 8 * 8;
   }

   private static long hash(byte[] bytes) {
      long hashValue = -3750763034362895579L;

      for (int index = 0; index < bytes.length; index += 8) {
         long word = 0L;

         for (int i = 0; i < 8; i++) {
            word = word << 8 | bytes[index + i] & 255;
         }

         hashValue = (hashValue ^ word) * 1099511628211L;
      }

      return hashValue == 0L ? 1L : hashValue;
   }

   private static int[] order() {
      Integer[] numbers = new Integer[256];
      int index = 0;

      for (int i = 0; i < 4; i++) {
         for (int j = 0; j < 8; j++) {
            for (int k = 0; k < 8; k++) {
               numbers[index++] = k | i << 8 | j << 16;
            }
         }
      }

      Arrays.sort(numbers, Comparator.comparingDouble(encoded -> {
         double dx = (encoded & 0xFF) - 3.5;
         double dy = (encoded >> 8 & 0xFF) - 1.5;
         double dz = (encoded >> 16) - 3.5;
         return dx * dx + dy * dy * 4.0 + dz * dz;
      }));
      int[] ordered = new int[numbers.length];

      for (int orderedIndex = 0; orderedIndex < numbers.length; orderedIndex++) {
         ordered[orderedIndex] = numbers[orderedIndex];
      }

      return ordered;
   }
}
