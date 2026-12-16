package dev.koth.engine.utils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.SculkCatalystBlockEntity;
import net.minecraft.block.entity.SculkShriekerBlockEntity;
import net.minecraft.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.block.entity.VaultBlockEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.BiomeKeys;

public final class BloodhoundNaturalMarkers {
   private static final long CACHE_MS = 30000L;
   private final Map<Long, BloodhoundNaturalMarkers.Cached> chunks = new HashMap<>();
   private ClientWorld lastWorld;

   public boolean shouldSuppress(ClientWorld world, BlockPos target) {
      return world != null && target != null && world.isChunkLoaded(target.getX() >> 4, target.getZ() >> 4)
         ? world.getBiome(target).matchesKey(BiomeKeys.DEEP_DARK) || this.isNearby(world, target)
         : true;
   }

   public boolean isNearby(ClientWorld world, BlockPos target) {
      if (world != null && target != null) {
         if (world != this.lastWorld) {
            this.chunks.clear();
            this.lastWorld = world;
         }

         long now = System.currentTimeMillis();
         int minX = target.getX() - 16 >> 4;
         int maxX = target.getX() + 16 >> 4;
         int minZ = target.getZ() - 16 >> 4;
         int maxZ = target.getZ() + 16 >> 4;

         for (int chunkX = minX; chunkX <= maxX; chunkX++) {
            for (int chunkZ = minZ; chunkZ <= maxZ; chunkZ++) {
               long key = SiteBook.getTime(chunkX, chunkZ);
               if (!world.isChunkLoaded(chunkX, chunkZ)) {
                  this.chunks.remove(key);
               } else {
                  BloodhoundNaturalMarkers.Cached entry = this.chunks.get(key);
                  if (entry == null || now < entry.time() || now - entry.time() >= 30000L) {
                     List<BlockPos> markers = new ArrayList<>();

                     for (BlockEntity blockEntity : world.getChunk(chunkX, chunkZ).getBlockEntities().values()) {
                        if (blockEntity instanceof TrialSpawnerBlockEntity
                           || blockEntity instanceof VaultBlockEntity
                           || blockEntity instanceof SculkShriekerBlockEntity
                           || blockEntity instanceof SculkCatalystBlockEntity) {
                           markers.add(blockEntity.getPos().toImmutable());
                        }
                     }

                     if (this.chunks.size() >= 512) {
                        this.chunks.clear();
                     }

                     entry = new BloodhoundNaturalMarkers.Cached(now, List.copyOf(markers));
                     this.chunks.put(key, entry);
                  }

                  for (BlockPos marker : entry.markers()) {
                     if (Math.abs(marker.getX() - target.getX()) <= 16
                        && Math.abs(marker.getY() - target.getY()) <= 16
                        && Math.abs(marker.getZ() - target.getZ()) <= 16) {
                        return true;
                     }
                  }
               }
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public void clear() {
      this.chunks.clear();
      this.lastWorld = null;
   }

   private record Cached(long time, List<BlockPos> markers) {
   }
}
