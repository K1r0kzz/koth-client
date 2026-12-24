package dev.koth.visuals.render.fullbright;

import dev.koth.visuals.module.ModuleManager;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.block.AbstractBlock.AbstractBlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.world.LightType;
import net.minecraft.world.Heightmap.Type;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.render.FullbrightModule;
final class LampPlanner {
   private static final long BUDGET = 1400000L;
   private static final int STREET_RANGE = 96;
   private static final int CAVE_RANGE = 48;
   private static final int CAVE_UP = 24;
   private static final int CAVE_HEIGHT = 8;
   private static final int REPLAN = 6;
   private static final long SALT = 104376027650619L;
   private static final Long2ObjectOpenHashMap<LampPlanner.PlannedLamp> STREETS = new Long2ObjectOpenHashMap();
   private static final Long2ObjectOpenHashMap<LampPlanner.PlannedLamp> CAVES = new Long2ObjectOpenHashMap();
   private static final LongArrayList QUEUE = new LongArrayList();
   private static final LongArrayList URGENT = new LongArrayList();
   private static final LongOpenHashSet QUEUED = new LongOpenHashSet();
   private static int queueAt;
   static final List<Lamp> LAMPS = new ArrayList<>();
   private static int version;
   @Nullable
   private static ClientWorld lastLevel;
   private static int planX = Integer.MIN_VALUE;
   private static int planY;
   private static int planZ;
   private static String plannedLook = "";
   private static int spacing = 14;
   private static int caveSpacing = 12;
   private static boolean underground = true;
   private static String streets = "Mixed";
   private static final Mutable PROBE = new Mutable();
   private static final Mutable SECOND_PROBE = new Mutable();
   private static int probeAt;

   private LampPlanner() {
   }

   static int version() {
      return version;
   }

   static int pending() {
      return QUEUE.size() - queueAt + URGENT.size();
   }

   static void tick(boolean active) {
      MinecraftClient client = MinecraftClient.getInstance();
      ClientWorld world = client.world;
      long now = System.nanoTime();
      if (world != lastLevel) {
         lastLevel = world;
         clearNow();
      }

      if (active && world != null && client.player != null) {
         FullbrightModule fullbrightModule = ModuleManager.FULLBRIGHT;
         String lookKey = fullbrightModule.amount.get() + "|" + fullbrightModule.streets.get() + "|" + fullbrightModule.underground.enabled();
         if (!lookKey.equals(plannedLook)) {
            plannedLook = lookKey;
            spacing = fullbrightModule.spacing();
            String text = fullbrightModule.amount.get();

            caveSpacing = switch (text) {
               case "Few" -> 16;
               case "Many" -> 9;
               default -> 12;
            };
            underground = fullbrightModule.underground.enabled();
            streets = fullbrightModule.streets.get();
            leaveAll(now);
            STREETS.clear();
            CAVES.clear();
            resetQueue();
            planX = Integer.MIN_VALUE;
         }

         Vec3d cameraPos = client.gameRenderer.getCamera().isReady() ? client.gameRenderer.getCamera().getCameraPos() : client.player.getEntityPos();
         int posX = (int)Math.floor(cameraPos.x);
         int posY = (int)Math.floor(cameraPos.y);
         int posZ = (int)Math.floor(cameraPos.z);
         if (planX == Integer.MIN_VALUE || Math.abs(posX - planX) + Math.abs(posZ - planZ) >= 6 || Math.abs(posY - planY) >= 6) {
            plan(world, posX, posY, posZ, client.options.getClampedViewDistance(), now);
         }

         long deadline = now + 1400000L;

         while (System.nanoTime() < deadline) {
            long cellKey;
            if (!URGENT.isEmpty()) {
               cellKey = URGENT.removeLong(URGENT.size() - 1);
            } else {
               if (queueAt >= QUEUE.size()) {
                  break;
               }

               cellKey = QUEUE.getLong(queueAt++);
            }

            QUEUED.remove(cellKey);
            boolean isStreet = (cellKey & 1L) == 0L;
            LampPlanner.PlannedLamp plannedLamp = (isStreet ? STREETS : CAVES).get(cellKey);
            if (plannedLamp != null) {
               work(world, plannedLamp, now);
            }
         }

         if (queueAt >= QUEUE.size() && queueAt > 0) {
            QUEUE.clear();
            queueAt = 0;
         }

         reprobe(world);
         sweep(now);
      } else {
         leaveAll(now);
         sweep(now);
      }
   }

   private static void reprobe(ClientWorld world) {
      int lampCount = LAMPS.size();

      for (int i = 0; i < Math.min(6, lampCount); i++) {
         probeAt = (probeAt + 1) % lampCount;
         probe(world, LAMPS.get(probeAt));
      }
   }

   static void probe(ClientWorld world, Lamp lamp) {
      BlockPos ofFloored = BlockPos.ofFloored(lamp.lightX(), lamp.lightY(), lamp.lightZ());
      lamp.blockLight = world.getLightLevel(LightType.BLOCK, ofFloored);
      lamp.skyLight = world.getLightLevel(LightType.SKY, ofFloored);
   }

   private static void resetQueue() {
      QUEUE.clear();
      URGENT.clear();
      QUEUED.clear();
      queueAt = 0;
   }

   private static void plan(ClientWorld world, int centerX, int centerY, int centerZ, int viewDistance, long now) {
      planX = centerX;
      planY = centerY;
      planZ = centerZ;
      int radius = Math.min(96, Math.max(32, viewDistance * 16 - 8));
      ArrayList<long[]> results = new ArrayList();
      int minCellX = Math.floorDiv(centerX - radius, spacing);
      int maxCellX = Math.floorDiv(centerX + radius, spacing);
      int minCellZ = Math.floorDiv(centerZ - radius, spacing);
      int maxCellZ = Math.floorDiv(centerZ + radius, spacing);
      LongOpenHashSet streetCellKeys = new LongOpenHashSet();

      for (int gridX = minCellX; gridX <= maxCellX; gridX++) {
         for (int gridZ = minCellZ; gridZ <= maxCellZ; gridZ++) {
            double dx = (gridX + 0.5) * spacing - centerX;
            double dz = (gridZ + 0.5) * spacing - centerZ;
            double distSq = dx * dx + dz * dz;
            if (!(distSq > (double)(radius + spacing) * (radius + spacing))) {
               long streetCellKey = streetKey(gridX, gridZ);
               streetCellKeys.add(streetCellKey);
               if (!STREETS.containsKey(streetCellKey)) {
                  STREETS.put(streetCellKey, new LampPlanner.PlannedLamp(streetCellKey, true, gridX, 0, gridZ));
                  results.add(new long[]{streetCellKey, (long)distSq});
               }
            }
         }
      }

      dropUnwanted(STREETS, streetCellKeys, now);
      streetCellKeys.clear();
      if (underground) {
         int bottomY = world.getBottomY();
         int topY = world.getTopYInclusive();
         minCellX = Math.floorDiv(centerX - 48, caveSpacing);
         maxCellX = Math.floorDiv(centerX + 48, caveSpacing);
         minCellZ = Math.floorDiv(centerZ - 48, caveSpacing);
         maxCellZ = Math.floorDiv(centerZ + 48, caveSpacing);
         int minCaveSection = Math.floorDiv(Math.max(bottomY, centerY - 24), 8);
         int maxCaveSection = Math.floorDiv(Math.min(topY, centerY + 24), 8);

         for (int caveX = minCellX; caveX <= maxCellX; caveX++) {
            for (int caveZ = minCellZ; caveZ <= maxCellZ; caveZ++) {
               for (int caveY = minCaveSection; caveY <= maxCaveSection; caveY++) {
                  double caveDx = (caveX + 0.5) * caveSpacing - centerX;
                  double caveDy = (caveY + 0.5) * 8.0 - centerY;
                  double caveDz = (caveZ + 0.5) * caveSpacing - centerZ;
                  double caveDistSq = caveDx * caveDx + caveDz * caveDz + caveDy * caveDy * 2.0;
                  if (!(caveDx * caveDx + caveDz * caveDz > (double)(48 + caveSpacing) * (48 + caveSpacing))) {
                     long caveCellKey = caveKey(caveX, caveY, caveZ);
                     streetCellKeys.add(caveCellKey);
                     if (!CAVES.containsKey(caveCellKey)) {
                        CAVES.put(caveCellKey, new LampPlanner.PlannedLamp(caveCellKey, false, caveX, caveY, caveZ));
                        results.add(new long[]{caveCellKey, (long)(caveDistSq * 0.8)});
                     }
                  }
               }
            }
         }
      }

      dropUnwanted(CAVES, streetCellKeys, now);
      results.sort((left, right) -> Long.compare(left[1], right[1]));
      LongArrayList queuedKeys = new LongArrayList();

      for (int queueIndex = queueAt; queueIndex < QUEUE.size(); queueIndex++) {
         long queuedKey = QUEUE.getLong(queueIndex);
         if (!STREETS.containsKey(queuedKey) && !CAVES.containsKey(queuedKey)) {
            QUEUED.remove(queuedKey);
         } else {
            queuedKeys.add(queuedKey);
         }
      }

      QUEUE.clear();
      queueAt = 0;
      int oldIndex = 0;
      int candidateIndex = 0;

      while (oldIndex < queuedKeys.size() || candidateIndex < results.size()) {
         if (candidateIndex < results.size() && (oldIndex >= queuedKeys.size() || distance(queuedKeys.getLong(oldIndex), centerX, centerY, centerZ) > (results.get(candidateIndex))[1])) {
            long newKey = (results.get(candidateIndex++))[0];
            if (QUEUED.add(newKey)) {
               QUEUE.add(newKey);
            }
         } else {
            QUEUE.add(queuedKeys.getLong(oldIndex++));
         }
      }
   }

   private static long distance(long cellKey, int x, int y, int z) {
      LampPlanner.PlannedLamp plannedLamp = ((cellKey & 1L) == 0L ? STREETS : CAVES).get(cellKey);
      if (plannedLamp == null) {
         return Long.MAX_VALUE;
      } else if (plannedLamp.street) {
         double dx = (plannedLamp.cx + 0.5) * spacing - x;
         double dz = (plannedLamp.cz + 0.5) * spacing - z;
         return (long)(dx * dx + dz * dz);
      } else {
         double dx = (plannedLamp.cx + 0.5) * caveSpacing - x;
         double dy = (plannedLamp.cy + 0.5) * 8.0 - y;
         double dz = (plannedLamp.cz + 0.5) * caveSpacing - z;
         return (long)((dx * dx + dz * dz + dy * dy * 2.0) * 0.8);
      }
   }

   private static void dropUnwanted(Long2ObjectOpenHashMap<LampPlanner.PlannedLamp> map, LongOpenHashSet streetCellKeys, long now) {
      ObjectIterator fastIterator = map.long2ObjectEntrySet().fastIterator();

      while (fastIterator.hasNext()) {
         Entry entry = (Entry)fastIterator.next();
         if (!streetCellKeys.contains(entry.getLongKey())) {
            LampPlanner.PlannedLamp plannedLamp = (LampPlanner.PlannedLamp)entry.getValue();
            if (plannedLamp.lamp != null) {
               leave(plannedLamp.lamp, now);
            }

            fastIterator.remove();
         }
      }
   }

   private static void work(ClientWorld world, LampPlanner.PlannedLamp plannedLamp, long now) {
      LampPlanner.Plan plan = plannedLamp.street ? street(world, plannedLamp) : cave(world, plannedLamp);
      if (plan != LampPlanner.Plan.PENDING) {
         plannedLamp.known = true;
         Lamp lamp = plan.lamp;
         if (plannedLamp.lamp == null || lamp == null || !plannedLamp.lamp.same(lamp)) {
            if (plannedLamp.lamp != null) {
               leave(plannedLamp.lamp, now);
            }

            plannedLamp.lamp = lamp;
            if (lamp != null) {
               lamp.born = now;
               probe(world, lamp);
               FullbrightEngine.born(lamp, now);
               LAMPS.add(lamp);
               version++;
            }
         }
      }
   }

   private static void leave(Lamp lamp, long now) {
      if (lamp.gone == 0L) {
         lamp.gone = now;
         version++;
      }
   }

   private static void leaveAll(long now) {
      for (Lamp lamp : LAMPS) {
         leave(lamp, now);
      }

      if (!STREETS.isEmpty() || !CAVES.isEmpty()) {
         STREETS.clear();
         CAVES.clear();
         resetQueue();
         planX = Integer.MIN_VALUE;
      }
   }

   private static void sweep(long now) {
      if (LAMPS.removeIf(lit -> lit.gone != 0L && FullbrightEngine.goneFor(lit, now) >= 1.0F)) {
         version++;
      }
   }

   static void clearNow() {
      LAMPS.clear();
      STREETS.clear();
      CAVES.clear();
      resetQueue();
      planX = Integer.MIN_VALUE;
      plannedLook = "";
      version++;
   }

   static void blockChanged(BlockPos pos) {
      if (!STREETS.isEmpty() || !CAVES.isEmpty()) {
         int x = pos.getX();
         int y = pos.getY();
         int z = pos.getZ();

         for (int streetX = Math.floorDiv(x - 3, spacing); streetX <= Math.floorDiv(x + 3, spacing); streetX++) {
            for (int streetZ = Math.floorDiv(z - 3, spacing); streetZ <= Math.floorDiv(z + 3, spacing); streetZ++) {
               urgent(streetKey(streetX, streetZ));
            }
         }

         for (int caveX = Math.floorDiv(x - 1, caveSpacing); caveX <= Math.floorDiv(x + 1, caveSpacing); caveX++) {
            for (int caveZ = Math.floorDiv(z - 1, caveSpacing); caveZ <= Math.floorDiv(z + 1, caveSpacing); caveZ++) {
               for (int caveY = Math.floorDiv(y - 2, 8); caveY <= Math.floorDiv(y + 11, 8); caveY++) {
                  urgent(caveKey(caveX, caveY, caveZ));
               }
            }
         }
      }
   }

   static void chunkLoaded(int chunkX, int chunkZ) {
      if (!STREETS.isEmpty() || !CAVES.isEmpty()) {
         int minX = chunkX * 16 - 3;
         int maxX = chunkX * 16 + 18;
         int minZ = chunkZ * 16 - 3;
         int maxZ = chunkZ * 16 + 18;
         ObjectIterator iterator = STREETS.values().iterator();

         while (iterator.hasNext()) {
            LampPlanner.PlannedLamp streetCell = (LampPlanner.PlannedLamp)iterator.next();
            int cellX = streetCell.cx * spacing;
            int cellZ = streetCell.cz * spacing;
            if (cellX <= maxX && cellX + spacing >= minX && cellZ <= maxZ && cellZ + spacing >= minZ) {
               urgent(streetCell.key);
            }
         }

         iterator = CAVES.values().iterator();

         while (iterator.hasNext()) {
            LampPlanner.PlannedLamp caveCell = (LampPlanner.PlannedLamp)iterator.next();
            int caveX = caveCell.cx * caveSpacing;
            int caveZ = caveCell.cz * caveSpacing;
            if (caveX <= maxX && caveX + caveSpacing >= minX && caveZ <= maxZ && caveZ + caveSpacing >= minZ) {
               urgent(caveCell.key);
            }
         }
      }
   }

   static void chunkUnloaded(int chunkX, int chunkZ) {
      boolean removed = false;

      for (Lamp lamp : LAMPS) {
         if (Math.floorDiv((int)Math.floor(lamp.x), 16) == chunkX && Math.floorDiv((int)Math.floor(lamp.z), 16) == chunkZ) {
            lamp.gone = 1L;
            removed = true;
         }
      }

      if (removed) {
         ObjectIterator iterator = STREETS.values().iterator();

         while (iterator.hasNext()) {
            LampPlanner.PlannedLamp streetCell = (LampPlanner.PlannedLamp)iterator.next();
            if (streetCell.lamp != null && streetCell.lamp.gone == 1L) {
               streetCell.lamp = null;
               streetCell.known = false;
            }
         }

         iterator = CAVES.values().iterator();

         while (iterator.hasNext()) {
            LampPlanner.PlannedLamp caveCell = (LampPlanner.PlannedLamp)iterator.next();
            if (caveCell.lamp != null && caveCell.lamp.gone == 1L) {
               caveCell.lamp = null;
               caveCell.known = false;
            }
         }

         LAMPS.removeIf(stale -> stale.gone == 1L);
         version++;
      }
   }

   private static void urgent(long key) {
      if ((STREETS.containsKey(key) || CAVES.containsKey(key)) && QUEUED.add(key)) {
         URGENT.add(key);
      }
   }

   private static long streetKey(int x, int z) {
      return (x & 16777215L) << 25 | (z & 16777215L) << 1;
   }

   private static long caveKey(int x, int y, int z) {
      return (x & 1048575L) << 37 | (z & 1048575L) << 17 | (y & 65535L) << 1 | 1L;
   }

   private static long hash(long a, long b, long c) {
      long h = 104376027650619L ^ a * -7046029254386353131L ^ b * -4417276706812531889L ^ c * 1609587929392839161L;
      h ^= h >>> 33;
      h *= -49064778989728563L;
      h ^= h >>> 33;
      h *= -4265267296055464877L;
      return h ^ h >>> 33;
   }

   private static float unit(long hashValue) {
      return (float)(hashValue >>> 40) / 1.6777216E7F;
   }

   private static boolean loaded(ClientWorld world, int x, int z) {
      return world.getChunkManager().isChunkLoaded(ChunkSectionPos.getSectionCoord(x), ChunkSectionPos.getSectionCoord(z));
   }

   private static boolean open(ClientWorld world, BlockPos headPos) {
      BlockState blockState = world.getBlockState(headPos);
      if (blockState.isAir()) {
         return true;
      } else {
         return blockState.getFluidState().isEmpty() && !blockState.isIn(BlockTags.LEAVES) ? blockState.getCollisionShape(world, headPos).isEmpty() : false;
      }
   }

   private static boolean air(ClientWorld world, BlockPos pos) {
      BlockState blockState = world.getBlockState(pos);
      return blockState.isAir()
         || blockState.getFluidState().isEmpty()
            && !blockState.isIn(BlockTags.LEAVES)
            && !blockState.blocksMovement()
            && !blockState.isOpaque()
            && blockState.getCollisionShape(world, pos).isEmpty();
   }

   private static boolean solid(ClientWorld world, BlockPos pos, Direction opposite) {
      BlockState blockState = world.getBlockState(pos);
      return !blockState.isAir() && blockState.getFluidState().isEmpty() && blockState.isSideSolidFullSquare(world, pos, opposite) && !blockState.isIn(BlockTags.LEAVES);
   }

   private static LampPlanner.Plan street(ClientWorld world, LampPlanner.PlannedLamp plannedLamp) {
      if (world.getDimension().hasCeiling()) {
         return LampPlanner.Plan.NONE;
      } else {
         int baseX = plannedLamp.cx * spacing;
         int baseZ = plannedLamp.cz * spacing;
         int inset = Math.max(2, spacing / 5);
         int span = Math.max(1, spacing - inset * 2);
         if (loaded(world, baseX - 2, baseZ - 2)
            && loaded(world, baseX + spacing + 2, baseZ - 2)
            && loaded(world, baseX - 2, baseZ + spacing + 2)
            && loaded(world, baseX + spacing + 2, baseZ + spacing + 2)) {
            LampAssets.LampModel model = streetModel(plannedLamp.cx, plannedLamp.cz);
            if (model == null) {
               return LampPlanner.Plan.NONE;
            } else {
               for (int i = 0; i < 7; i++) {
                  long seed = hash(plannedLamp.cx, plannedLamp.cz, i * 31L + 7L);
                  int x;
                  int z;
                  if (i == 0) {
                     x = baseX + spacing / 2 + (int)((unit(seed) - 0.5F) * span * 0.5F);
                     z = baseZ + spacing / 2 + (int)((unit(seed >>> 7) - 0.5F) * span * 0.5F);
                  } else {
                     x = baseX + inset + (int)(unit(seed) * span);
                     z = baseZ + inset + (int)(unit(seed >>> 7) * span);
                  }

                  Lamp lamp = streetAt(world, plannedLamp, model, x, z, seed);
                  if (lamp != null) {
                     return new LampPlanner.Plan(lamp);
                  }
               }

               return LampPlanner.Plan.NONE;
            }
         } else {
            return LampPlanner.Plan.PENDING;
         }
      }
   }

   @Nullable
   private static LampAssets.LampModel streetModel(int cellX, int cellZ) {
      String text = streets;

      int familyIndex = switch (text) {
         case "Classic" -> 0;
         case "Modern" -> 1;
         default -> unit(hash(Math.floorDiv(cellX, 3), Math.floorDiv(cellZ, 3), 991L)) < 0.5F ? 0 : 1;
      };
      List family = LampAssets.family(familyIndex);
      if (family.isEmpty()) {
         return null;
      } else {
         long seed = hash(Math.floorDiv(cellX, 3), Math.floorDiv(cellZ, 3), 1997L);
         int firstIndex = (int)Math.floorMod(seed, (long)family.size());
         int secondIndex = (int)Math.floorMod(seed >>> 20, (long)family.size());
         return unit(hash(cellX, cellZ, 4242L)) < 0.65F ? (LampAssets.LampModel)family.get(firstIndex) : (LampAssets.LampModel)family.get(secondIndex);
      }
   }

   @Nullable
   private static Lamp streetAt(ClientWorld world, LampPlanner.PlannedLamp plannedLamp, LampAssets.LampModel model, int x, int z, long seed) {
      int topY = world.getTopY(Type.MOTION_BLOCKING_NO_LEAVES, x, z);
      if (topY > world.getBottomY() + 1 && topY < world.getTopYInclusive() - 8) {
         Mutable probePos = PROBE.set(x, topY - 1, z);
         BlockState blockState = world.getBlockState(probePos);
         if (!blockState.isAir()
            && blockState.getFluidState().isEmpty()
            && !blockState.isIn(BlockTags.LEAVES)
            && !blockState.hasBlockEntity()
            && blockState.isOpaqueFullCube()
            && blockState.isSideSolidFullSquare(world, probePos, Direction.UP)) {
            for (int offset = 1; offset <= 3; offset++) {
               if (world.getBlockState(PROBE.set(x, topY - 1 - offset, z)).isAir()) {
                  return null;
               }
            }

            for (Direction direction : Direction.Type.HORIZONTAL) {
               int neighborTopY = world.getTopY(Type.MOTION_BLOCKING_NO_LEAVES, x + direction.getOffsetX(), z + direction.getOffsetZ());
               if (Math.abs(neighborTopY - topY) > 1) {
                  return null;
               }
            }

            int headroom = (int)Math.ceil(model.height()) + 1;

            for (int i = 0; i <= headroom; i++) {
               Mutable headPos = PROBE.set(x, topY + i, z);
               if (i <= 1 ? !open(world, headPos) : !air(world, headPos)) {
                  return null;
               }
            }

            int turns = 4;
            int startTurn = (int)Math.floorMod(seed >>> 13, 4L);

            for (int j = 0; j < turns; j++) {
               int turn = startTurn + j & 3;
               float angle = turn * (float) (Math.PI / 2);
               if (headsFree(world, model, x + 0.5, topY, z + 0.5, angle)) {
                  float jitter = unit(hash(x, z, 77L));
                  return new Lamp(0, model, x + 0.5, topY, z + 0.5, angle, 0, 1.0F, plannedLamp.key, jitter);
               }

               if (!model.oneSided() && j >= 1) {
                  break;
               }
            }

            return null;
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   private static boolean headsFree(ClientWorld world, LampAssets.LampModel model, double baseX, double baseY, double baseZ, float angle) {
      float sin = (float)Math.sin(angle);
      float cos = (float)Math.cos(angle);

      for (LampAssets.LampBounds head : model.heads) {
         double endX = baseX + head.x() * cos + head.z() * sin;
         double endZ = baseZ - head.x() * sin + head.z() * cos;
         double endY = baseY + head.y();
         int steps = Math.max(1, (int)Math.ceil(Math.hypot(endX - baseX, endZ - baseZ) * 2.0));

         for (int i = 0; i <= steps; i++) {
            double headsFreeSteps = (double)i / steps;
            double sampleX = baseX + (endX - baseX) * headsFreeSteps;
            double sampleZ = baseZ + (endZ - baseZ) * headsFreeSteps;

            for (int dy = -1; dy <= 0; dy++) {
               if (!air(world, SECOND_PROBE.set(Math.floor(sampleX), Math.floor(endY) + dy, Math.floor(sampleZ)))) {
                  return false;
               }
            }
         }

         if (!air(world, SECOND_PROBE.set(Math.floor(endX), Math.floor(endY) + 1.0, Math.floor(endZ)))) {
            return false;
         }
      }

      return true;
   }

   private static LampPlanner.Plan cave(ClientWorld world, LampPlanner.PlannedLamp plannedLamp) {
      int originX = plannedLamp.cx * caveSpacing;
      int originY = plannedLamp.cy * 8;
      int originZ = plannedLamp.cz * caveSpacing;
      if (loaded(world, originX - 1, originZ - 1)
         && loaded(world, originX + caveSpacing, originZ - 1)
         && loaded(world, originX - 1, originZ + caveSpacing)
         && loaded(world, originX + caveSpacing, originZ + caveSpacing)) {
         if (originY + 8 > world.getBottomY() + 2 && originY < world.getTopYInclusive() - 2) {
            if (!anyAir(world, originX, originY, originZ)) {
               return LampPlanner.Plan.NONE;
            } else {
               double centerX = originX + caveSpacing / 2.0;
               double centerY = originY + 4.0;
               double centerZ = originZ + caveSpacing / 2.0;
               boolean preferAlt = unit(hash(plannedLamp.cx, plannedLamp.cy * 7L + plannedLamp.cz, 313L)) < 0.4F;
               Lamp bestLamp = null;
               double bestDist = Double.MAX_VALUE;
               Lamp altLamp = null;
               double altDist = Double.MAX_VALUE;
               Mutable mutable = new Mutable();

               for (int blockY = originY; blockY < originY + 8; blockY++) {
                  for (int blockZ = originZ; blockZ < originZ + caveSpacing; blockZ++) {
                     for (int blockX = originX; blockX < originX + caveSpacing; blockX++) {
                        mutable.set(blockX, blockY, blockZ);
                        if (air(world, mutable) && world.getTopY(Type.MOTION_BLOCKING_NO_LEAVES, blockX, blockZ) > blockY + 1) {
                           double jitter = unit(hash(blockX, blockY * 31L + blockZ, 5150L)) * 1.5;
                           double score = (blockX + 0.5 - centerX) * (blockX + 0.5 - centerX)
                              + (blockZ + 0.5 - centerZ) * (blockZ + 0.5 - centerZ)
                              + (blockY + 0.5 - centerY) * (blockY + 0.5 - centerY) * 0.5
                              + jitter;
                           Lamp wallLamp = wallAt(world, plannedLamp, mutable);
                           if (wallLamp != null) {
                              double wallScore = score + (wallLamp.small() ? 6.0 : 0.0);
                              if (!preferAlt && wallScore < bestDist) {
                                 bestLamp = wallLamp;
                                 bestDist = wallScore;
                              } else if (preferAlt && wallScore < altDist) {
                                 altLamp = wallLamp;
                                 altDist = wallScore;
                              }
                           }

                           Lamp lanternLamp = lanternAt(world, plannedLamp, mutable);
                           if (lanternLamp != null) {
                              if (preferAlt && score < bestDist) {
                                 bestLamp = lanternLamp;
                                 bestDist = score;
                              } else if (!preferAlt && score + 3.0 < altDist) {
                                 altLamp = lanternLamp;
                                 altDist = score + 3.0;
                              }
                           }
                        }
                     }
                  }
               }

               Lamp chosen = bestLamp != null ? bestLamp : altLamp;
               return chosen == null ? LampPlanner.Plan.NONE : new LampPlanner.Plan(chosen);
            }
         } else {
            return LampPlanner.Plan.NONE;
         }
      } else {
         return LampPlanner.Plan.PENDING;
      }
   }

   private static boolean anyAir(ClientWorld world, int x, int y, int z) {
      int minSectionX = ChunkSectionPos.getSectionCoord(x);
      int maxSectionX = ChunkSectionPos.getSectionCoord(x + caveSpacing - 1);
      int minSectionY = ChunkSectionPos.getSectionCoord(y);
      int maxSectionY = ChunkSectionPos.getSectionCoord(y + 8 - 1);
      int minSectionZ = ChunkSectionPos.getSectionCoord(z);
      int maxSectionZ = ChunkSectionPos.getSectionCoord(z + caveSpacing - 1);

      for (int sectionX = minSectionX; sectionX <= maxSectionX; sectionX++) {
         for (int sectionZ = minSectionZ; sectionZ <= maxSectionZ; sectionZ++) {
            WorldChunk worldChunk = world.getChunkManager().getWorldChunk(sectionX, sectionZ, false);
            if (worldChunk != null) {
               for (int sectionY = minSectionY; sectionY <= maxSectionY; sectionY++) {
                  int sectionIndex = world.sectionCoordToIndex(sectionY);
                  if (sectionIndex >= 0 && sectionIndex < worldChunk.getSectionArray().length) {
                     ChunkSection chunkSection = worldChunk.getSectionArray()[sectionIndex];
                     if (chunkSection.isEmpty() || chunkSection.getBlockStateContainer().hasAny(AbstractBlockState::isAir)) {
                        return true;
                     }
                  }
               }
            }
         }
      }

      return false;
   }

   @Nullable
   private static Lamp wallAt(ClientWorld world, LampPlanner.PlannedLamp plannedLamp, BlockPos pos) {
      if (solid(world, PROBE.set(pos.getX(), pos.getY() - 2, pos.getZ()), Direction.UP) && open(world, PROBE.set(pos.getX(), pos.getY() - 1, pos.getZ()))) {
         long seed = hash(pos.getX(), pos.getY() * 131L + pos.getZ(), 909L);
         int startTurn = (int)Math.floorMod(seed, 4L);

         for (int i = 0; i < 4; i++) {
            Direction fromHorizontalQuarterTurns = Direction.fromHorizontalQuarterTurns(startTurn + i & 3);
            Mutable mutable = PROBE.set(pos.getX() + fromHorizontalQuarterTurns.getOffsetX(), pos.getY(), pos.getZ() + fromHorizontalQuarterTurns.getOffsetZ());
            if (solid(world, mutable, fromHorizontalQuarterTurns.getOpposite())
               && world.getBlockState(mutable).isOpaqueFullCube()
               && world.getBlockState(PROBE.set(pos.getX() + fromHorizontalQuarterTurns.getOffsetX(), pos.getY() - 1, pos.getZ() + fromHorizontalQuarterTurns.getOffsetZ())).isOpaqueFullCube()) {
               boolean headFree = air(world, PROBE.set(pos.getX(), pos.getY() + 1, pos.getZ()));
               boolean sideFree = air(world, PROBE.set(pos.getX() - fromHorizontalQuarterTurns.getOffsetX(), pos.getY(), pos.getZ() - fromHorizontalQuarterTurns.getOffsetZ()))
                  && air(world, PROBE.set(pos.getX() - fromHorizontalQuarterTurns.getOffsetX(), pos.getY() - 1, pos.getZ() - fromHorizontalQuarterTurns.getOffsetZ()));
               LampAssets.LampModel model;
               float scale;
               if (headFree && sideFree) {
                  model = wallModel(seed);
                  scale = 1.0F;
               } else {
                  model = LampAssets.byName("wall box");
                  scale = 0.72F;
               }

               if (model == null) {
                  return null;
               }

               double x = pos.getX() + 0.5 + fromHorizontalQuarterTurns.getOffsetX() * 0.5;
               double z = pos.getZ() + 0.5 + fromHorizontalQuarterTurns.getOffsetZ() * 0.5;
               double y = pos.getY() + (scale < 1.0F ? 0.62 : 0.55);
               float angle = (float)Math.atan2(-fromHorizontalQuarterTurns.getOffsetX(), -fromHorizontalQuarterTurns.getOffsetZ());
               float jitter = unit(hash(pos.getX(), pos.getY(), pos.getZ() * 3L + 1L));
               return new Lamp(1, model, x, y, z, angle, 0, scale, plannedLamp.key, jitter);
            }
         }

         return null;
      } else {
         return null;
      }
   }

   @Nullable
   private static LampAssets.LampModel wallModel(long seed) {
      List family = LampAssets.family(2);
      return family.isEmpty() ? null : (LampAssets.LampModel)family.get((int)Math.floorMod(seed >>> 9, (long)family.size()));
   }

   @Nullable
   private static Lamp lanternAt(ClientWorld world, LampPlanner.PlannedLamp plannedLamp, BlockPos pos) {
      if (!solid(world, PROBE.set(pos.getX(), pos.getY() + 1, pos.getZ()), Direction.DOWN)) {
         return null;
      } else {
         int gap = 0;

         while (gap < 12 && air(world, PROBE.set(pos.getX(), pos.getY() - gap - 1, pos.getZ()))) {
            gap++;
         }

         if (gap < 2) {
            return null;
         } else {
            int openSides = 0;

            for (Direction direction : Direction.Type.HORIZONTAL) {
               if (air(world, PROBE.set(pos.getX() + direction.getOffsetX(), pos.getY() - 1, pos.getZ() + direction.getOffsetZ()))) {
                  openSides++;
               }
            }

            if (openSides < 3) {
               return null;
            } else {
               LampAssets.LampModel model = LampAssets.lantern();
               if (model == null) {
                  return null;
               } else {
                  int variant = Math.max(0, Math.min(4, gap - 4));
                  float jitter = unit(hash(pos.getX(), pos.getY(), pos.getZ() * 5L + 3L));
                  return new Lamp(
                     2,
                     model,
                     pos.getX() + 0.5,
                     pos.getY() + 1.0,
                     pos.getZ() + 0.5,
                     (float)(Math.floorMod(pos.getX() + pos.getZ(), 4) * Math.PI / 8.0),
                     variant,
                     1.0F,
                     plannedLamp.key,
                     jitter
                  );
               }
            }
         }
      }
   }

   private static final class PlannedLamp {
      final long key;
      final boolean street;
      final int cx;
      final int cy;
      final int cz;
      @Nullable
      Lamp lamp;
      boolean known;

      PlannedLamp(long key, boolean street, int cx, int cy, int cz) {
         this.key = key;
         this.street = street;
         this.cx = cx;
         this.cy = cy;
         this.cz = cz;
      }
   }

   private record Plan(@Nullable Lamp lamp) {
      static final LampPlanner.Plan PENDING = new LampPlanner.Plan(null);
      static final LampPlanner.Plan NONE = new LampPlanner.Plan(null);
   }
}
