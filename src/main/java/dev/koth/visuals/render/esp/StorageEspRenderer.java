package dev.koth.visuals.render.esp;

import dev.koth.visuals.module.ModuleManager;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.enums.ChestType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.render.StorageEsp;
final class StorageEspRenderer {
   private static final long NONE = Long.MIN_VALUE;
   private static final int RESCAN = 4;
   private static final Long2ObjectOpenHashMap<StorageEspRenderer.Storage> MEASURED = new Long2ObjectOpenHashMap();
   private static final Long2ObjectOpenHashMap<StorageEspRenderer.ChunkScan> CHUNKS = new Long2ObjectOpenHashMap();
   private static final Mutable PARTNER = new Mutable();
   private static int measuredGeneration = -1;
   @Nullable
   private static Object measuredStorages;
   @Nullable
   private static Object measuredColours;
   @Nullable
   private static Object measuredColor;
   private static long ticks;
   private static long scans;
   private static long synced = -1L;
   private static final List<StorageEspRenderer.Found> FOUND = new ArrayList<>();
   private static final Long2ObjectOpenHashMap<EspMark> BLOCKS = new Long2ObjectOpenHashMap();
   private static final Int2ObjectOpenHashMap<EspMark> MOVING = new Int2ObjectOpenHashMap();
   private static final LongOpenHashSet OPENED = new LongOpenHashSet();
   private static final EspStyle LOOK = new EspStyle();
   private static final List<EspMark> DRAW = new ArrayList<>();
   @Nullable
   private static ClientWorld lastLevel;

   private StorageEspRenderer() {
   }

   static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(StorageEspRenderer::tick);
      UseBlockCallback.EVENT.register((UseBlockCallback)(player, world, hand, hitResult) -> {
         if (world.isClient()) {
            opened(world, hitResult.getBlockPos());
         }

         return ActionResult.PASS;
      });
   }

   /** The marks of the last frame, for the ESP card of the HUD. */
   static List<EspMark> shown() {
      return DRAW;
   }

   static boolean active() {
      return ModuleManager.STORAGE_ESP.enabled() || !BLOCKS.isEmpty() || !MOVING.isEmpty();
   }

   private static void opened(World world, BlockPos blockPos) {
      BlockState blockState = world.getBlockState(blockPos);
      if (StorageCatalog.of(blockState.getBlock()) != null) {
         OPENED.add(blockPos.asLong());
         if (blockState.getBlock() instanceof ChestBlock && blockState.contains(ChestBlock.CHEST_TYPE) && blockState.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE) {
            OPENED.add(ChestBlock.getPosInFrontOf(blockPos, blockState).asLong());
         }
      }
   }

   private static void tick(MinecraftClient client) {
      if (client.world != lastLevel) {
         lastLevel = client.world;
         BLOCKS.clear();
         MOVING.clear();
         OPENED.clear();
         FOUND.clear();
         MEASURED.clear();
         CHUNKS.clear();
      }

      FOUND.clear();
      scans++;
      StorageEsp storageEsp = ModuleManager.STORAGE_ESP;
      if (storageEsp.enabled() && client.world != null && client.player != null) {
         scan(client.world, client.player.getX(), client.player.getY(), client.player.getZ(), storageEsp);
      }
   }

   private static void scan(ClientWorld world, double playerX, double playerY, double playerZ, StorageEsp storageEsp) {
      double range = storageEsp.range.get();
      double rangeSquared = range * range;
      int sectionX = ChunkSectionPos.getSectionCoordFloored(playerX);
      int sectionZ = ChunkSectionPos.getSectionCoordFloored(playerZ);
      int chunkRadius = (int)Math.ceil(range / 16.0);
      long tickId = ++ticks;
      if (storageEsp.storages.generation() != measuredGeneration
         || storageEsp.storages.get() != measuredStorages
         || !storageEsp.colours.get().equals(measuredColours)
         || !storageEsp.color.get().equals(measuredColor)) {
         measuredGeneration = storageEsp.storages.generation();
         measuredStorages = storageEsp.storages.get();
         measuredColours = storageEsp.colours.get();
         measuredColor = storageEsp.color.get();
         MEASURED.clear();
         CHUNKS.clear();
      }

      boolean hasOpened = !OPENED.isEmpty();

      for (int offsetX = -chunkRadius; offsetX <= chunkRadius; offsetX++) {
         for (int offsetZ = -chunkRadius; offsetZ <= chunkRadius; offsetZ++) {
            int chunkX = sectionX + offsetX;
            int chunkZ = sectionZ + offsetZ;
            WorldChunk chunk = world.getChunkManager().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
            if (chunk != null) {
               long chunkKey = ChunkPos.toLong(chunkX, chunkZ);
               StorageEspRenderer.ChunkScan chunkScan = CHUNKS.get(chunkKey);
               if (chunkScan == null) {
                  chunkScan = new StorageEspRenderer.ChunkScan();
                  CHUNKS.put(chunkKey, chunkScan);
               }

               if (chunkScan.chunk != chunk || Math.floorMod(chunkX * 7 + chunkZ * 13, 4) == tickId % 4L) {
                  chunkScan.chunk = chunk;
                  look(world, chunk, chunkScan, storageEsp, tickId);
               }

               chunkScan.seen = tickId;
               int storageIndex = 0;

               for (int storageCount = chunkScan.storages.size(); storageIndex < storageCount; storageIndex++) {
                  StorageEspRenderer.Storage storage = chunkScan.storages.get(storageIndex);
                  double deltaX = storage.x - playerX;
                  double deltaY = storage.y - playerY;
                  double deltaZ = storage.z - playerZ;
                  if (!(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ > rangeSquared)) {
                     boolean isOpened = hasOpened && (OPENED.contains(storage.at) || storage.paired && OPENED.contains(storage.partner));
                     FOUND.add(isOpened ? storage.foundOpened : storage.found);
                  }
               }
            }
         }
      }

      if (tickId % 20L == 0L) {
         CHUNKS.values().removeIf(chunkScanEntry -> tickId - chunkScanEntry.seen > 20L);
      }

      if (tickId % 200L == 0L) {
         MEASURED.values().removeIf(storageEntry -> tickId - storageEntry.seen > 200L);
      }
   }

   private static void look(ClientWorld world, WorldChunk chunk, StorageEspRenderer.ChunkScan chunkScan, StorageEsp storageEsp, long tickId) {
      chunkScan.storages.clear();

      for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
         BlockPos pos = blockEntity.getPos();
         long blockKey = pos.asLong();
         BlockState blockState = chunk.getBlockState(pos);
         StorageEspRenderer.Storage storage = MEASURED.get(blockKey);
         if (storage == null
            || storage.state != blockState
            || storage.partner != Long.MIN_VALUE
               && world.getBlockState(PARTNER.set(BlockPos.unpackLongX(storage.partner), BlockPos.unpackLongY(storage.partner), BlockPos.unpackLongZ(storage.partner)))
                  != storage.partnerState) {
            storage = measure(world, pos, blockState, storageEsp);
            MEASURED.put(blockKey, storage);
         }

         storage.seen = tickId;
         if (storage.found != null && (!storage.paired || storage.partner >= blockKey)) {
            chunkScan.storages.add(storage);
         }
      }
   }

   private static StorageEspRenderer.Storage measure(ClientWorld world, BlockPos pos, BlockState state, StorageEsp storageEsp) {
      StorageEspRenderer.Storage storage = new StorageEspRenderer.Storage();
      storage.state = state;
      storage.at = pos.asLong();
      StorageCatalog.Entry entry = StorageCatalog.of(state.getBlock());
      if (entry != null && storageEsp.storages.has(entry.id())) {
         long key = storage.at;
         Box union = bounds(world, pos, state);
         if (state.getBlock() instanceof ChestBlock && state.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE) {
            BlockPos partnerPos = ChestBlock.getPosInFrontOf(pos, state);
            BlockState partnerState = world.getBlockState(partnerPos);
            storage.partner = partnerPos.asLong();
            storage.partnerState = partnerState;
            if (partnerState.getBlock() == state.getBlock() && partnerState.get(ChestBlock.CHEST_TYPE) == (state.get(ChestBlock.CHEST_TYPE)).getOpposite()) {
               storage.paired = true;
               union = union.union(bounds(world, partnerPos, partnerState));
               key = Math.min(key, partnerPos.asLong());
            }
         }

         int tint = color(storageEsp, entry, state.getBlock());
         storage.found = new StorageEspRenderer.Found(key, union, tint, false);
         storage.foundOpened = new StorageEspRenderer.Found(key, union, tint, true);
         storage.x = (union.minX + union.maxX) * 0.5;
         storage.y = (union.minY + union.maxY) * 0.5;
         storage.z = (union.minZ + union.maxZ) * 0.5;
         return storage;
      } else {
         return storage;
      }
   }

   private static Box bounds(ClientWorld world, BlockPos pos, BlockState state) {
      VoxelShape outlineShape = state.getOutlineShape(world, pos);
      Box box = outlineShape.isEmpty() ? new Box(0.0, 0.0, 0.0, 1.0, 1.0, 1.0) : outlineShape.getBoundingBox();
      return box.offset(pos);
   }

   private static int color(StorageEsp storageEsp, StorageCatalog.Entry entry, @Nullable Block block) {
      int tint = storageEsp.storages.customColor(entry.id());
      if (tint == -1) {
         tint = block != null && entry.id().equals("shulker_box") ? StorageCatalog.shulkerColor(block, entry.color()) : entry.color();
      }

      return EspColors.of(storageEsp.colours, storageEsp.color, tint & 16777215, entry.index());
   }

   static void collect(VertexBatch batch, EspFrame frame, MinecraftClient client) {
      StorageEsp storageEsp = ModuleManager.STORAGE_ESP;
      boolean enabled = storageEsp.enabled();
      LOOK.boxes(storageEsp);
      float range = storageEsp.range.floatValue();
      boolean showOpened = storageEsp.opened.enabled();
      if (synced != scans) {
         synced = scans;
         ObjectIterator blockIterator = BLOCKS.values().iterator();

         while (blockIterator.hasNext()) {
            EspMark blockMark = (EspMark)blockIterator.next();
            blockMark.present = false;
         }

         if (enabled) {
            for (StorageEspRenderer.Found found : FOUND) {
               EspMark mark = BLOCKS.get(found.key);
               Box box = found.box;
               if (mark == null) {
                  mark = new EspMark();
                  BLOCKS.put(found.key, mark);
               }

               mark.box(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
               mark.color = found.color;
               mark.strength = found.opened && showOpened ? 0.42F : 1.0F;
               mark.present = true;
            }
         }

         BLOCKS.values().removeIf(EspMark::gone);
      }

      ObjectIterator movingIterator = MOVING.values().iterator();

      while (movingIterator.hasNext()) {
         EspMark movingMark = (EspMark)movingIterator.next();
         movingMark.present = false;
      }

      if (enabled && client.world != null && StorageCatalog.anyEntities(storageEsp.storages)) {
         float partialTick = frame.partialTick;

         for (Entity entity : client.world.getEntities()) {
            StorageCatalog.Entry entry = StorageCatalog.of(entity);
            if (entry != null && storageEsp.storages.has(entry.id()) && !entity.isRemoved()) {
               double entityX = MathHelper.lerp(partialTick, entity.lastRenderX, entity.getX());
               double entityY = MathHelper.lerp(partialTick, entity.lastRenderY, entity.getY());
               double entityZ = MathHelper.lerp(partialTick, entity.lastRenderZ, entity.getZ());
               double distance = Math.sqrt(
                  (entityX - frame.camX) * (entityX - frame.camX) + (entityY - frame.camY) * (entityY - frame.camY) + (entityZ - frame.camZ) * (entityZ - frame.camZ)
               );
               if (!(distance > range)) {
                  Box entityBox = entity.getBoundingBox().offset(entityX - entity.getX(), entityY - entity.getY(), entityZ - entity.getZ());
                  EspMark entityMark = MOVING.get(entity.getId());
                  if (entityMark == null) {
                     entityMark = new EspMark();
                     MOVING.put(entity.getId(), entityMark);
                  }

                  entityMark.box(entityBox.minX, entityBox.minY, entityBox.minZ, entityBox.maxX, entityBox.maxY, entityBox.maxZ);
                  entityMark.color = color(storageEsp, entry, null);
                  entityMark.strength = 1.0F;
                  entityMark.present = true;
               }
            }
         }
      }

      DRAW.clear();
      step(BLOCKS.values(), frame, DRAW);
      step(MOVING.values(), frame, DRAW);
      MOVING.values().removeIf(EspMark::gone);
      EspMarkRenderer.marks(batch, frame, LOOK, DRAW, range);
   }

   private static void step(Iterable<EspMark> marks, EspFrame frame, List<EspMark> iterable) {
      for (EspMark mark : marks) {
         mark.step(frame.dt);
         if (mark.present) {
            double deltaX = mark.tx - frame.camX;
            double deltaY = mark.ty - frame.camY;
            double deltaZ = mark.tz - frame.camZ;
            mark.distance = Math.sqrt(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ);
            iterable.add(mark);
         }
      }
   }

   static String describe() {
      return BLOCKS.size() + " storages, " + MOVING.size() + " moving, " + OPENED.size() + " opened, " + FOUND.size() + " found this tick";
   }

   private static final class ChunkScan {
      final List<StorageEspRenderer.Storage> storages = new ArrayList<>();
      @Nullable
      WorldChunk chunk;
      long seen;
   }

   private record Found(long key, Box box, int color, boolean opened) {
   }

   private static final class Storage {
      BlockState state;
      long at;
      long partner = Long.MIN_VALUE;
      @Nullable
      BlockState partnerState;
      boolean paired;
      @Nullable
      StorageEspRenderer.Found found;
      @Nullable
      StorageEspRenderer.Found foundOpened;
      double x;
      double y;
      double z;
      long seen;
   }
}
