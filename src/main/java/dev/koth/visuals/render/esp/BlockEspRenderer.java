package dev.koth.visuals.render.esp;

import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.render.ColorUtil;
import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.shape.VoxelShape;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.render.BlockEsp;
final class BlockEspRenderer {
   private static final int MAX_BLOCKS = 6000;
   private static final float REBUILD = 0.2F;
   private static final Long2ObjectOpenHashMap<EspMark> MARKS = new Long2ObjectOpenHashMap();
   private static final EspStyle LOOK = new EspStyle();
   private static final List<EspMark> DRAW = new ArrayList<>();
   private static List<BlockEspRenderer.Vein> veins = List.of();
   private static Long2LongOpenHashMap keyOf = new Long2LongOpenHashMap();
   private static int builtVersion = -1;
   private static int builtGeneration = -1;
   private static boolean builtVeins;
   private static String builtColours = "";
   private static float sinceBuild;
   @Nullable
   private static ClientWorld lastLevel;

   private BlockEspRenderer() {
   }

   /** The marks of the last frame, for the ESP card of the HUD. */
   static List<EspMark> shown() {
      return DRAW;
   }

   static boolean active() {
      return ModuleManager.BLOCK_ESP.enabled() || !MARKS.isEmpty();
   }

   static void collect(VertexBatch batch, EspFrame frame, MinecraftClient client) {
      BlockEsp blockEsp = ModuleManager.BLOCK_ESP;
      if (client.world != lastLevel) {
         lastLevel = client.world;
         MARKS.clear();
         veins = List.of();
         builtVersion = -1;
      }

      boolean enabled = blockEsp.enabled();
      float floatValue = blockEsp.range.floatValue();
      sinceBuild = sinceBuild + frame.dt;
      String text = blockEsp.colours.get() + blockEsp.color.argb();
      if (enabled
         && client.world != null
         && (
            BlockEspScanner.version() != builtVersion
               || builtGeneration != blockEsp.blocks.generation()
               || builtVeins != blockEsp.veins.enabled()
               || !text.equals(builtColours)
         )
         && sinceBuild >= 0.2F) {
         build(client.world, blockEsp, frame, floatValue);
         builtColours = text;
         sinceBuild = 0.0F;
      }

      ObjectIterator iterator = MARKS.values().iterator();

      while (iterator.hasNext()) {
         EspMark espMark = (EspMark)iterator.next();
         espMark.present = false;
      }

      if (enabled) {
         for (BlockEspRenderer.Vein vein : veins) {
            double deltaTx = vein.tx - frame.camX;
            double deltaTy = vein.ty - frame.camY;
            double deltaTz = vein.tz - frame.camZ;
            double length = Math.sqrt(deltaTx * deltaTx + deltaTy * deltaTy + deltaTz * deltaTz);
            if (!(length > floatValue)) {
               EspMark espMark = MARKS.get(vein.key);
               if (espMark == null) {
                  espMark = new EspMark();
                  MARKS.put(vein.key, espMark);
               }

               espMark.box(vein.minX, vein.minY, vein.minZ, vein.maxX, vein.maxY, vein.maxZ);
               espMark.tx = vein.tx;
               espMark.ty = vein.ty;
               espMark.tz = vein.tz;
               espMark.color = vein.color;
               espMark.data = vein;
               espMark.present = true;
            }
         }
      }

      DRAW.clear();
      iterator = MARKS.values().iterator();

      while (iterator.hasNext()) {
         EspMark espMark = (EspMark)iterator.next();
         espMark.step(frame.dt);
         if (espMark.present) {
            double deltaTx = espMark.tx - frame.camX;
            double deltaTy = espMark.ty - frame.camY;
            double deltaTz = espMark.tz - frame.camZ;
            espMark.distance = Math.sqrt(deltaTx * deltaTx + deltaTy * deltaTy + deltaTz * deltaTz);
            DRAW.add(espMark);
         }
      }

      MARKS.values().removeIf(EspMark::gone);
      if (!DRAW.isEmpty()) {
         LOOK.boxes(blockEsp);
         DRAW.sort(Comparator.comparingDouble(espMark -> espMark.distance));

         for (int i = 0; i < DRAW.size(); i++) {
            EspMark espMark = DRAW.get(i);
            float smoothstep = 1.0F - EspGeometry.smoothstep(floatValue * 0.85F, floatValue, (float)espMark.distance);
            if (!(smoothstep <= 0.001F)) {
               int withAlpha = ColorUtil.withAlpha(espMark.color, smoothstep);
               BlockEspRenderer.Vein vein = (BlockEspRenderer.Vein)espMark.data;
               if (i < 4096) {
                  if (vein != null && vein.outline) {
                     EspGeometry.filledVein(
                        batch,
                        frame,
                        LOOK,
                        vein.faces.elements(),
                        vein.faces.size() / 12,
                        vein.sides.elements(),
                        vein.edges.elements(),
                        vein.edges.size() / 6,
                        withAlpha,
                        espMark.flash
                     );
                  } else {
                     EspGeometry.filled(batch, frame, LOOK, espMark.minX, espMark.minY, espMark.minZ, espMark.maxX, espMark.maxY, espMark.maxZ, withAlpha, espMark.flash);
                  }
               }

               if (LOOK.tracers) {
                  EspGeometry.tracer(batch, frame, LOOK, espMark.tx, espMark.ty, espMark.tz, withAlpha, 1.0F);
               }
            }
         }
      }
   }

   private static void build(ClientWorld world, BlockEsp blockEsp, EspFrame frame, float floatValue) {
      builtVersion = BlockEspScanner.version();
      builtGeneration = blockEsp.blocks.generation();
      builtVeins = blockEsp.veins.enabled();
      double maxDeltaUnpackLongX = floatValue + 8.0;
      LongArrayList longKeys = new LongArrayList();
      DoubleArrayList buildDeltaUnpackLongXs = new DoubleArrayList();
      Long2ObjectOpenHashMap map = new Long2ObjectOpenHashMap();
      ObjectIterator iterator = BlockEspScanner.found().long2ObjectEntrySet().iterator();

      while (iterator.hasNext()) {
         Entry entry = (Entry)iterator.next();
         ObjectIterator objectIterator = ((Long2ObjectOpenHashMap)entry.getValue()).long2ObjectEntrySet().iterator();

         while (objectIterator.hasNext()) {
            Entry buildEntry = (Entry)objectIterator.next();
            long longKey = buildEntry.getLongKey();
            double deltaUnpackLongX = BlockPos.unpackLongX(longKey) + 0.5 - frame.camX;
            double deltaUnpackLongY = BlockPos.unpackLongY(longKey) + 0.5 - frame.camY;
            double deltaUnpackLongZ = BlockPos.unpackLongZ(longKey) + 0.5 - frame.camZ;
            double buildDeltaUnpackLongX = deltaUnpackLongX * deltaUnpackLongX + deltaUnpackLongY * deltaUnpackLongY + deltaUnpackLongZ * deltaUnpackLongZ;
            if (buildDeltaUnpackLongX <= maxDeltaUnpackLongX * maxDeltaUnpackLongX) {
               longKeys.add(longKey);
               buildDeltaUnpackLongXs.add(buildDeltaUnpackLongX);
               map.put(longKey, (Block)buildEntry.getValue());
            }
         }
      }

      if (longKeys.size() > 6000) {
         Integer[] numbers = new Integer[longKeys.size()];

         for (int i = 0; i < numbers.length; i++) {
            numbers[i] = i;
         }

         Arrays.sort(numbers, (number, innerNumber) -> Double.compare(buildDeltaUnpackLongXs.getDouble(number), buildDeltaUnpackLongXs.getDouble(innerNumber)));
         LongArrayList longs = new LongArrayList(6000);

         for (int j = 0; j < 6000; j++) {
            longs.add(longKeys.getLong(numbers[j]));
         }

         map.keySet().retainAll(new LongOpenHashSet(longs));
         longKeys = longs;
      }

      Long2IntOpenHashMap buildMap = new Long2IntOpenHashMap();
      LongOpenHashSet seen = new LongOpenHashSet();
      Mutable mutable = new Mutable();

      for (int k = 0; k < longKeys.size(); k++) {
         long pos = longKeys.getLong(k);
         Block block = (Block)map.get(pos);
         int customColor = blockEsp.blocks.customColor(Registries.BLOCK.getId(block).toString());
         int tint = EspColors.of(blockEsp.colours, blockEsp.color, customColor == -1 ? BlockCatalog.color(block) : customColor & 16777215, Registries.BLOCK.getRawId(block));
         buildMap.put(pos, tint);
         BlockState blockState = world.getBlockState(mutable.set(pos));
         if (Block.isShapeFullCube(blockState.getOutlineShape(world, mutable))) {
            seen.add(pos);
         }
      }

      boolean enabled = blockEsp.veins.enabled();
      Long2LongOpenHashMap buildKeyOf = keyOf;
      Long2LongOpenHashMap otherKeyOf = new Long2LongOpenHashMap();
      LongOpenHashSet neighbors = new LongOpenHashSet();
      LongOpenHashSet times = new LongOpenHashSet();
      ArrayList<dev.koth.visuals.render.esp.BlockEspRenderer.Vein> results = new ArrayList<>();
      LongArrayFIFOQueue longArrayFIFOQueue = new LongArrayFIFOQueue();

      for (int index = 0; index < longKeys.size(); index++) {
         long time = longKeys.getLong(index);
         if (times.add(time)) {
            BlockEspRenderer.Vein vein = new BlockEspRenderer.Vein();
            vein.color = buildMap.get(time);
            vein.blocks.add(time);
            if (enabled && seen.contains(time)) {
               longArrayFIFOQueue.enqueue(time);

               while (!longArrayFIFOQueue.isEmpty()) {
                  long dequeueLong = longArrayFIFOQueue.dequeueLong();

                  for (Direction direction : Direction.values()) {
                     long offset = BlockPos.offset(dequeueLong, direction);
                     if (seen.contains(offset) && !times.contains(offset) && buildMap.get(offset) == vein.color) {
                        times.add(offset);
                        vein.blocks.add(offset);
                        longArrayFIFOQueue.enqueue(offset);
                     }
                  }
               }
            }

            finish(world, vein, seen.contains(time));
            long key = Long.MIN_VALUE;

            for (int value = 0; value < vein.blocks.size() && key == Long.MIN_VALUE; value++) {
               long neighbor = buildKeyOf.getOrDefault(vein.blocks.getLong(value), Long.MIN_VALUE);
               if (neighbor != Long.MIN_VALUE && neighbors.add(neighbor)) {
                  key = neighbor;
               }
            }

            if (key == Long.MIN_VALUE) {
               key = vein.blocks.getLong(0);
               neighbors.add(key);
            }

            vein.key = key;

            for (int value = 0; value < vein.blocks.size(); value++) {
               otherKeyOf.put(vein.blocks.getLong(value), key);
            }

            results.add(vein);
         }
      }

      keyOf = otherKeyOf;
      veins = results;
   }

   private static void finish(ClientWorld world, BlockEspRenderer.Vein vein, boolean outline) {
      vein.minX = vein.minY = vein.minZ = Double.MAX_VALUE;
      vein.maxX = vein.maxY = vein.maxZ = -Double.MAX_VALUE;
      double totalUnpackLongX = 0.0;
      double totalUnpackLongY = 0.0;
      double totalUnpackLongZ = 0.0;

      for (int i = 0; i < vein.blocks.size(); i++) {
         long packedPos = vein.blocks.getLong(i);
         int unpackLongX = BlockPos.unpackLongX(packedPos);
         int unpackLongY = BlockPos.unpackLongY(packedPos);
         int unpackLongZ = BlockPos.unpackLongZ(packedPos);
         vein.minX = Math.min(vein.minX, (double)unpackLongX);
         vein.minY = Math.min(vein.minY, (double)unpackLongY);
         vein.minZ = Math.min(vein.minZ, (double)unpackLongZ);
         vein.maxX = Math.max(vein.maxX, (double)(unpackLongX + 1));
         vein.maxY = Math.max(vein.maxY, (double)(unpackLongY + 1));
         vein.maxZ = Math.max(vein.maxZ, (double)(unpackLongZ + 1));
         totalUnpackLongX += unpackLongX + 0.5;
         totalUnpackLongY += unpackLongY + 0.5;
         totalUnpackLongZ += unpackLongZ + 0.5;
      }

      int blocksCount = vein.blocks.size();
      double finishTotalUnpackLongX = totalUnpackLongX / blocksCount;
      double finishTotalUnpackLongY = totalUnpackLongY / blocksCount;
      double finishTotalUnpackLongZ = totalUnpackLongZ / blocksCount;
      double deltaTx = Double.MAX_VALUE;

      for (int j = 0; j < blocksCount; j++) {
         long time = vein.blocks.getLong(j);
         double tx = BlockPos.unpackLongX(time) + 0.5;
         double ty = BlockPos.unpackLongY(time) + 0.5;
         double tz = BlockPos.unpackLongZ(time) + 0.5;
         double finishDeltaTx = (tx - finishTotalUnpackLongX) * (tx - finishTotalUnpackLongX) + (ty - finishTotalUnpackLongY) * (ty - finishTotalUnpackLongY) + (tz - finishTotalUnpackLongZ) * (tz - finishTotalUnpackLongZ);
         if (finishDeltaTx < deltaTx) {
            deltaTx = finishDeltaTx;
            vein.tx = tx;
            vein.ty = ty;
            vein.tz = tz;
         }
      }

      vein.outline = outline;
      if (outline) {
         VeinMeshBuilder.build(vein.blocks, vein.edges, vein.faces, vein.sides);
      } else {
         long packedPos = vein.blocks.getLong(0);
         BlockPos fromLong = BlockPos.fromLong(packedPos);
         VoxelShape outlineShape = world.getBlockState(fromLong).getOutlineShape(world, fromLong);
         if (!outlineShape.isEmpty()) {
            Box offset = outlineShape.getBoundingBox().offset(fromLong);
            vein.minX = offset.minX;
            vein.minY = offset.minY;
            vein.minZ = offset.minZ;
            vein.maxX = offset.maxX;
            vein.maxY = offset.maxY;
            vein.maxZ = offset.maxZ;
            vein.tx = (offset.minX + offset.maxX) * 0.5;
            vein.ty = (offset.minY + offset.maxY) * 0.5;
            vein.tz = (offset.minZ + offset.maxZ) * 0.5;
         }
      }
   }

   static String describe() {
      return veins.size() + " veins, " + MARKS.size() + " marks; " + BlockEspScanner.describe();
   }

   static final class Vein {
      long key;
      final LongArrayList blocks = new LongArrayList();
      int color;
      double minX;
      double minY;
      double minZ;
      double maxX;
      double maxY;
      double maxZ;
      double tx;
      double ty;
      double tz;
      boolean outline;
      final DoubleArrayList edges = new DoubleArrayList();
      final DoubleArrayList faces = new DoubleArrayList();
      final IntArrayList sides = new IntArrayList();
   }
}
