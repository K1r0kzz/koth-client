package dev.koth.visuals.render.esp;

import dev.koth.visuals.module.ModuleManager;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.util.Set;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents.Load;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents.Unload;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.WorldChunk;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.render.BlockEsp;
final class BlockEspScanner {
   private static final int MAX_PER_CHUNK = 1024;
   private static final long BUDGET = 2500000L;
   private static final Long2ObjectOpenHashMap<Long2ObjectOpenHashMap<Block>> FOUND = new Long2ObjectOpenHashMap();
   private static final LongOpenHashSet SCANNED = new LongOpenHashSet();
   private static final LongOpenHashSet QUEUED = new LongOpenHashSet();
   private static final LongArrayFIFOQueue QUEUE = new LongArrayFIFOQueue();
   private static final Set<Block> CHOSEN = new ReferenceOpenHashSet();
   private static final Predicate<BlockState> WANTED = BlockEspScanner::wanted;
   @Nullable
   private static ClientWorld lastLevel;
   private static int generation = -1;
   private static boolean restart = true;
   private static int version;
   private static int ticks;

   private BlockEspScanner() {
   }

   static void init() {
      ClientChunkEvents.CHUNK_LOAD
         .register(
            (world, worldChunk) -> {
               MinecraftClient client = MinecraftClient.getInstance();
               if (ModuleManager.BLOCK_ESP.enabled() && client.player != null) {
                  long time = worldChunk.getPos().toLong();
                  forget(time);
                  int maxDeltaPosX = (int)Math.ceil(ModuleManager.BLOCK_ESP.range.get() / 16.0) + 1;
                  if (Math.abs(worldChunk.getPos().x - ChunkSectionPos.getSectionCoordFloored(client.player.getX())) <= maxDeltaPosX
                     && Math.abs(worldChunk.getPos().z - ChunkSectionPos.getSectionCoordFloored(client.player.getZ())) <= maxDeltaPosX) {
                     queue(time);
                  }
               }
            }
         );
      ClientChunkEvents.CHUNK_UNLOAD.register((world, worldChunk) -> forget(worldChunk.getPos().toLong()));
      ClientTickEvents.END_CLIENT_TICK.register(BlockEspScanner::tick);
   }

   static void restart() {
      restart = true;
   }

   static int version() {
      return version;
   }

   static Long2ObjectOpenHashMap<Long2ObjectOpenHashMap<Block>> found() {
      return FOUND;
   }

   static int pending() {
      return QUEUE.size();
   }

   private static boolean wanted(BlockState newState) {
      Block chosenAs = BlockCatalog.chosenAs(newState.getBlock());
      return chosenAs != null && CHOSEN.contains(chosenAs);
   }

   static void blockChanged(BlockPos pos, BlockState newState) {
      if (ModuleManager.BLOCK_ESP.enabled() && !CHOSEN.isEmpty()) {
         long time = ChunkPos.toLong(ChunkSectionPos.getSectionCoord(pos.getX()), ChunkSectionPos.getSectionCoord(pos.getZ()));
         if (SCANNED.contains(time)) {
            Long2ObjectOpenHashMap map = FOUND.get(time);
            if (wanted(newState)) {
               if (map == null) {
                  map = new Long2ObjectOpenHashMap();
                  FOUND.put(time, map);
               }

               Block chosenAs = BlockCatalog.chosenAs(newState.getBlock());
               if (map.size() < 1024 && map.put(pos.asLong(), chosenAs) != chosenAs) {
                  version++;
               }
            } else if (map != null && map.remove(pos.asLong()) != null) {
               if (map.isEmpty()) {
                  FOUND.remove(time);
               }

               version++;
            }
         }
      }
   }

   private static void queue(long time) {
      if (!SCANNED.contains(time) && QUEUED.add(time)) {
         QUEUE.enqueue(time);
      }
   }

   private static void forget(long time) {
      SCANNED.remove(time);
      QUEUED.remove(time);
      if (FOUND.remove(time) != null) {
         version++;
      }
   }

   private static void clear() {
      FOUND.clear();
      SCANNED.clear();
      QUEUED.clear();
      QUEUE.clear();
      version++;
   }

   private static void tick(MinecraftClient client) {
      BlockEsp blockEsp = ModuleManager.BLOCK_ESP;
      if (client.world != lastLevel) {
         lastLevel = client.world;
         clear();
         restart = true;
      }

      if (blockEsp.enabled() && client.world != null && client.player != null) {
         if (restart || generation != blockEsp.blocks.generation()) {
            restart = false;
            generation = blockEsp.blocks.generation();
            CHOSEN.clear();

            for (String id : blockEsp.blocks.get().ids()) {
               Block block = BlockCatalog.block(id);
               if (block != null) {
                  CHOSEN.add(block);
               }
            }

            clear();
            sweep(client, blockEsp);
         } else if (++ticks % 10 == 0) {
            sweep(client, blockEsp);
         }

         if (!CHOSEN.isEmpty()) {
            long now = System.nanoTime() + 2500000L;

            while (!QUEUE.isEmpty() && System.nanoTime() < now) {
               scan(client.world, QUEUE.dequeueLong());
            }
         }
      } else {
         if (!FOUND.isEmpty() || !QUEUE.isEmpty()) {
            clear();
         }

         restart = true;
      }
   }

   private static void sweep(MinecraftClient client, BlockEsp blockEsp) {
      int sectionCoordFloored = ChunkSectionPos.getSectionCoordFloored(client.player.getX());
      int sweepSectionCoordFloored = ChunkSectionPos.getSectionCoordFloored(client.player.getZ());
      int radius = (int)Math.ceil(blockEsp.range.get() / 16.0) + 1;

      for (int i = 0; i <= radius; i++) {
         for (int j = -i; j <= i; j++) {
            for (int k = -i; k <= i; k++) {
               if (Math.max(Math.abs(j), Math.abs(k)) == i) {
                  queue(ChunkPos.toLong(sectionCoordFloored + j, sweepSectionCoordFloored + k));
               }
            }
         }
      }
   }

   private static void scan(ClientWorld world, long dequeueLong) {
      QUEUED.remove(dequeueLong);
      int packedX = ChunkPos.getPackedX(dequeueLong);
      int packedZ = ChunkPos.getPackedZ(dequeueLong);
      WorldChunk chunk = world.getChunkManager().getChunk(packedX, packedZ, ChunkStatus.FULL, false);
      if (chunk != null) {
         SCANNED.add(dequeueLong);
         Long2ObjectOpenHashMap map = null;
         ChunkSection[] sectionArray = chunk.getSectionArray();
         int bottomY = chunk.getBottomY();

         label73:
         for (int i = 0; i < sectionArray.length; i++) {
            ChunkSection chunkSection = sectionArray[i];
            if (chunkSection != null && !chunkSection.isEmpty()) {
               PalettedContainer blockStateContainer = chunkSection.getBlockStateContainer();
               if (blockStateContainer.hasAny(WANTED)) {
                  int originX = packedX << 4;
                  int endBottomY = bottomY + (i << 4);
                  int originZ = packedZ << 4;

                  for (int j = 0; j < 16; j++) {
                     for (int k = 0; k < 16; k++) {
                        for (int index = 0; index < 16; index++) {
                           BlockState state = (BlockState)blockStateContainer.get(index, j, k);
                           if (wanted(state)) {
                              if (map == null) {
                                 map = new Long2ObjectOpenHashMap();
                              }

                              map.put(BlockPos.asLong(originX + index, endBottomY + j, originZ + k), BlockCatalog.chosenAs(state.getBlock()));
                              if (map.size() >= 1024) {
                                 break label73;
                              }
                           }
                        }
                     }
                  }
               }
            }
         }

         Long2ObjectOpenHashMap scanMap = map == null ? FOUND.remove(dequeueLong) : FOUND.put(dequeueLong, map);
         if (map != null || scanMap != null) {
            version++;
         }
      }
   }

   static String describe() {
      int total = 0;
      ObjectIterator iterator = FOUND.long2ObjectEntrySet().iterator();

      while (iterator.hasNext()) {
         Entry entry = (Entry)iterator.next();
         total += ((Long2ObjectOpenHashMap)entry.getValue()).size();
      }

      return total + " blocks in " + FOUND.size() + " chunks, " + SCANNED.size() + " chunks looked through, " + QUEUE.size() + " queued";
   }
}
