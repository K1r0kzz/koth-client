package dev.koth.engine.utils;

import java.util.Arrays;
import java.util.HashSet;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.world.World;
import net.minecraft.world.Heightmap.Type;
import net.minecraft.world.chunk.WorldChunk;

public final class SusSyntheticZoneAnalyzer {
   private static final int MAX_NEW_ANALYSES_PER_GAME_TICK = 6;
   private static final int MAX_CACHE_ENTRIES = 6000;
   private static final int SURFACE_ZONE = 1;
   private static final int DEEP_ZONE = 2;
   private static final SusSyntheticZoneCache CACHE = new SusSyntheticZoneCache(6000, 6);

   private SusSyntheticZoneAnalyzer() {
   }

   public static synchronized int flagsAt(ClientWorld world, WorldChunk chunk) {
      if (world != null && chunk != null) {
         ChunkPos pos = chunk.getPos();
         if (world.getChunkManager().getWorldChunk(pos.x, pos.z) != chunk) {
            return -1;
         } else {
            long key = ChunkPos.toLong(pos.x, pos.z);
            Integer cached = CACHE.get(world, key, chunk);
            if (cached != null) {
               return cached;
            } else if (!CACHE.tryAcquireAnalysis(world, world.getTime())) {
               return -1;
            } else {
               int flags = analyze(world, chunk, pos);
               CACHE.put(world, key, chunk, flags);
               return flags;
            }
         }
      } else {
         return -1;
      }
   }

   public static synchronized SusSyntheticZonePolicy.ScanDecision scanDecision(ClientWorld world, WorldChunk chunk) {
      int currentFlags = flagsAt(world, chunk);
      if (currentFlags == -1) {
         return SusSyntheticZonePolicy.ScanDecision.DEFERRED;
      } else {
         ChunkPos center = chunk.getPos();
         int[] neighborhood = new int[9];
         int index = 0;

         for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
               int x = center.x + dx;
               int z = center.z + dz;
               WorldChunk neighbor = world.getChunkManager().getWorldChunk(x, z);
               neighborhood[index++] = neighbor == null ? -1 : flagsAt(world, neighbor);
            }
         }

         return SusSyntheticZonePolicy.scanDecision(
            currentFlags, SusSyntheticZonePolicy.hasNeighborhoodMajority(neighborhood, 1), SusSyntheticZonePolicy.hasNeighborhoodMajority(neighborhood, 2)
         );
      }
   }

   public static synchronized void invalidate(ClientWorld world, int chunkX, int chunkZ) {
      if (world != null) {
         CACHE.invalidate(world, ChunkPos.toLong(chunkX, chunkZ));
      }
   }

   public static synchronized void clear() {
      CACHE.clear();
   }

   public static synchronized void onWorldChange(Object departingWorld) {
      if (departingWorld != null && CACHE.isBoundTo(departingWorld)) {
         clear();
      }
   }

   private static int analyze(ClientWorld world, WorldChunk chunk, ChunkPos chunkPos) {
      if (world.getRegistryKey() != World.OVERWORLD) {
         return 0;
      } else {
         int[] heights = new int[256];
         int index = 0;

         for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
               heights[index++] = chunk.sampleHeightmap(Type.WORLD_SURFACE, x, z);
            }
         }

         Arrays.sort(heights);
         int medianSurfaceY = heights[128];
         Mutable pos = new Mutable();
         String biomePath = world.getBiome(pos.set((chunkPos.x << 4) + 8, medianSurfaceY, (chunkPos.z << 4) + 8))
            .getKey()
            .map(key -> key.getValue().getPath())
            .orElse("");
         boolean biomeExpectsLife = SusSyntheticZonePolicy.biomeExpectsLife(biomePath);
         int surfaceBottom = Math.max(world.getBottomY(), medianSurfaceY - 12);
         int surfaceTop = Math.min(world.getTopYInclusive(), medianSurfaceY + 4);
         SusSyntheticZonePolicy.BandStats surface = scanBand(world, chunk, chunkPos, pos, surfaceBottom, surfaceTop);
         SusSyntheticZonePolicy.BandStats deep = null;
         boolean hasDeepBand = world.getBottomY() < 0;
         if (hasDeepBand) {
            deep = scanBand(world, chunk, chunkPos, pos, world.getBottomY(), Math.min(-1, world.getTopYInclusive()));
         }

         int flags = 0;
         if (SusSyntheticZonePolicy.isSyntheticSurface(surface, biomeExpectsLife)) {
            flags |= 1;
         }

         if (SusSyntheticZonePolicy.isSyntheticDeep(deep, hasDeepBand)) {
            flags |= 2;
         }

         return flags;
      }
   }

   private static SusSyntheticZonePolicy.BandStats scanBand(ClientWorld world, WorldChunk chunk, ChunkPos chunkPos, Mutable pos, int minY, int maxY) {
      if (minY > maxY) {
         return new SusSyntheticZonePolicy.BandStats(0, 0, 0, 0, 0);
      } else {
         int total = 0;
         int air = 0;
         int fluid = 0;
         int natural = 0;
         HashSet<Block> distinctBlocks = new HashSet<>();

         for (int y = minY; y <= maxY; y++) {
            for (int x = 0; x < 16; x++) {
               for (int z = 0; z < 16; z++) {
                  BlockState state = chunk.getBlockState(pos.set((chunkPos.x << 4) + x, y, (chunkPos.z << 4) + z));
                  total++;
                  if (state.isAir()) {
                     air++;
                  } else {
                     Block block = state.getBlock();
                     distinctBlocks.add(block);
                     boolean hasFluid = !state.getFluidState().isEmpty();
                     if (hasFluid) {
                        fluid++;
                     } else if (SusLiveBlockHook.naturalBlockClass(block.getClass()) || state.isIn(BlockTags.LOGS) || state.isIn(BlockTags.LEAVES)) {
                        natural++;
                     }
                  }
               }
            }
         }

         return new SusSyntheticZonePolicy.BandStats(total, air, fluid, natural, distinctBlocks.size());
      }
   }
}
