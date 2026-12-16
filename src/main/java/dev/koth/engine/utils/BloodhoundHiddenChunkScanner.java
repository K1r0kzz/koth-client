package dev.koth.engine.utils;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.world.World;
import net.minecraft.world.Heightmap.Type;
import net.minecraft.world.chunk.WorldChunk;

public final class BloodhoundHiddenChunkScanner {
   private final Map<Long, BloodhoundHiddenChunkScanner.Sample> samples = new HashMap<>();
   private final Set<Long> dirty = new HashSet<>();
   private ClientWorld world;
   private int cursor;

   public void clear() {
      this.samples.clear();
      this.dirty.clear();
      this.world = null;
      this.cursor = 0;
   }

   public void invalidate(int blockX, int blockY, int blockZ) {
      long key = blockX >> 4 & 4294967295L | (long)(blockZ >> 4) << 32;
      if (this.samples.containsKey(key)) {
         this.dirty.add(key);
      }
   }

   public void tick(ClientWorld world, int centerX, int centerZ, long now) {
      if (this.world != world) {
         this.clear();
         this.world = world;
      }

      if (world != null && world.getRegistryKey() == World.OVERWORLD) {
         if (this.samples.size() > 100) {
            this.samples.entrySet().removeIf(e -> {
               int xx = (int)e.getKey().longValue();
               int zx = (int)(e.getKey() >> 32);
               return Math.abs(xx - centerX) > 4 || Math.abs(zx - centerZ) > 4;
            });
         }

         this.dirty.retainAll(this.samples.keySet());

         for (int attempt = 0; attempt < 25; attempt++) {
            int index = Math.floorMod(this.cursor++, 25);
            int x = centerX + index % 5 - 2;
            int z = centerZ + index / 5 - 2;
            WorldChunk chunk = world.getChunkManager().getWorldChunk(x, z);
            if (chunk != null) {
               long key = x & 4294967295L | (long)z << 32;
               BloodhoundHiddenChunkScanner.Sample old = this.samples.get(key);
               if (old == null || old.chunk() != chunk || this.dirty.contains(key) || now < old.time() || now - old.time() >= 30000L) {
                  this.samples.put(key, new BloodhoundHiddenChunkScanner.Sample(chunk, now, scanBelowZero(world, chunk, x, z)));
                  this.dirty.remove(key);
                  break;
               }
            }
         }
      }
   }

   public double hiddenRatio(int centerX, int centerZ, long now) {
      int[] flags = new int[25];

      for (int i = 0; i < flags.length; i++) {
         int x = centerX + i % 5 - 2;
         int z = centerZ + i / 5 - 2;
         flags[i] = this.flagsAt(x, z, now);
      }

      return BloodhoundHiddenTerrain.hiddenRatio(flags);
   }

   public int flagsAt(int chunkX, int chunkZ, long now) {
      BloodhoundHiddenChunkScanner.Sample sample = this.samples.get(chunkX & 4294967295L | (long)chunkZ << 32);
      return sample != null
            && this.world != null
            && sample.chunk() == this.world.getChunkManager().getWorldChunk(chunkX, chunkZ)
            && now >= sample.time()
            && now - sample.time() < 30000L
         ? sample.flags()
         : -1;
   }

   private static int scanBelowZero(ClientWorld world, WorldChunk chunk, int chunkX, int chunkZ) {
      int surfaceFlags = scanSurface(world, chunk, chunkX, chunkZ);
      int total = 0;
      Block first = null;
      Block second = null;
      Mutable pos = new Mutable();
      int top = Math.min(-1, world.getTopYInclusive());

      for (int y = world.getBottomY(); y <= top; y++) {
         for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
               BlockState state = chunk.getBlockState(pos.set((chunkX << 4) + x, y, (chunkZ << 4) + z));
               total++;
               if (state.isAir() || !state.getFluidState().isEmpty()) {
                  return surfaceFlags;
               }

               Block block = state.getBlock();
               if (first == null) {
                  first = block;
               } else if (block != first && second == null) {
                  second = block;
               } else if (block != first && block != second) {
                  return surfaceFlags;
               }
            }
         }
      }

      return surfaceFlags
         | BloodhoundHiddenTerrain.classify(null, false, new BloodhoundHiddenTerrain.Band(total, 0, 0, 0, second != null ? 2 : (first != null ? 1 : 0)));
   }

   private static int scanSurface(ClientWorld world, WorldChunk chunk, int chunkX, int chunkZ) {
      int[] heights = new int[256];

      for (int x = 0; x < 16; x++) {
         for (int z = 0; z < 16; z++) {
            heights[x * 16 + z] = chunk.sampleHeightmap(Type.WORLD_SURFACE, x, z);
         }
      }

      Arrays.sort(heights);
      int median = heights[128];
      Mutable pos = new Mutable();
      String biome = world.getBiome(pos.set((chunkX << 4) + 8, median, (chunkZ << 4) + 8)).getKey().map(key -> key.getValue().getPath()).orElse("");
      if (!BloodhoundHiddenTerrain.biomeExpectsLife(biome)) {
         return 0;
      } else {
         HashSet<Block> blocks = new HashSet<>();
         int solid = 0;

         for (int y = Math.max(world.getBottomY(), median - 12); y <= Math.min(world.getTopYInclusive(), median + 4); y++) {
            for (int x = 0; x < 16; x++) {
               for (int z = 0; z < 16; z++) {
                  BlockState state = chunk.getBlockState(pos.set((chunkX << 4) + x, y, (chunkZ << 4) + z));
                  if (!state.isAir()) {
                     if (!state.getFluidState().isEmpty()) {
                        return 0;
                     }

                     Block b = state.getBlock();
                     if (state.isIn(BlockTags.LOGS) || state.isIn(BlockTags.LEAVES) || BloodhoundNaturalBlocks.isNatural(b)) {
                        return 0;
                     }

                     if (blocks.add(b) && blocks.size() > 5) {
                        return 0;
                     }

                     solid++;
                  }
               }
            }
         }

         return solid >= 1024 ? 1 : 0;
      }
   }

   private record Sample(WorldChunk chunk, long time, int flags) {
   }
}
