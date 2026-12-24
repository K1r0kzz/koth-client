package dev.koth.visuals.render.fullbright;

import dev.koth.visuals.KothBase;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkNibbleArray;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.ChunkLightingView;
import net.minecraft.world.chunk.light.LightingProvider;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

final class LightField {
   static final int SX = 128;
   static final int SY = 64;
   static final int SZ = 128;
   private static final int SECX = 8;
   private static final int SECY = 4;
   private static final int SECZ = 8;
   static final int TILES = 8;
   static final int ATLAS = 1024;
   static final int BYTES = 4194304;
   private static final int CELLS = 1048576;
   static final long EVERY = 125000000L;
   private static final long SNAP_BUDGET = 900000L;
   private static final int SPREADS_PER_TICK = 24;
   private static final LightField.SectionLight UNLOADED = new LightField.SectionLight(false, null, null, null, 0);
   private static final LightField.SectionLight OPEN_SKY = new LightField.SectionLight(true, null, null, null, 15);
   private static final LightField.SectionLight OPEN_DARK = new LightField.SectionLight(true, null, null, null, 0);
   private static final Long2ObjectOpenHashMap<LightField.SectionLight> SNAPS = new Long2ObjectOpenHashMap();
   private static final LongOpenHashSet STALE = new LongOpenHashSet();
   private static final LongOpenHashSet MOVED = new LongOpenHashSet();
   private static final float POOL = 1.75F;
   private static final ConcurrentLinkedQueue<LightField.LampStamp> DONE = new ConcurrentLinkedQueue<>();
   private static byte[] boxDamp = new byte[0];
   private static short[] boxDist = new short[0];
   private static IntArrayList[] buckets = new IntArrayList[0];
   private static final int[][] STEPS;
   private static final AtomicReference<LightField.LightTexture> READY;
   private static final ArrayBlockingQueue<ByteBuffer> FREE;
   private static final AtomicBoolean ASSEMBLING;
   private static int buffers;
   @Nullable
   private static float[] streetDark;
   @Nullable
   private static float[] caveDark;
   @Nullable
   private static byte[] values;
   @Nullable
   private static boolean[] blocked;
   @Nullable
   private static ExecutorService worker;
   private static long generation;
   private static int fieldX;
   private static int fieldY;
   private static int fieldZ;
   private static boolean wanted;
   private static long lastAssembly;
   private static final LongArrayList DROP;

   private static LightField.SectionLight read(ClientWorld world, int sectionX, int sectionY, int sectionZ) {
      boolean hasSky = world.getDimension().hasSkyLight();
      if (sectionY < world.getBottomSectionCoord()) {
         return UNLOADED;
      } else if (sectionY > world.getTopSectionCoord()) {
         return hasSky ? OPEN_SKY : OPEN_DARK;
      } else {
         WorldChunk worldChunk = world.getChunkManager().getWorldChunk(sectionX, sectionZ, false);
         if (worldChunk == null) {
            return UNLOADED;
         } else {
            ChunkSection section = worldChunk.getSection(world.sectionCoordToIndex(sectionY));
            PalettedContainer states = section.isEmpty() ? null : section.getBlockStateContainer().copy();
            LightingProvider lightingProvider = world.getLightingProvider();
            ChunkSectionPos pos = ChunkSectionPos.from(sectionX, sectionY, sectionZ);
            ChunkNibbleArray blockLight = lightingProvider.get(LightType.BLOCK).getLightSection(pos);
            blockLight = blockLight != null && !blockLight.isUninitialized(0) ? blockLight.copy() : null;
            ChunkNibbleArray skyLight = null;
            int skyFill = 0;
            if (hasSky) {
               ChunkLightingView chunkLightingView = lightingProvider.get(LightType.SKY);
               ChunkNibbleArray skySection = chunkLightingView.getLightSection(pos);
               if (skySection != null) {
                  if (skySection.isUninitialized(15)) {
                     skyFill = 15;
                  } else if (!skySection.isUninitialized(0)) {
                     skyLight = skySection.copy();
                  }
               } else {
                  skyFill = 15;

                  for (int y = sectionY + 1; y <= world.getTopSectionCoord(); y++) {
                     ChunkNibbleArray aboveSection = chunkLightingView.getLightSection(ChunkSectionPos.from(sectionX, y, sectionZ));
                     if (aboveSection != null) {
                        skyLight = new ChunkNibbleArray();

                        for (int i = 0; i < 16; i++) {
                           for (int j = 0; j < 16; j++) {
                              int level = aboveSection.get(j, 0, i);

                              for (int k = 0; k < 16; k++) {
                                 skyLight.set(j, k, i, level);
                              }
                           }
                        }
                        break;
                     }
                  }
               }
            }

            return new LightField.SectionLight(true, states, blockLight, skyLight, skyFill);
         }
      }
   }

   private static LightField.SectionLight need(ClientWorld world, int sectionX, int sectionY, int sectionZ) {
      long key = ChunkSectionPos.asLong(sectionX, sectionY, sectionZ);
      LightField.SectionLight sectionLight = SNAPS.get(key);
      if (sectionLight == null) {
         sectionLight = read(world, sectionX, sectionY, sectionZ);
         SNAPS.put(key, sectionLight);
      }

      return sectionLight;
   }

   static float reach(Lamp lamp) {
      return switch (lamp.kind) {
         case 0 -> 11.0F;
         case 1 -> lamp.small() ? 8.0F : 11.0F;
         default -> 10.0F;
      };
   }

   private static float core(Lamp lamp) {
      return switch (lamp.kind) {
         case 0 -> 0.0F;
         case 1 -> lamp.small() ? 2.4F : 3.4F;
         default -> 3.0F;
      };
   }

   private static float upward(Lamp lamp) {
      return switch (lamp.kind) {
         case 0 -> 0.38F;
         case 1 -> 0.6F;
         default -> 0.72F;
      };
   }

   static float strength(Lamp lit) {
      return switch (lit.kind) {
         case 0 -> Math.min(1.3F, 1.0F + 0.1F * (lit.headCount() - 1));
         case 1 -> lit.small() ? 0.72F : 0.9F;
         default -> 0.85F;
      };
   }

   private static void submitSpread(ClientWorld world, Lamp lamp) {
      int radius = (int)Math.ceil(reach(lamp));
      int size = 2 * radius + 3;
      int minX = (int)Math.floor(lamp.lightX()) - radius - 1;
      int minY = (int)Math.floor(lamp.lightY()) - radius - 1;
      int minZ = (int)Math.floor(lamp.lightZ()) - radius - 1;
      int sectionX = minX >> 4;
      int sectionY = minY >> 4;
      int sectionZ = minZ >> 4;
      int sectionsX = (minX + size - 1 >> 4) - sectionX + 1;
      int sectionsY = (minY + size - 1 >> 4) - sectionY + 1;
      int sectionsZ = (minZ + size - 1 >> 4) - sectionZ + 1;
      LightField.SectionLight[] snapshots = new LightField.SectionLight[sectionsX * sectionsY * sectionsZ];

      for (int i = 0; i < sectionsY; i++) {
         for (int k = 0; k < sectionsZ; k++) {
            for (int j = 0; j < sectionsX; j++) {
               snapshots[(i * sectionsZ + k) * sectionsX + j] = need(world, sectionX + j, sectionY + i, sectionZ + k);
            }
         }
      }

      float[] clone = lamp.heads.clone();
      float reachValue = reach(lamp);
      float coreValue = core(lamp);
      float upwardFactor = upward(lamp);
      int pendingStamp = lamp.stamp;
      long gen = generation;
      lamp.pendingStamp = pendingStamp;
      worker().execute(() -> {
         try {
            LightField.LightSpread lightSpread = spread(clone, minX, minY, minZ, size, reachValue, coreValue, upwardFactor, snapshots, sectionX, sectionY, sectionZ, sectionsX, sectionsZ);
            DONE.add(new LightField.LampStamp(lamp, pendingStamp, gen, lightSpread));
         } catch (Throwable error) {
            KothBase.LOGGER.error("KOTH fullbright: a lamp's light failed", error);
         }
      });
   }

   private static LightField.LightSpread spread(
      float[] heads,
      int originX,
      int originY,
      int originZ,
      int size,
      float maxReach,
      float coreValue,
      float upwardBias,
      LightField.SectionLight[] snapshots,
      int baseSectionX,
      int baseSectionY,
      int baseSectionZ,
      int spanX,
      int spanZ
   ) {
      int volume = size * size * size;
      if (boxDamp.length < volume) {
         boxDamp = new byte[volume];
         boxDist = new short[volume];
      }

      byte[] damp = boxDamp;
      short[] dist = boxDist;

      for (int dy = 0; dy < size; dy++) {
         int y = originY + dy;
         int sectionY = (y >> 4) - baseSectionY;

         for (int dz = 0; dz < size; dz++) {
            int z = originZ + dz;
            int sectionZ = (z >> 4) - baseSectionZ;
            int slice = (dy * size + dz) * size;

            for (int dx = 0; dx < size; dx++) {
               int x = originX + dx;
               int sectionX = (x >> 4) - baseSectionX;
               damp[slice + dx] = snapshots[(sectionY * spanZ + sectionZ) * spanX + sectionX].damp()[(y & 15) << 8 | (z & 15) << 4 | x & 15];
            }
         }
      }

      Arrays.fill(dist, 0, volume, (short)32767);
      int maxDist = Math.round(maxReach * 10.0F);
      int bucketCount = maxDist + 1;
      if (buckets.length < bucketCount) {
         IntArrayList[] grownBuckets = Arrays.copyOf(buckets, bucketCount);

         for (int bucketIndex = buckets.length; bucketIndex < bucketCount; bucketIndex++) {
            grownBuckets[bucketIndex] = new IntArrayList();
         }

         buckets = grownBuckets;
      }

      float meanX = 0.0F;
      float meanY = 0.0F;
      float meanZ = 0.0F;
      int headCount = heads.length / 3;

      for (int h = 0; h < headCount; h++) {
         float headX = heads[h * 3] - originX;
         float headY = heads[h * 3 + 1] - originY;
         float headZ = heads[h * 3 + 2] - originZ;
         meanX += headX;
         meanY += headY;
         meanZ += headZ;
         int bestIndex = -1;
         int bestDist = Integer.MAX_VALUE;

         for (int stepIndex = -1; stepIndex < STEPS.length; stepIndex++) {
            int probeX = (int)Math.floor(headX) + (stepIndex < 0 ? 0 : STEPS[stepIndex][0]);
            int probeY = (int)Math.floor(headY) + (stepIndex < 0 ? 0 : STEPS[stepIndex][1]);
            int probeZ = (int)Math.floor(headZ) + (stepIndex < 0 ? 0 : STEPS[stepIndex][2]);
            if (probeX >= 0 && probeY >= 0 && probeZ >= 0 && probeX < size && probeY < size && probeZ < size) {
               int probeIndex = (probeY * size + probeZ) * size + probeX;
               if (damp[probeIndex] < 15) {
                  float probeDX = probeX + 0.5F - headX;
                  float probeDY = probeY + 0.5F - headY;
                  float probeDZ = probeZ + 0.5F - headZ;
                  int scaledDist = Math.round((float)Math.sqrt(probeDX * probeDX + probeDY * probeDY + probeDZ * probeDZ) * 10.0F);
                  if (stepIndex < 0) {
                     bestIndex = probeIndex;
                     bestDist = scaledDist;
                     break;
                  }

                  if (scaledDist < bestDist) {
                     bestIndex = probeIndex;
                     bestDist = scaledDist;
                  }
               }
            }
         }

         if (bestIndex >= 0 && bestDist <= maxDist && bestDist < dist[bestIndex]) {
            dist[bestIndex] = (short)bestDist;
            buckets[bestDist].add(bestIndex);
         }
      }

      if (headCount > 0) {
         meanX /= headCount;
         meanY /= headCount;
         meanZ /= headCount;
      }

      int area = size * size;

      for (int level = 0; level <= maxDist; level++) {
         IntArrayList bucket = buckets[level];

         for (int bucketPos = 0; bucketPos < bucket.size(); bucketPos++) {
            int index = bucket.getInt(bucketPos);
            if (dist[index] == level) {
               int cellX = index % size;
               int cellZ = index / size % size;
               int cellY = index / area;

               for (int[] step : STEPS) {
                  int neighborX = cellX + step[0];
                  int neighborY = cellY + step[1];
                  int neighborZ = cellZ + step[2];
                  if (neighborX >= 0 && neighborY >= 0 && neighborZ >= 0 && neighborX < size && neighborY < size && neighborZ < size) {
                     int neighborIndex = (neighborY * size + neighborZ) * size + neighborX;
                     byte neighborDamp = damp[neighborIndex];
                     if (neighborDamp < 15 && (step[3] <= 10 || through(damp, size, cellX, cellY, cellZ, step))) {
                        int nextDist = level + step[3] + neighborDamp * 4;
                        if (nextDist <= maxDist && nextDist < dist[neighborIndex]) {
                           dist[neighborIndex] = (short)nextDist;
                           buckets[nextDist].add(neighborIndex);
                        }
                     }
                  }
               }
            }
         }

         bucket.clear();
      }

      IntArrayList output = new IntArrayList();
      float invReach = 1.0F / maxReach;

      for (int cell = 0; cell < volume; cell++) {
         short cellDist = dist[cell];
         if (cellDist <= maxDist) {
            float distance = cellDist * 0.1F;
            float falloff = 1.0F - distance * invReach * (distance * invReach);
            float intensity;
            float center;
            if (coreValue <= 0.0F) {
               intensity = Math.min(1.0F, 1.75F * falloff * falloff * falloff);
               center = 1.0F;
            } else {
               intensity = 1.0F / (1.0F + distance / coreValue * (distance / coreValue));
               center = falloff * falloff;
            }

            int posX = cell % size;
            int posZ = cell / size % size;
            int posY = cell / area;
            float offsetX = posX + 0.5F - meanX;
            float offsetY = posY + 0.5F - meanY;
            float offsetZ = posZ + 0.5F - meanZ;
            float length = (float)Math.sqrt(offsetX * offsetX + offsetY * offsetY + offsetZ * offsetZ);
            float directional = length < 0.7F ? 1.0F : Math.clamp(-offsetY / length * 0.9F + 0.55F, 0.0F, 1.0F);
            float spreadIntensity = intensity * center * (upwardBias + (1.0F - upwardBias) * directional);
            int alpha = Math.min(255, Math.round(spreadIntensity * 255.0F));
            if (alpha >= 3) {
               output.add(cell << 8 | alpha);
            }
         }
      }

      return new LightField.LightSpread(originX, originY, originZ, size, output.toIntArray());
   }

   private static boolean through(byte[] damp, int size, int x, int y, int z, int[] step) {
      if (step[0] != 0 && damp[(y * size + z) * size + x + step[0]] >= 15) {
         return false;
      } else {
         return step[1] != 0 && damp[((y + step[1]) * size + z) * size + x] >= 15
            ? false
            : step[2] == 0 || damp[(y * size + z + step[2]) * size + x] < 15;
      }
   }

   @Nullable
   static LightField.LightTexture take() {
      return READY.getAndSet(null);
   }

   static void giveBack(ByteBuffer texels) {
      FREE.offer(texels);
   }

   private static void assemble(int originX, int originY, int originZ, LightField.SectionLight[] snapshots, List<LightField.LightJob> lightJobs, long gen) {
      ByteBuffer memAlloc = FREE.poll();
      if (memAlloc == null) {
         if (buffers >= 3) {
            return;
         }

         buffers++;
         memAlloc = MemoryUtil.memAlloc(4194304);
      }

      if (streetDark == null || caveDark == null || values == null || blocked == null) {
         streetDark = new float[1048576];
         caveDark = new float[1048576];
         values = new byte[4194304];
         blocked = new boolean[1048576];
      }

      float[] street = streetDark;
      float[] cave = caveDark;
      byte[] valueBytes = values;
      boolean[] blockedCells = blocked;
      Arrays.fill(street, 1.0F);
      Arrays.fill(cave, 1.0F);

      for (LightField.LightJob lightJob : lightJobs) {
         LightField.LightSpread spread = lightJob.spread;
         int size = spread.n;
         int area = size * size;
         int dx = spread.x0 - originX;
         int dy = spread.y0 - originY;
         int dz = spread.z0 - originZ;
         if (dx + size > 0 && dy + size > 0 && dz + size > 0 && dx < 128 && dy < 64 && dz < 128) {
            float intensity = lightJob.strength / 255.0F;
            float[] target = lightJob.street ? street : cave;

            for (int encoded : spread.cells) {
               int index = encoded >>> 8;
               int x = index % size + dx;
               int z = index / size % size + dz;
               int y = index / area + dy;
               if (x >= 0 && y >= 0 && z >= 0 && x < 128 && y < 64 && z < 128) {
                  int position = (y * 128 + z) * 128 + x;
                  target[position] *= Math.max(0.0F, 1.0F - (encoded & 0xFF) * intensity);
               }
            }
         }
      }

      for (int i = 0; i < 4; i++) {
         for (int k = 0; k < 8; k++) {
            for (int j = 0; j < 8; j++) {
               LightField.SectionLight sectionLight = snapshots[(i * 8 + k) * 8 + j];
               byte[] damp = sectionLight.damp();
               byte[] light = sectionLight.light();

               for (int cell = 0; cell < 4096; cell++) {
                  int x = j * 16 + (cell & 15);
                  int z = k * 16 + (cell >> 4 & 15);
                  int y = i * 16 + (cell >> 8);
                  int linear = (y * 128 + z) * 128 + x;
                  blockedCells[linear] = damp[cell] >= 15;
                  int packed = light[cell] & 255;
                  valueBytes[linear * 4] = (byte)Math.round((1.0F - street[linear]) * 255.0F);
                  valueBytes[linear * 4 + 1] = (byte)Math.round((1.0F - cave[linear]) * 255.0F);
                  valueBytes[linear * 4 + 2] = (byte)((packed >> 4) * 17);
                  valueBytes[linear * 4 + 3] = (byte)((packed & 15) * 17);
               }
            }
         }
      }

      for (int tileY = 0; tileY < 64; tileY++) {
         int tileX = tileY % 8 * 128;
         int tileZ = tileY / 8 * 128;

         for (int pixelZ = 0; pixelZ < 128; pixelZ++) {
            int base = ((tileZ + pixelZ) * 1024 + tileX) * 4;

            for (int pixelX = 0; pixelX < 128; pixelX++) {
               int linear = (tileY * 128 + pixelZ) * 128 + pixelX;
               int offset = base + pixelX * 4;
               if (!blockedCells[linear]) {
                  memAlloc.put(offset, valueBytes[linear * 4])
                     .put(offset + 1, valueBytes[linear * 4 + 1])
                     .put(offset + 2, valueBytes[linear * 4 + 2])
                     .put(offset + 3, valueBytes[linear * 4 + 3]);
               } else {
                  int maxR = 0;
                  int maxG = 0;
                  int maxB = 0;
                  int maxA = 0;

                  for (int face = 0; face < 6; face++) {
                     int nx = pixelX;
                     int ny = tileY;
                     int nz = pixelZ;
                     switch (face) {
                        case 0:
                           nx = pixelX - 1;
                           break;
                        case 1:
                           nx = pixelX + 1;
                           break;
                        case 2:
                           ny = tileY - 1;
                           break;
                        case 3:
                           ny = tileY + 1;
                           break;
                        case 4:
                           nz = pixelZ - 1;
                           break;
                        default:
                           nz = pixelZ + 1;
                     }

                     if (nx >= 0 && ny >= 0 && nz >= 0 && nx < 128 && ny < 64 && nz < 128) {
                        int neighbor = (ny * 128 + nz) * 128 + nx;
                        if (!blockedCells[neighbor]) {
                           maxR = Math.max(maxR, valueBytes[neighbor * 4] & 255);
                           maxG = Math.max(maxG, valueBytes[neighbor * 4 + 1] & 255);
                           maxB = Math.max(maxB, valueBytes[neighbor * 4 + 2] & 255);
                           maxA = Math.max(maxA, valueBytes[neighbor * 4 + 3] & 255);
                        }
                     }
                  }

                  memAlloc.put(offset, (byte)maxR).put(offset + 1, (byte)maxG).put(offset + 2, (byte)maxB).put(offset + 3, (byte)maxA);
               }
            }
         }
      }

      LightField.LightTexture previous = READY.getAndSet(new LightField.LightTexture(memAlloc, originX, originY, originZ, gen));
      if (previous != null) {
         FREE.offer(previous.texels);
      }
   }

   private static ExecutorService worker() {
      if (worker == null) {
         worker = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "KOTH fullbright light");
            thread.setDaemon(true);
            thread.setPriority(4);
            return thread;
         });
      }

      return worker;
   }

   static long generation() {
      return generation;
   }

   static boolean hasField() {
      return fieldX != Integer.MIN_VALUE;
   }

   static void clear() {
      generation++;
      SNAPS.clear();
      STALE.clear();
      MOVED.clear();
      DONE.clear();
      fieldX = Integer.MIN_VALUE;
      wanted = false;
      LightField.LightTexture previous = READY.getAndSet(null);
      if (previous != null) {
         FREE.offer(previous.texels);
      }
   }

   static void tick(ClientWorld world, double cameraX, double cameraY, double cameraZ, List<Lamp> lamps, long now) {
      if (lamps.isEmpty()) {
         if (fieldX != Integer.MIN_VALUE || !SNAPS.isEmpty()) {
            clear();
         }
      } else {
         int centerX = ChunkSectionPos.getSectionCoordFloored(cameraX);
         int centerY = ChunkSectionPos.getSectionCoordFloored(cameraY);
         int centerZ = ChunkSectionPos.getSectionCoordFloored(cameraZ);
         int clampedSectionY = Math.max(Math.min(centerY - 2, world.getTopSectionCoord() - 4 + 2), world.getBottomSectionCoord() - 1);
         int fieldOriginX = (centerX - 4) * 16;
         int fieldOriginY = clampedSectionY * 16;
         int fieldOriginZ = (centerZ - 4) * 16;
         if (fieldOriginX != fieldX || fieldOriginY != fieldY || fieldOriginZ != fieldZ) {
            fieldX = fieldOriginX;
            fieldY = fieldOriginY;
            fieldZ = fieldOriginZ;
            wanted = true;
            forgetFar();
         }

         LightField.LampStamp completed;
         while ((completed = DONE.poll()) != null) {
            if (completed.generation == generation) {
               Lamp lamp = completed.lamp;
               if (lamp.pendingStamp == completed.stamp) {
                  lamp.pendingStamp = -1;
               }

               if (completed.stamp == lamp.stamp && lamp.gone == 0L) {
                  lamp.spread = completed.spread;
                  lamp.spreadStamp = completed.stamp;
                  wanted = true;
               }
            }
         }

         long deadline = now + 900000L;
         if (!STALE.isEmpty()) {
            LongIterator iterator = STALE.iterator();

            while (iterator.hasNext() && System.nanoTime() < deadline) {
               long staleKey = iterator.nextLong();
               iterator.remove();
               int staleSectionX = ChunkSectionPos.unpackX(staleKey);
               int staleSectionY = ChunkSectionPos.unpackY(staleKey);
               int staleSectionZ = ChunkSectionPos.unpackZ(staleKey);
               if (SNAPS.containsKey(staleKey)) {
                  SNAPS.put(staleKey, read(world, staleSectionX, staleSectionY, staleSectionZ));
                  wanted = true;
               }

               if (MOVED.remove(staleKey)) {
                  for (Lamp other : lamps) {
                     if (other.gone == 0L && touches(other, staleSectionX, staleSectionY, staleSectionZ)) {
                        other.stamp++;
                     }
                  }
               }
            }
         }

         int submitted = 0;

         for (Lamp lamp : lamps) {
            if (submitted >= 24 || System.nanoTime() > deadline) {
               break;
            }

            if (lamp.gone == 0L && lamp.spreadStamp != lamp.stamp && lamp.pendingStamp != lamp.stamp && nearField(lamp)) {
               submitSpread(world, lamp);
               submitted++;
            }
         }

         boolean changed = false;

         for (Lamp watched : lamps) {
            if (FullbrightEngine.changing(watched, now)) {
               changed = true;
               break;
            }
         }

         if ((wanted || changed) && now - lastAssembly >= 125000000L && !ASSEMBLING.get()) {
            LightField.SectionLight[] snapshots = new LightField.SectionLight[256];
            int baseSectionX = fieldX >> 4;
            int baseSectionY = fieldY >> 4;
            int baseSectionZ = fieldZ >> 4;
            boolean complete = true;

            for (int i = 0; i < 4 && complete; i++) {
               for (int k = 0; k < 8 && complete; k++) {
                  for (int j = 0; j < 8; j++) {
                     long sectionKey = ChunkSectionPos.asLong(baseSectionX + j, baseSectionY + i, baseSectionZ + k);
                     LightField.SectionLight sectionLight = SNAPS.get(sectionKey);
                     if (sectionLight == null) {
                        if (System.nanoTime() > deadline + 900000L) {
                           complete = false;
                           break;
                        }

                        sectionLight = need(world, baseSectionX + j, baseSectionY + i, baseSectionZ + k);
                     }

                     snapshots[(i * 8 + k) * 8 + j] = sectionLight;
                  }
               }
            }

            if (complete) {
               ArrayList<dev.koth.visuals.render.fullbright.LightField.LightJob> lightJobs = new ArrayList<>();

               for (Lamp lit : lamps) {
                  LightField.LightSpread spread = lit.spread;
                  float intensity = FullbrightEngine.lightOf(lit, now) * strength(lit);
                  if (spread != null && intensity > 0.002F) {
                     lightJobs.add(new LightField.LightJob(spread, intensity, lit.street()));
                  }
               }

               wanted = false;
               lastAssembly = now;
               ASSEMBLING.set(true);
               int assembleX = fieldX;
               int assembleY = fieldY;
               int assembleZ = fieldZ;
               long gen = generation;
               worker().execute(() -> {
                  try {
                     assemble(assembleX, assembleY, assembleZ, snapshots, lightJobs, gen);
                  } catch (Throwable error) {
                     KothBase.LOGGER.error("KOTH fullbright: the light field failed", error);
                  } finally {
                     ASSEMBLING.set(false);
                  }
               });
            }
         }
      }
   }

   static String describe(Lamp lamp) {
      LightField.LightSpread spread = lamp.spread;
      if (spread == null) {
         return "no light yet (reaches the field: " + nearField(lamp) + ", field at " + fieldX + " " + fieldY + " " + fieldZ + ")";
      } else {
         int size = spread.n;
         int area = size * size;
         int brightest = 0;
         int dx = (int)Math.floor(lamp.lightX()) - spread.x0;
         int dz = (int)Math.floor(lamp.lightZ()) - spread.z0;
         int[] columnMax = new int[size];
         Arrays.fill(columnMax, -1);

         for (int cell : spread.cells) {
            int index = cell >>> 8;
            int level = cell & 0xFF;
            brightest = Math.max(brightest, level);
            if (index % size == dx && index / size % size == dz) {
               columnMax[index / area] = level;
            }
         }

         StringBuilder builder = new StringBuilder();

         for (int y = size - 1; y >= 0; y--) {
            if (columnMax[y] >= 0) {
               builder.append(spread.y0 + y).append('=').append(columnMax[y]).append(' ');
            }
         }

         return spread.cells.length + " cells, brightest " + brightest + ", under it " + builder + "(field at " + fieldX + " " + fieldY + " " + fieldZ + ")";
      }
   }

   private static boolean nearField(Lamp lamp) {
      float radius = reach(lamp) + 1.0F;
      return lamp.lightX() + radius >= fieldX
         && lamp.lightX() - radius < fieldX + 128
         && lamp.lightY() + radius >= fieldY
         && lamp.lightY() - radius < fieldY + 64
         && lamp.lightZ() + radius >= fieldZ
         && lamp.lightZ() - radius < fieldZ + 128;
   }

   private static boolean touches(Lamp other, int sectionX, int sectionY, int sectionZ) {
      float radius = reach(other) + 1.0F;
      return other.lightX() + radius >= sectionX * 16
         && other.lightX() - radius < sectionX * 16 + 16
         && other.lightY() + radius >= sectionY * 16
         && other.lightY() - radius < sectionY * 16 + 16
         && other.lightZ() + radius >= sectionZ * 16
         && other.lightZ() - radius < sectionZ * 16 + 16;
   }

   private static void forgetFar() {
      int minX = (fieldX >> 4) - 2;
      int minY = (fieldY >> 4) - 2;
      int minZ = (fieldZ >> 4) - 2;
      int maxX = minX + 8 + 4;
      int maxY = minY + 4 + 4;
      int maxZ = minZ + 8 + 4;
      DROP.clear();
      ObjectIterator iterator = SNAPS.long2ObjectEntrySet().iterator();

      while (iterator.hasNext()) {
         Entry entry = (Entry)iterator.next();
         long key = entry.getLongKey();
         int sectionX = ChunkSectionPos.unpackX(key);
         int sectionY = ChunkSectionPos.unpackY(key);
         int sectionZ = ChunkSectionPos.unpackZ(key);
         if (sectionX < minX || sectionX >= maxX || sectionY < minY || sectionY >= maxY || sectionZ < minZ || sectionZ >= maxZ) {
            DROP.add(key);
         }
      }

      for (int i = 0; i < DROP.size(); i++) {
         SNAPS.remove(DROP.getLong(i));
      }
   }

   static void blockChanged(int blockX, int blockY, int blockZ) {
      long key = ChunkSectionPos.asLong(blockX >> 4, blockY >> 4, blockZ >> 4);
      if (SNAPS.containsKey(key)) {
         STALE.add(key);
         MOVED.add(key);
      }
   }

   static void lightChanged(ChunkSectionPos chunkSectionPos) {
      long key = chunkSectionPos.asLong();
      if (SNAPS.containsKey(key)) {
         STALE.add(key);
      }
   }

   static void chunkChanged(ClientWorld world, int chunkX, int chunkZ) {
      for (int sectionY = world.getBottomSectionCoord() - 1; sectionY <= world.getTopSectionCoord() + 1; sectionY++) {
         long key = ChunkSectionPos.asLong(chunkX, sectionY, chunkZ);
         if (SNAPS.containsKey(key)) {
            STALE.add(key);
            MOVED.add(key);
         }
      }
   }

   static {
      ArrayList<int[]> steps = new ArrayList<>();

      for (int dy = -1; dy <= 1; dy++) {
         for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
               int manhattan = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
               if (manhattan > 0) {
                  steps.add(new int[]{dx, dy, dz, manhattan == 1 ? 10 : (manhattan == 2 ? 14 : 17)});
               }
            }
         }
      }

      STEPS = steps.toArray(new int[0][]);
      READY = new AtomicReference<>();
      FREE = new ArrayBlockingQueue<>(3);
      ASSEMBLING = new AtomicBoolean();
      fieldX = Integer.MIN_VALUE;
      DROP = new LongArrayList();
   }

   record LightTexture(ByteBuffer texels, int x, int y, int z, long generation) {
   }

   static final class LightSpread {
      final int x0;
      final int y0;
      final int z0;
      final int n;
      final int[] cells;

      LightSpread(int originX, int originY, int originZ, int size, int[] cells) {
         this.x0 = originX;
         this.y0 = originY;
         this.z0 = originZ;
         this.n = size;
         this.cells = cells;
      }
   }

   private record LightJob(LightField.LightSpread spread, float strength, boolean street) {
   }

   private record LampStamp(Lamp lamp, int stamp, long generation, LightField.LightSpread spread) {
   }

   static final class SectionLight {
      final boolean loaded;
      @Nullable
      final PalettedContainer<BlockState> states;
      @Nullable
      final ChunkNibbleArray block;
      @Nullable
      final ChunkNibbleArray sky;
      final int skyFill;
      @Nullable
      private byte[] damp;
      @Nullable
      private byte[] light;

      SectionLight(boolean loaded, @Nullable PalettedContainer<BlockState> states, @Nullable ChunkNibbleArray chunkNibbleArray, @Nullable ChunkNibbleArray sky, int skyFill) {
         this.loaded = loaded;
         this.states = states;
         this.block = chunkNibbleArray;
         this.sky = sky;
         this.skyFill = skyFill;
      }

      byte[] damp() {
         byte[] damp = this.damp;
         if (damp == null) {
            damp = new byte[4096];
            if (!this.loaded) {
               Arrays.fill(damp, (byte)15);
            } else if (this.states != null) {
               for (int i = 0; i < 4096; i++) {
                  damp[i] = (byte)Math.min(15, (this.states.get(i & 15, i >> 8, i >> 4 & 15)).getOpacity());
               }
            }

            this.damp = damp;
         }

         return damp;
      }

      byte[] light() {
         byte[] light = this.light;
         if (light == null) {
            light = new byte[4096];

            for (int i = 0; i < 4096; i++) {
               int x = i & 15;
               int y = i >> 8;
               int z = i >> 4 & 15;
               int block = this.block == null ? 0 : this.block.get(x, y, z);
               int sky = this.sky == null ? this.skyFill : this.sky.get(x, y, z);
               light[i] = (byte)(block << 4 | sky);
            }

            this.light = light;
         }

         return light;
      }
   }
}
