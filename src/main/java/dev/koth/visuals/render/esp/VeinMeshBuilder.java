package dev.koth.visuals.render.esp;

import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.Arrays;
import net.minecraft.util.math.BlockPos;

final class VeinMeshBuilder {
   private static final int[][] ACROSS = new int[][]{{0, 1, 0, 0, 0, 1}, {0, 0, 1, 1, 0, 0}, {1, 0, 0, 0, 1, 0}};
   private static final int[][] ALONG = new int[][]{{1, 0, 0}, {0, 1, 0}, {0, 0, 1}};

   private VeinMeshBuilder() {
   }

   static void build(LongArrayList longArrayList, DoubleArrayList lineVertices, DoubleArrayList quadVertices, IntArrayList sides) {
      lineVertices.clear();
      quadVertices.clear();
      sides.clear();
      LongOpenHashSet seen = new LongOpenHashSet(longArrayList);
      int minX = Integer.MAX_VALUE;
      int minY = Integer.MAX_VALUE;
      int minZ = Integer.MAX_VALUE;

      for (int i = 0; i < longArrayList.size(); i++) {
         long packedPos = longArrayList.getLong(i);
         minX = Math.min(minX, BlockPos.unpackLongX(packedPos));
         minY = Math.min(minY, BlockPos.unpackLongY(packedPos));
         minZ = Math.min(minZ, BlockPos.unpackLongZ(packedPos));
      }

      Long2ObjectOpenHashMap map = new Long2ObjectOpenHashMap();
      LongOpenHashSet[] entries = new LongOpenHashSet[]{new LongOpenHashSet(), new LongOpenHashSet(), new LongOpenHashSet()};

      for (int j = 0; j < longArrayList.size(); j++) {
         long time = longArrayList.getLong(j);
         int unpackLongX = BlockPos.unpackLongX(time);
         int unpackLongY = BlockPos.unpackLongY(time);
         int unpackLongZ = BlockPos.unpackLongZ(time);

         for (int k = 0; k < 3; k++) {
            int[] acrossOffsets = ACROSS[k];

            for (int index = 0; index <= 1; index++) {
               for (int stepV = 0; stepV <= 1; stepV++) {
                  boolean has = has(seen, unpackLongX, unpackLongY, unpackLongZ, acrossOffsets, index - 1, stepV - 1);
                  boolean buildHas = has(seen, unpackLongX, unpackLongY, unpackLongZ, acrossOffsets, index, stepV - 1);
                  boolean otherHas = has(seen, unpackLongX, unpackLongY, unpackLongZ, acrossOffsets, index - 1, stepV);
                  boolean nextHas = has(seen, unpackLongX, unpackLongY, unpackLongZ, acrossOffsets, index, stepV);
                  int cornerCount = (has ? 1 : 0) + (buildHas ? 1 : 0) + (otherHas ? 1 : 0) + (nextHas ? 1 : 0);
                  boolean diagonal = cornerCount == 2 && (has && nextHas || buildHas && otherHas);
                  if (cornerCount == 1 || cornerCount == 3 || diagonal) {
                     int blockX = unpackLongX + acrossOffsets[0] * index + acrossOffsets[3] * stepV;
                     int blockY = unpackLongY + acrossOffsets[1] * index + acrossOffsets[4] * stepV;
                     int blockZ = unpackLongZ + acrossOffsets[2] * index + acrossOffsets[5] * stepV;
                     if (entries[k].add(BlockPos.asLong(blockX, blockY, blockZ))) {
                        int relX = blockX - minX;
                        int relY = blockY - minY;
                        int relZ = blockZ - minZ;
                        long packedKey;
                        int axisCoord;
                        switch (k) {
                           case 0:
                              packedKey = pack(k, relY, relZ);
                              axisCoord = relX;
                              break;
                           case 1:
                              packedKey = pack(k, relZ, relX);
                              axisCoord = relY;
                              break;
                           default:
                              packedKey = pack(k, relX, relY);
                              axisCoord = relZ;
                        }

                        ((IntArrayList)map.computeIfAbsent(packedKey, key -> new IntArrayList())).add(axisCoord);
                     }
                  }
               }
            }
         }
      }

      ObjectIterator iterator = map.long2ObjectEntrySet().iterator();

      while (iterator.hasNext()) {
         Entry entry = (Entry)iterator.next();
         long entryKey = entry.getLongKey();
         int plane = (int)(entryKey & 3L);
         int coordU = (int)(entryKey >>> 2 & 2097151L);
         int coordV = (int)(entryKey >>> 23 & 2097151L);
         int[] coords = ((IntArrayList)entry.getValue()).toIntArray();
         Arrays.sort(coords);
         int runStart = coords[0];
         int runEnd = coords[0] + 1;

         for (int idx = 1; idx <= coords.length; idx++) {
            if (idx < coords.length && coords[idx] == runEnd) {
               runEnd++;
            } else {
               addLine(lineVertices, plane, coordU, coordV, runStart, runEnd, minX, minY, minZ);
               if (idx < coords.length) {
                  runStart = coords[idx];
                  runEnd = runStart + 1;
               }
            }
         }
      }

      for (int minBlocksCount = 0; minBlocksCount < longArrayList.size(); minBlocksCount++) {
         long packedPos = longArrayList.getLong(minBlocksCount);
         int unpackLongX = BlockPos.unpackLongX(packedPos);
         int unpackLongY = BlockPos.unpackLongY(packedPos);
         int unpackLongZ = BlockPos.unpackLongZ(packedPos);

         for (int axis = 0; axis < 3; axis++) {
            for (int dir = -1; dir <= 1; dir += 2) {
               int[] alongOffsets = ALONG[axis];
               int dirX = alongOffsets[0] * dir;
               int dirY = alongOffsets[1] * dir;
               int dirZ = alongOffsets[2] * dir;
               if (!seen.contains(BlockPos.asLong(unpackLongX + dirX, unpackLongY + dirY, unpackLongZ + dirZ))) {
                  int[] perpA = axis == 0 ? ALONG[2] : ALONG[0];
                  int[] perpB = axis == 1 ? ALONG[2] : ALONG[1];
                  double baseX = unpackLongX + (dir > 0 ? alongOffsets[0] : 0);
                  double baseY = unpackLongY + (dir > 0 ? alongOffsets[1] : 0);
                  double baseZ = unpackLongZ + (dir > 0 ? alongOffsets[2] : 0);
                  quadVertices.add(baseX);
                  quadVertices.add(baseY);
                  quadVertices.add(baseZ);
                  quadVertices.add(baseX + perpA[0]);
                  quadVertices.add(baseY + perpA[1]);
                  quadVertices.add(baseZ + perpA[2]);
                  quadVertices.add(baseX + perpA[0] + perpB[0]);
                  quadVertices.add(baseY + perpA[1] + perpB[1]);
                  quadVertices.add(baseZ + perpA[2] + perpB[2]);
                  quadVertices.add(baseX + perpB[0]);
                  quadVertices.add(baseY + perpB[1]);
                  quadVertices.add(baseZ + perpB[2]);
                  int faceMask = 0;
                  faceMask |= continues(seen, unpackLongX - perpB[0], unpackLongY - perpB[1], unpackLongZ - perpB[2], dirX, dirY, dirZ) ? 0 : 1;
                  faceMask |= continues(seen, unpackLongX + perpA[0], unpackLongY + perpA[1], unpackLongZ + perpA[2], dirX, dirY, dirZ) ? 0 : 2;
                  faceMask |= continues(seen, unpackLongX + perpB[0], unpackLongY + perpB[1], unpackLongZ + perpB[2], dirX, dirY, dirZ) ? 0 : 4;
                  faceMask |= continues(seen, unpackLongX - perpA[0], unpackLongY - perpA[1], unpackLongZ - perpA[2], dirX, dirY, dirZ) ? 0 : 8;
                  sides.add(faceMask | axis << 4 | (dir > 0 ? 64 : 0));
               }
            }
         }
      }
   }

   private static boolean has(LongOpenHashSet seen, int x, int y, int z, int[] offsets, int stepU, int stepV) {
      return seen.contains(
         BlockPos.asLong(x + offsets[0] * stepU + offsets[3] * stepV, y + offsets[1] * stepU + offsets[4] * stepV, z + offsets[2] * stepU + offsets[5] * stepV)
      );
   }

   private static boolean continues(LongOpenHashSet seen, int x, int y, int z, int dx, int dy, int dz) {
      return seen.contains(BlockPos.asLong(x, y, z)) && !seen.contains(BlockPos.asLong(x + dx, y + dy, z + dz));
   }

   private static long pack(int plane, int coordU, int coordV) {
      return plane | (long)coordU << 2 | (long)coordV << 23;
   }

   private static void addLine(DoubleArrayList lineVertices, int plane, int coordU, int coordV, int start, int end, int minX, int minY, int minZ) {
      double ax;
      double ay;
      double az;
      double bx;
      double by;
      double bz;
      switch (plane) {
         case 0:
            ax = minX + start;
            bx = minX + end;
            ay = by = minY + coordU;
            az = bz = minZ + coordV;
            break;
         case 1:
            ay = minY + start;
            by = minY + end;
            az = bz = minZ + coordU;
            ax = bx = minX + coordV;
            break;
         default:
            az = minZ + start;
            bz = minZ + end;
            ax = bx = minX + coordU;
            ay = by = minY + coordV;
      }

      lineVertices.add(ax);
      lineVertices.add(ay);
      lineVertices.add(az);
      lineVertices.add(bx);
      lineVertices.add(by);
      lineVertices.add(bz);
   }
}
