package dev.koth.engine.utils.kothsky;

import dev.koth.engine.utils.ChunkScanScheduler;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Map;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.LightUpdateS2CPacket;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.LightingProvider;

public final class ActivityRadarSession {
   private final ActivityEvidenceScanner scanner = new ActivityEvidenceScanner();
   private final ActivityHeatMap heat = new ActivityHeatMap(5);
   private final ChunkScanScheduler scheduler = new ChunkScanScheduler();
   private final ActivityGeodeScanner geodes = new ActivityGeodeScanner(key -> this.scheduler.forgetChunkWithoutRewind(key));
   private final LongOpenHashSet scanned = new LongOpenHashSet();
   private final Long2IntOpenHashMap waiting = new Long2IntOpenHashMap();
   private ClientWorld world;
   private int mask = -1;
   private int tick;
   private boolean plus;
   private boolean detectMined;
   private LongOpenHashSet mined = new LongOpenHashSet();
   private Map<Long, Integer> visible = Map.of();

   public void reset() {
      this.scanner.reset();
      this.geodes.reset();
      this.mined.clear();
      this.heat.clear();
      this.scheduler.clearScannedChunks();
      this.scanned.clear();
      this.waiting.clear();
      this.world = null;
      this.mask = -1;
      this.tick = 0;
      this.visible = Map.of();
   }

   public void onPacket(ClientWorld current, Packet<?> packet) {
      if (current != null) {
         if (current != this.world) {
            this.reset();
            this.world = current;
         }

         this.scanner.onPacket(current, packet);
         int x;
         int z;
         if (packet instanceof ChunkDataS2CPacket p) {
            x = p.getChunkX();
            z = p.getChunkZ();
         } else if (packet instanceof LightUpdateS2CPacket p) {
            x = p.getChunkX();
            z = p.getChunkZ();
         } else {
            if (!(packet instanceof BlockUpdateS2CPacket p)) {
               if (packet instanceof ChunkDeltaUpdateS2CPacket px) {
                  LongOpenHashSet changed = new LongOpenHashSet();
                  px.visitUpdates((pos, state) -> changed.add(ChunkPos.toLong(pos.getX() >> 4, pos.getZ() >> 4)));
                  changed.forEach(key -> this.invalidate(ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key)));
                  return;
               }

               return;
            }

            x = p.getPos().getX() >> 4;
            z = p.getPos().getZ() >> 4;
         }

         this.invalidate(x, z);
      }
   }

   private void invalidate(int x, int z) {
      for (int dx = -1; dx <= 1; dx++) {
         for (int dz = -1; dz <= 1; dz++) {
            this.scheduler.forgetChunkWithoutRewind(ChunkPos.toLong(x + dx, z + dz));
         }
      }
   }

   public void tick(
      ClientWorld current, ChunkPos center, int viewRadius, int radius, int kinds, boolean anbsPlus, boolean findMined, int sensitivity, long budget
   ) {
      if (current != null && center != null) {
         if (this.world != current) {
            this.reset();
            this.world = current;
         }

         if (this.mask != -1 && (this.mask != kinds || this.plus != anbsPlus || this.detectMined != findMined)) {
            this.scanner.clearScores();
            this.geodes.reset();
            this.mined.clear();
            this.heat.clear();
            this.scheduler.clearScannedChunks();
            this.scanned.clear();
            this.waiting.clear();
            this.visible = Map.of();
         }

         this.mask = kinds;
         this.plus = anbsPlus;
         this.detectMined = findMined;
         this.tick++;
         this.geodes.setTick(this.tick);
         this.heat.setRadius(radius);
         this.scheduler.scanChunks(current, center.x, center.z, viewRadius, 60000L, budget, (chunk, keyx) -> {
            if (anbsPlus && !this.lightSettled(current, keyx)) {
               this.scheduler.forgetChunkWithoutRewind(keyx);
            } else {
               this.waiting.remove(keyx);
               ActivityGrowthScanner.Score score = this.scanner.scan(current, chunk, kinds, anbsPlus);
               this.heat.update(keyx, score.grown(), score.ungrownMask(), hasBlocksInRange(chunk));
               if (findMined) {
                  this.geodes.collectGeode(keyx, chunk, current);
               }

               this.scanned.add(keyx);
            }
         });
         if (findMined && this.tick % 20 == 0) {
            this.mined = this.geodes.computeMined(current);
         }

         if (this.tick % 5 == 0) {
            this.visible = this.heat
               .visible(sensitivity, keyx -> current.getChunkManager().getWorldChunk(ChunkPos.getPackedX(keyx), ChunkPos.getPackedZ(keyx)) != null);
         }

         if (this.tick % 200 == 0) {
            int reach = viewRadius + 2 * radius + 4;
            LongIterator iter = this.scanned.iterator();

            while (iter.hasNext()) {
               long key = iter.nextLong();
               if (Math.max(Math.abs(ChunkPos.getPackedX(key) - center.x), Math.abs(ChunkPos.getPackedZ(key) - center.z)) > reach) {
                  iter.remove();
                  this.heat.remove(key);
                  this.scanner.forget(key);
                  this.waiting.remove(key);
               }
            }

            this.scheduler.removeFarChunks(center.x, center.z, reach);
            this.scanner.forgetUnloaded(current);
         }
      } else {
         this.reset();
      }
   }

   private boolean lightSettled(ClientWorld current, long key) {
      if (!this.waiting.containsKey(key)) {
         this.waiting.put(key, this.tick);
      }

      if (this.tick - this.waiting.get(key) >= 200) {
         return true;
      } else {
         LightingProvider light = current.getLightingProvider();
         if (light.hasUpdates()) {
            return false;
         } else {
            int x = ChunkPos.getPackedX(key);
            int z = ChunkPos.getPackedZ(key);

            for (int dx = -1; dx <= 1; dx++) {
               for (int dz = -1; dz <= 1; dz++) {
                  if (current.getChunkManager().getWorldChunk(x + dx, z + dz) == null || !light.isLightingEnabled(ChunkSectionPos.withZeroY(x + dx, z + dz))) {
                     return false;
                  }
               }
            }

            return true;
         }
      }
   }

   private static boolean hasBlocksInRange(WorldChunk chunk) {
      ChunkSection[] sections = chunk.getSectionArray();
      int bottom = chunk.getBottomSectionCoord();

      for (int i = 0; i < sections.length; i++) {
         int base = bottom + i << 4;
         if (base <= 30 && base + 15 >= -16 && sections[i] != null && !sections[i].isEmpty()) {
            for (int y = Math.max(0, -16 - base); y <= Math.min(15, 30 - base); y++) {
               for (int x = 0; x < 16; x++) {
                  for (int z = 0; z < 16; z++) {
                     if (!sections[i].getBlockState(x, y, z).isAir()) {
                        return true;
                     }
                  }
               }
            }
         }
      }

      return false;
   }

   public Map<Long, Integer> visible() {
      return this.visible;
   }

   public LongOpenHashSet mined() {
      return new LongOpenHashSet(this.mined);
   }
}
