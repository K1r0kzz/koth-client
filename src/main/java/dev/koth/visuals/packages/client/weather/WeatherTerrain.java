package dev.koth.visuals.packages.client.weather;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import java.nio.ByteBuffer;
import java.util.Arrays;
import net.minecraft.client.texture.NativeImage.Format;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.world.Heightmap;
import net.minecraft.world.Heightmap.Type;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

final class WeatherTerrain {
   static final int SIZE = 1024;
   private static final int SLOTS = 64;
   private static final int REACH = 31;
   private static final int SLOT_BYTES = 1024;
   private static final int BIAS = 2048;
   private static final float READS_PER_SECOND = 2400.0F;
   private static final float NEAR_PER_SECOND = 15.0F;
   private static final int FILL_PER_FRAME = 160;
   private static final int KNOWN = 128;
   private static final int WATER = 64;
   private static final int LEAVES = 32;
   private static final int OTHER_FLUID = 16;
   private final long[] held = new long[4096];
   private final byte[][] texels = new byte[4096][];
   private final int[] visits = new int[4096];
   private final long[] heights = new long[4096];
   private final boolean[] dirty = new boolean[4096];
   private final int[] queue = new int[4096];
   private int queued;
   private final byte[] scratch = new byte[1024];
   private int[] spiral = new int[0];
   private int spiralReach = -1;
   private int cursor;
   private float reads;
   private float nearReads;
   private int lastChunkX;
   private int lastChunkZ;
   private int knownColumns;
   @Nullable
   private GpuTexture texture;
   @Nullable
   private GpuTextureView view;
   @Nullable
   private ByteBuffer upload;

   WeatherTerrain() {
      Arrays.fill(this.held, Long.MIN_VALUE);
   }

   @Nullable
   GpuTextureView view() {
      return this.view;
   }

   int knownColumns() {
      return this.knownColumns;
   }

   void clear() {
      Arrays.fill(this.held, Long.MIN_VALUE);
      Arrays.fill(this.visits, 0);
      Arrays.fill(this.dirty, false);
      this.queued = 0;
      this.cursor = 0;
      this.knownColumns = 0;
      if (this.texture != null) {
         this.texture.close();
         this.view.close();
         this.texture = null;
         this.view = null;
      }
   }

   void scan(ClientWorld world, int chunkX, int chunkZ, int reach, float deltaNow) {
      int effectiveReach = Math.min(reach + 1, 31);
      if (effectiveReach != this.spiralReach) {
         this.spiral(effectiveReach);
      }

      if (Math.abs(chunkX - this.lastChunkX) > 2 || Math.abs(chunkZ - this.lastChunkZ) > 2) {
         this.cursor = 0;
      }

      this.lastChunkX = chunkX;
      this.lastChunkZ = chunkZ;
      this.nearReads = Math.min(this.nearReads + deltaNow * 15.0F, 1.0F);
      if (this.nearReads >= 1.0F) {
         this.nearReads = 0.0F;

         for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
               this.read(world, chunkX + dx, chunkZ + dz);
            }
         }
      }

      int budget;
      if (this.knownColumns < 20736) {
         budget = 160;
      } else {
         this.reads = Math.min(this.reads + deltaNow * 2400.0F, 160.0F);
         budget = (int)this.reads;
         this.reads -= budget;
      }

      for (int i = 0; i < budget && this.spiral.length > 0; i++) {
         int packed = this.spiral[this.cursor];
         this.cursor = (this.cursor + 1) % this.spiral.length;
         this.read(world, chunkX + (short)(packed >> 16), chunkZ + (short)packed);
      }
   }

   void upload(GpuDevice device, CommandEncoder commandEncoder) {
      if (this.texture == null) {
         this.texture = device.createTexture(() -> "KOTH rain map", 13, TextureFormat.RGBA8, 1024, 1024, 1, 1);
         this.view = device.createTextureView(this.texture);
         commandEncoder.clearColorTexture(this.texture, 0);
         this.upload = this.upload == null ? MemoryUtil.memAlloc(1024) : this.upload;
         this.queued = 0;

         for (int i = 0; i < this.held.length; i++) {
            this.dirty[i] = this.held[i] != Long.MIN_VALUE;
            if (this.dirty[i]) {
               this.queue[this.queued++] = i;
            }
         }
      }

      for (int j = 0; j < this.queued; j++) {
         int slot = this.queue[j];
         this.dirty[slot] = false;
         ByteBuffer clear = this.upload.clear();
         if (this.held[slot] != Long.MIN_VALUE && this.texels[slot] != null) {
            clear.put(this.texels[slot]).flip();
         } else {
            MemoryUtil.memSet(MemoryUtil.memAddress0(clear), 0, 1024L);
         }

         commandEncoder.writeToTexture(this.texture, clear, Format.RGBA, 0, 0, slot % 64 * 16, slot / 64 * 16, 16, 16);
      }

      this.queued = 0;
   }

   void close() {
      this.clear();
      if (this.upload != null) {
         MemoryUtil.memFree(this.upload);
         this.upload = null;
      }
   }

   private void read(ClientWorld world, int chunkX, int chunkZ) {
      int slot = (chunkX & 63) + (chunkZ & 63) * 64;
      long key = (long)chunkX << 32 | chunkZ & 4294967295L;
      WorldChunk chunk = world.getChunkManager().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
      if (chunk != null && !chunk.isEmpty()) {
         boolean stale = this.held[slot] != key;
         byte[] cached = stale ? null : this.texels[slot];
         boolean refresh = stale || (this.visits[slot]++ & 15) == 0;
         Heightmap motionBlocking = heightmap(chunk, Type.MOTION_BLOCKING);
         Heightmap noLeaves = heightmap(chunk, Type.MOTION_BLOCKING_NO_LEAVES);
         long digest = hash(motionBlocking.asLongArray(), noLeaves.asLongArray());
         if (refresh || this.heights[slot] != digest) {
            this.heights[slot] = digest;
            int quadrant = chunkX >> 6 & 3 | (chunkZ >> 6 & 3) << 2;
            byte[] buffer = this.scratch;
            boolean changed = stale;

            for (int i = 0; i < 16; i++) {
               for (int j = 0; j < 16; j++) {
                  int offset = (i * 16 + j) * 4;
                  int height = motionBlocking.get(j, i);
                  int noLeavesHeight = noLeaves.get(j, i);
                  int heightBits = Math.clamp((long)(height + 2048), 0, 4095);
                  int noLeavesBits = Math.clamp((long)(noLeavesHeight + 2048), 0, 4095);
                  int flags;
                  if (!refresh
                     && cached != null
                     && (cached[offset] & 255 | (cached[offset + 1] & 15) << 8) == heightBits
                     && (cached[offset + 2] & 255 | (cached[offset + 3] & 15) << 8) == noLeavesBits) {
                     flags = cached[offset + 1] & 240;
                  } else {
                     flags = 128;
                     FluidState fluidState = height > world.getBottomY() ? chunk.getFluidState(j, height - 1, i) : Fluids.EMPTY.getDefaultState();
                     if (!fluidState.isEmpty()) {
                        flags |= fluidState.isIn(FluidTags.WATER) ? 64 : 16;
                     }

                     if (noLeavesHeight < height) {
                        flags |= 32;
                     }
                  }

                  buffer[offset] = (byte)heightBits;
                  buffer[offset + 1] = (byte)(heightBits >> 8 | flags);
                  buffer[offset + 2] = (byte)noLeavesBits;
                  buffer[offset + 3] = (byte)(noLeavesBits >> 8 | quadrant << 4);
                  if (!changed
                     && (
                        cached[offset] != buffer[offset]
                           || cached[offset + 1] != buffer[offset + 1]
                           || cached[offset + 2] != buffer[offset + 2]
                           || cached[offset + 3] != buffer[offset + 3]
                     )) {
                     changed = true;
                  }
               }
            }

            if (changed) {
               if (this.texels[slot] == null) {
                  this.texels[slot] = new byte[1024];
               }

               System.arraycopy(buffer, 0, this.texels[slot], 0, 1024);
               if (this.held[slot] == Long.MIN_VALUE) {
                  this.knownColumns += 256;
               }

               this.held[slot] = key;
               this.mark(slot);
            }
         }
      } else {
         if (this.held[slot] == key) {
            this.held[slot] = Long.MIN_VALUE;
            this.knownColumns -= 256;
            this.mark(slot);
         }
      }
   }

   private static Heightmap heightmap(WorldChunk chunk, Type type) {
      if (!chunk.hasHeightmap(type)) {
         chunk.sampleHeightmap(type, 0, 0);
      }

      return chunk.getHeightmap(type);
   }

   private static long hash(long[] first, long[] second) {
      long result = -3750763034362895579L;

      for (long time : first) {
         result = (result ^ time) * 1099511628211L;
      }

      for (long other : second) {
         result = (result ^ other) * 1099511628211L;
      }

      return result;
   }

   private void mark(int slot) {
      if (!this.dirty[slot]) {
         this.dirty[slot] = true;
         this.queue[this.queued++] = slot;
      }
   }

   private void spiral(int reach) {
      int side = reach * 2 + 1;
      Integer[] numbers = new Integer[side * side];
      int count = 0;

      for (int z = -reach; z <= reach; z++) {
         for (int x = -reach; x <= reach; x++) {
            if (x * x + z * z <= (reach + 1) * (reach + 1)) {
               numbers[count++] = x << 16 | z & 65535;
            }
         }
      }

      Arrays.sort(numbers, 0, count, (a, packed) -> Integer.compare(distance(a), distance(packed)));
      this.spiral = new int[count];

      for (int i = 0; i < count; i++) {
         this.spiral[i] = numbers[i];
      }

      this.spiralReach = reach;
      this.cursor = 0;
   }

   private static int distance(int packed) {
      short x = (short)(packed >> 16);
      short z = (short)packed;
      return x * x + z * z;
   }
}
