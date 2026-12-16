package dev.koth.engine.utils.kothsky;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongConsumer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.BuddingAmethystBlock;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

public final class ActivityGeodeScanner {
   private static final Direction[] SIDES = Direction.values();
   private final Long2ObjectOpenHashMap<ActivityGeodeScanner.GeodeSlice> geodeSlices = new Long2ObjectOpenHashMap();
   private final Long2IntOpenHashMap geodeWaiting = new Long2IntOpenHashMap();
   private final Long2IntOpenHashMap geodeScanTicks = new Long2IntOpenHashMap();
   private List<ActivityGeodeScanner.GeodeCluster> geodeClusters = List.of();
   private boolean geodeClustersDirty;
   private final LongConsumer enqueue;
   private int ticks;

   public ActivityGeodeScanner(LongConsumer enqueue) {
      this.enqueue = enqueue;
   }

   public void setTick(int tick) {
      this.ticks = tick;
   }

   public void reset() {
      this.geodeSlices.clear();
      this.geodeWaiting.clear();
      this.geodeScanTicks.clear();
      this.geodeClusters = List.of();
      this.geodeClustersDirty = false;
      this.ticks = 0;
   }

   public void collectGeode(long key, WorldChunk chunk, ClientWorld level) {
      this.geodeScanTicks.put(key, this.ticks);
      if (this.geodeSlices.remove(key) != null) {
         this.geodeClustersDirty = true;
      }

      this.geodeWaiting.remove(key);
      int cx = ChunkPos.getPackedX(key);
      int cz = ChunkPos.getPackedZ(key);

      for (int dx = -1; dx <= 1; dx++) {
         for (int dz = -1; dz <= 1; dz++) {
            long near = ChunkPos.toLong(cx + dx, cz + dz);
            if ((dx != 0 || dz != 0) && (this.geodeWaiting.get(near) & waitBit(-dx, -dz)) != 0) {
               this.enqueue.accept(near);
            }
         }
      }

      if (LevelUtil.isOverworld(level)) {
         ChunkSection[] sections = chunk.getSectionArray();
         int minSectionY = chunk.getBottomSectionCoord();
         int minX = cx << 4;
         int minZ = cz << 4;
         LongArrayList lining = new LongArrayList();
         LongArrayList budding = new LongArrayList();
         Mutable cursor = new Mutable();
         int waiting = 0;

         for (int i = 0; i < sections.length; i++) {
            int baseY = minSectionY + i << 4;
            if (baseY > 47) {
               break;
            }

            ChunkSection section = sections[i];
            if (section != null && !section.isEmpty() && section.hasAny(ActivityGeodeScanner::isLining)) {
               for (int y = 0; y < 16; y++) {
                  for (int z = 0; z < 16; z++) {
                     for (int x = 0; x < 16; x++) {
                        BlockState state = section.getBlockState(x, y, z);
                        if (isLining(state)) {
                           int wx = minX + x;
                           int wy = baseY + y;
                           int wz = minZ + z;
                           boolean exposed = false;
                           int missing = 0;

                           for (Direction side : SIDES) {
                              int nx = wx + side.getOffsetX();
                              int ny = wy + side.getOffsetY();
                              int nz = wz + side.getOffsetZ();
                              if (!level.isOutOfHeightLimit(ny)) {
                                 int ncx = nx >> 4;
                                 int ncz = nz >> 4;
                                 boolean inside = ncx == cx && ncz == cz;
                                 if (!inside && !LevelUtil.isLoaded(level, ncx, ncz)) {
                                    missing |= waitBit(ncx - cx, ncz - cz);
                                 } else {
                                    cursor.set(nx, ny, nz);
                                    if (isOpen(inside ? chunk.getBlockState(cursor) : level.getBlockState(cursor))) {
                                       exposed = true;
                                       break;
                                    }
                                 }
                              }
                           }

                           if (!exposed) {
                              waiting |= missing;
                           } else {
                              long packed = BlockPos.asLong(wx, wy, wz);
                              lining.add(packed);
                              if (state.isOf(Blocks.BUDDING_AMETHYST)) {
                                 budding.add(packed);
                              }
                           }
                        }
                     }
                  }
               }
            }
         }

         if (waiting != 0) {
            this.geodeWaiting.put(key, waiting);
         }

         if (!lining.isEmpty()) {
            this.geodeSlices.put(key, new ActivityGeodeScanner.GeodeSlice(lining.toLongArray(), budding.toLongArray()));
            this.geodeClustersDirty = true;
         }
      }
   }

   private static int waitBit(int dx, int dz) {
      return 1 << (dx + 1) * 3 + dz + 1;
   }

   public LongOpenHashSet computeMined(ClientWorld level) {
      if (this.geodeSlices.keySet().removeIf(key -> !LevelUtil.isLoaded(level, ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key)))) {
         this.geodeClustersDirty = true;
      }

      this.geodeWaiting.keySet().removeIf(key -> !LevelUtil.isLoaded(level, ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key)));
      this.geodeScanTicks.keySet().removeIf(key -> !LevelUtil.isLoaded(level, ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key)));
      if (this.geodeClustersDirty) {
         this.geodeClusters = this.clusterGeodes();
         this.geodeClustersDirty = false;
      }

      LongOpenHashSet mined = new LongOpenHashSet();

      for (ActivityGeodeScanner.GeodeCluster cluster : this.geodeClusters) {
         boolean large = cluster.budding() > 0 ? cluster.budding() >= 10 : cluster.lining().length >= 160;
         if (large && this.settled(level, cluster) && unlit(level, cluster.lining())) {
            mined.add(cluster.chunk());
         }
      }

      return mined;
   }

   private List<ActivityGeodeScanner.GeodeCluster> clusterGeodes() {
      Long2ObjectOpenHashMap<LongArrayList> cells = new Long2ObjectOpenHashMap();
      LongOpenHashSet budding = new LongOpenHashSet();
      ObjectIterator clusters = this.geodeSlices.values().iterator();

      while (clusters.hasNext()) {
         ActivityGeodeScanner.GeodeSlice slice = (ActivityGeodeScanner.GeodeSlice)clusters.next();

         for (long packed : slice.lining()) {
            long cell = BlockPos.asLong(BlockPos.unpackLongX(packed) >> 2, BlockPos.unpackLongY(packed) >> 2, BlockPos.unpackLongZ(packed) >> 2);
            LongArrayList members = (LongArrayList)cells.get(cell);
            if (members == null) {
               cells.put(cell, members = new LongArrayList());
            }

            members.add(packed);
         }

         for (long packed : slice.budding()) {
            budding.add(packed);
         }
      }

      List<ActivityGeodeScanner.GeodeCluster> clustersx = new ArrayList<>();
      LongOpenHashSet seen = new LongOpenHashSet();
      LongArrayFIFOQueue frontier = new LongArrayFIFOQueue();
      LongIterator var25 = cells.keySet().iterator();

      while (var25.hasNext()) {
         long start = var25.next();
         if (seen.add(start)) {
            LongArrayList lining = new LongArrayList();
            frontier.enqueue(start);

            while (!frontier.isEmpty()) {
               long cell = frontier.dequeueLong();
               lining.addAll((LongList)cells.get(cell));
               int x = BlockPos.unpackLongX(cell);
               int y = BlockPos.unpackLongY(cell);
               int z = BlockPos.unpackLongZ(cell);

               for (int dx = -1; dx <= 1; dx++) {
                  for (int dy = -1; dy <= 1; dy++) {
                     for (int dz = -1; dz <= 1; dz++) {
                        long next = BlockPos.asLong(x + dx, y + dy, z + dz);
                        if (cells.containsKey(next) && seen.add(next)) {
                           frontier.enqueue(next);
                        }
                     }
                  }
               }
            }

            clustersx.add(toCluster(lining.toLongArray(), budding));
         }
      }

      return clustersx;
   }

   private static ActivityGeodeScanner.GeodeCluster toCluster(long[] lining, LongOpenHashSet budding) {
      int count = 0;
      int minX = Integer.MAX_VALUE;
      int minZ = Integer.MAX_VALUE;
      int maxX = Integer.MIN_VALUE;
      int maxZ = Integer.MIN_VALUE;
      long sumX = 0L;
      long sumZ = 0L;

      for (long packed : lining) {
         if (budding.contains(packed)) {
            count++;
         }

         int x = BlockPos.unpackLongX(packed);
         int z = BlockPos.unpackLongZ(packed);
         minX = Math.min(minX, x);
         minZ = Math.min(minZ, z);
         maxX = Math.max(maxX, x);
         maxZ = Math.max(maxZ, z);
         sumX += x;
         sumZ += z;
      }

      int centerX = (int)Math.floorDiv(sumX, lining.length);
      int centerZ = (int)Math.floorDiv(sumZ, lining.length);
      return new ActivityGeodeScanner.GeodeCluster(lining, count, minX, minZ, maxX, maxZ, ChunkPos.toLong(centerX >> 4, centerZ >> 4));
   }

   private boolean settled(ClientWorld level, ActivityGeodeScanner.GeodeCluster cluster) {
      for (int cx = cluster.minX() - 1 >> 4; cx <= cluster.maxX() + 1 >> 4; cx++) {
         for (int cz = cluster.minZ() - 1 >> 4; cz <= cluster.maxZ() + 1 >> 4; cz++) {
            long key = ChunkPos.toLong(cx, cz);
            if (!LevelUtil.isLoaded(level, cx, cz) || !this.geodeScanTicks.containsKey(key)) {
               return false;
            }

            if (this.ticks - this.geodeScanTicks.get(key) < 40) {
               return false;
            }
         }
      }

      return true;
   }

   private static boolean unlit(ClientWorld level, long[] lining) {
      Mutable cursor = new Mutable();
      Long2IntOpenHashMap peaks = new Long2IntOpenHashMap();

      for (long packed : lining) {
         int x = BlockPos.unpackLongX(packed);
         int y = BlockPos.unpackLongY(packed);
         int z = BlockPos.unpackLongZ(packed);

         for (Direction side : SIDES) {
            cursor.set(x + side.getOffsetX(), y + side.getOffsetY(), z + side.getOffsetZ());
            if (isAmethystGrowth(level.getBlockState(cursor))) {
               return false;
            }

            int light = level.getLightLevel(LightType.BLOCK, cursor);
            if (light > 0 && sourceLight(level, cursor, light, peaks) != 14) {
               return false;
            }
         }
      }

      return true;
   }

   private static int sourceLight(ClientWorld level, BlockPos start, int light, Long2IntOpenHashMap peaks) {
      LongArrayList path = new LongArrayList();
      Mutable at = start.mutableCopy();
      Mutable probe = new Mutable();

      int peak;
      while (true) {
         long key = at.asLong();
         if (peaks.containsKey(key)) {
            peak = peaks.get(key);
            break;
         }

         path.add(key);
         Direction uphill = null;
         int best = light;

         for (Direction side : SIDES) {
            int value = level.getLightLevel(LightType.BLOCK, probe.set(at, side));
            if (value > best) {
               best = value;
               uphill = side;
            }
         }

         if (uphill == null) {
            peak = light;
            break;
         }

         at.move(uphill);
         light = best;
      }

      for (int i = 0; i < path.size(); i++) {
         peaks.put(path.getLong(i), peak);
      }

      return peak;
   }

   private static boolean isLining(BlockState state) {
      return state.isOf(Blocks.AMETHYST_BLOCK) || state.isOf(Blocks.BUDDING_AMETHYST);
   }

   private static boolean isOpen(BlockState state) {
      return BuddingAmethystBlock.canGrowIn(state) || isAmethystGrowth(state);
   }

   private static boolean isBud(BlockState state) {
      Block block = state.getBlock();
      return block == Blocks.SMALL_AMETHYST_BUD || block == Blocks.MEDIUM_AMETHYST_BUD || block == Blocks.LARGE_AMETHYST_BUD;
   }

   private static boolean isAmethystGrowth(BlockState state) {
      return state.isOf(Blocks.AMETHYST_CLUSTER) || isBud(state);
   }

   private record GeodeCluster(long[] lining, int budding, int minX, int minZ, int maxX, int maxZ, long chunk) {
   }

   private record GeodeSlice(long[] lining, long[] budding) {
   }
}
