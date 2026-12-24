package dev.koth.visuals.render.esp;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.module.ModuleManager;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.BlockEventS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import dev.koth.visuals.annotations.Nullable;

final class BlockEntityPackets {
   private static final int MAX = 40000;
   static final Long2ObjectOpenHashMap<BlockEntityPackets.Record> RECORDS = new Long2ObjectOpenHashMap();
   private static final Long2ObjectOpenHashMap<LongOpenHashSet> BY_CHUNK = new Long2ObjectOpenHashMap();
   static long chunkPackets;
   static long updatePackets;
   static long eventPackets;

   private BlockEntityPackets() {
   }

   private static boolean recording() {
      return ModuleManager.BLOCK_ENTITY_DEBUG.enabled();
   }

   static void chunk(ChunkDataS2CPacket chunkDataS2CPacket) {
      if (recording()) {
         int chunkX = chunkDataS2CPacket.getChunkX();
         int chunkZ = chunkDataS2CPacket.getChunkZ();
         forget(new ChunkPos(chunkX, chunkZ));
         chunkPackets++;
         long now = System.nanoTime();

         try {
            chunkDataS2CPacket.getChunkData().getBlockEntities(chunkX, chunkZ).accept((pos, blockEntityType, tag) -> record(pos, blockEntityType, tag, BlockEntityPackets.Source.CHUNK, now));
         } catch (RuntimeException exception) {
            KothBase.LOGGER.debug("Block Entity Debug could not read a chunk's block entities", exception);
         }
      }
   }

   static void update(BlockEntityUpdateS2CPacket blockEntityUpdateS2CPacket) {
      if (recording()) {
         updatePackets++;
         BlockEntityPackets.Record recordValue = record(blockEntityUpdateS2CPacket.getPos(), blockEntityUpdateS2CPacket.getBlockEntityType(), blockEntityUpdateS2CPacket.getNbt(), BlockEntityPackets.Source.UPDATE, System.nanoTime());
         if (recordValue != null) {
            BlockEntityDebugRenderer.ping(recordValue);
         }
      }
   }

   static void event(BlockEventS2CPacket blockEventS2CPacket) {
      if (recording()) {
         eventPackets++;
         BlockEntityPackets.Record recordValue = RECORDS.get(blockEventS2CPacket.getPos().asLong());
         if (recordValue != null) {
            long lastEvent = System.nanoTime();
            recordValue.events++;
            recordValue.lastB0 = blockEventS2CPacket.getType();
            recordValue.lastB1 = blockEventS2CPacket.getData();
            recordValue.lastEvent = lastEvent;
            recordValue.last = lastEvent;
            BlockEntityDebugRenderer.ping(recordValue);
         }
      }
   }

   @Nullable
   private static BlockEntityPackets.Record record(
      BlockPos pos, BlockEntityType<?> blockEntityType, @Nullable NbtCompound tag, BlockEntityPackets.Source source, long last
   ) {
      long time = pos.asLong();
      BlockEntityPackets.Record recordValue = RECORDS.get(time);
      if (recordValue == null || recordValue.type != blockEntityType) {
         if (recordValue == null && RECORDS.size() >= 40000) {
            return null;
         }

         recordValue = new BlockEntityPackets.Record(time, blockEntityType, last);
         RECORDS.put(time, recordValue);
         (BY_CHUNK.computeIfAbsent(chunkOf(time), innerTime -> new LongOpenHashSet())).add(time);
      }

      recordValue.tag = tag;
      recordValue.bytes = tag == null ? 0 : tag.getSizeInBytes();
      recordValue.source = source;
      recordValue.last = last;
      if (source == BlockEntityPackets.Source.CHUNK) {
         recordValue.chunkPackets++;
      } else if (source == BlockEntityPackets.Source.UPDATE) {
         recordValue.updates++;
      }

      return recordValue;
   }

   static void forget(ChunkPos chunk) {
      LongOpenHashSet seen = BY_CHUNK.remove(chunk.toLong());
      if (seen != null) {
         LongIterator iterator = seen.iterator();

         while (iterator.hasNext()) {
            long time = iterator.next();
            RECORDS.remove(time);
         }
      }
   }

   private static long chunkOf(long packedPos) {
      return ChunkPos.toLong(ChunkSectionPos.getSectionCoord(BlockPos.unpackLongX(packedPos)), ChunkSectionPos.getSectionCoord(BlockPos.unpackLongZ(packedPos)));
   }

   static void blockChanged(BlockPos pos, BlockState newState) {
      BlockEntityPackets.Record record = RECORDS.isEmpty() ? null : RECORDS.get(pos.asLong());
      if (record != null && !record.type.supports(newState)) {
         RECORDS.remove(pos.asLong());
         LongOpenHashSet seen = BY_CHUNK.get(chunkOf(pos.asLong()));
         if (seen != null) {
            seen.remove(pos.asLong());
         }
      }
   }

   static void clear() {
      RECORDS.clear();
      BY_CHUNK.clear();
      eventPackets = 0L;
      updatePackets = 0L;
      chunkPackets = 0L;
   }

   static void seed() {
      MinecraftClient client = MinecraftClient.getInstance();
      ClientWorld world = client.world;
      if (world != null && client.player != null) {
         long now = System.nanoTime();
         int sectionCoordFloored = ChunkSectionPos.getSectionCoordFloored(client.player.getX());
         int seedSectionCoordFloored = ChunkSectionPos.getSectionCoordFloored(client.player.getZ());
         int clampedViewDistance = client.options.getClampedViewDistance() + 1;

         for (int i = -clampedViewDistance; i <= clampedViewDistance; i++) {
            for (int j = -clampedViewDistance; j <= clampedViewDistance; j++) {
               WorldChunk chunk = world.getChunkManager().getChunk(sectionCoordFloored + i, seedSectionCoordFloored + j, ChunkStatus.FULL, false);
               if (chunk != null) {
                  for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                     if (!RECORDS.containsKey(blockEntity.getPos().asLong())) {
                        NbtCompound nbt;
                        try {
                           nbt = blockEntity.createNbt(world.getRegistryManager());
                        } catch (RuntimeException exception) {
                           nbt = null;
                        }

                        record(blockEntity.getPos(), blockEntity.getType(), nbt, BlockEntityPackets.Source.WORLD, now);
                     }
                  }
               }
            }
         }
      }
   }

   static String describe() {
      return RECORDS.size() + " block entities known; packets: " + chunkPackets + " chunks, " + updatePackets + " updates, " + eventPackets + " events";
   }

   static final class Record {
      final long pos;
      BlockEntityType<?> type;
      @Nullable
      NbtCompound tag;
      BlockEntityPackets.Source source;
      int chunkPackets;
      int updates;
      int events;
      final long born;
      long last;
      int lastB0;
      int lastB1;
      long lastEvent;
      int bytes;

      Record(long pos, BlockEntityType<?> type, long born) {
         this.pos = pos;
         this.type = type;
         this.born = born;
      }
   }

   static enum Source {
      WORLD,
      CHUNK,
      UPDATE;
   }
}
