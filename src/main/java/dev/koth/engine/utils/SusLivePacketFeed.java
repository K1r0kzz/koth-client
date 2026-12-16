package dev.koth.engine.utils;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import net.minecraft.block.BellBlock;
import net.minecraft.block.Block;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.DecoratedPotBlock;
import net.minecraft.block.EnderChestBlock;
import net.minecraft.block.NoteBlock;
import net.minecraft.block.PistonBlock;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.block.SpawnerBlock;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockBreakingProgressS2CPacket;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.BlockEventS2CPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.network.packet.s2c.play.LightUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.network.packet.s2c.play.WorldEventS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

public final class SusLivePacketFeed {
   static final int MAX_PENDING_EVENTS = 20000;
   static final int MAX_EVENTS_PER_DRAIN = 4096;
   private final ArrayBlockingQueue<SusLivePacketFeed.Event> queue = new ArrayBlockingQueue<>(20000);
   final SusBlockEvidence evidence = new SusBlockEvidence();

   public void offer(SusLivePacketFeed.Event event) {
      if (event != null) {
         this.queue.offer(event);
      }
   }

   public void accept(Packet<?> packet, long now) {
      this.accept(packet, now, null);
   }

   public void accept(Packet<?> packet, long now, SusLiveIngressSnapshot ingressSnapshot) {
      SusLivePacketFeed.Event event = null;
      if (packet instanceof LightUpdateS2CPacket p) {
         this.offerLightMasks(p.getChunkX(), p.getChunkZ(), p.getData().getInitedBlock(), p.getData().getInitedSky(), now, ingressSnapshot);
      } else {
         if (packet instanceof ChunkDataS2CPacket p) {
            event = new SusLivePacketFeed.Event(-2, p.getChunkX() << 4, 0, p.getChunkZ() << 4, "", now);
         } else if (packet instanceof BlockUpdateS2CPacket p) {
            event = new SusLivePacketFeed.Event(-2, p.getPos().getX(), 0, p.getPos().getZ(), "", now);
         } else if (packet instanceof ChunkDeltaUpdateS2CPacket p) {
            BlockPos[] first = new BlockPos[]{null};
            p.visitUpdates((posx, state) -> {
               if (first[0] == null) {
                  first[0] = posx.toImmutable();
               }
            });
            if (first[0] != null) {
               event = new SusLivePacketFeed.Event(-2, first[0].getX(), 0, first[0].getZ(), "", now);
            }
         } else if (packet instanceof BlockEventS2CPacket px) {
            Block block = px.getBlock();
            int kind = block instanceof ChestBlock || block instanceof EnderChestBlock || block instanceof ShulkerBoxBlock
               ? 0
               : (
                  block instanceof PistonBlock
                     ? 1
                     : (
                        block instanceof SpawnerBlock
                           ? 6
                           : (!(block instanceof NoteBlock) && !(block instanceof BellBlock) && !(block instanceof DecoratedPotBlock) ? -1 : 2)
                     )
               );
            if (kind >= 0) {
               BlockPos pos = px.getPos();
               event = new SusLivePacketFeed.Event(
                  kind,
                  pos.getX(),
                  pos.getY(),
                  pos.getZ(),
                  SusLiveEventCodec.blockIdentifier(Registries.BLOCK.getId(block)),
                  now,
                  -1,
                  block instanceof BellBlock ? 3 : 0
               );
            }
         } else if (packet instanceof BlockEntityUpdateS2CPacket pxx) {
            event = blockEntityEvent(pxx.getPos(), Registries.BLOCK_ENTITY_TYPE.getId(pxx.getBlockEntityType()), now);
         } else if (packet instanceof PlaySoundS2CPacket pxx) {
            String path = ((SoundEvent)pxx.getSound().value()).id().getPath();
            int kind = pxx.getCategory() == SoundCategory.BLOCKS
               ? SusLiveEventCodec.blockSoundKind(path)
               : (pxx.getCategory() == SoundCategory.PLAYERS ? 17 : -1);
            if (kind >= 0) {
               int x = (int)Math.floor(pxx.getX());
               int y = (int)Math.floor(pxx.getY());
               int z = (int)Math.floor(pxx.getZ());
               if (kind == 3 || kind == 4) {
                  this.evidence.record(kind == 3 ? 0 : 1, x, y, z, now);
               }

               event = new SusLivePacketFeed.Event(kind, x, y, z, path, now);
            }
         } else if (packet instanceof WorldEventS2CPacket pxxx && !pxxx.isGlobal()) {
            int kind = SusLiveEventCodec.worldEventKind(pxxx.getEventId());
            if (kind >= 0) {
               BlockPos pos = pxxx.getPos();
               if (pxxx.getEventId() == 2001) {
                  this.evidence.record(0, pos.getX(), pos.getY(), pos.getZ(), now);
               }

               if (kind == 19) {
                  this.evidence.recordMob(pos.getX(), pos.getY(), pos.getZ(), now);
               }

               String detail = pxxx.getEventId() == 2001
                  ? SusLiveEventCodec.blockIdentifier(Registries.BLOCK.getId(Block.getStateFromRawId(pxxx.getData()).getBlock()))
                  : "event" + pxxx.getEventId();
               if (pxxx.getEventId() == 2001) {
                  kind = SusLiveEventCodec.brokenBlockEventKind(detail);
               }

               event = new SusLivePacketFeed.Event(kind, pos.getX(), pos.getY(), pos.getZ(), detail, now, -1, pxxx.getEventId() == 2001 && kind == 3 ? 2 : 0);
            }
         } else if (packet instanceof BlockBreakingProgressS2CPacket pxxxx && pxxxx.getProgress() >= 0 && pxxxx.getProgress() <= 9) {
            BlockPos posx = pxxxx.getPos();
            this.evidence.record(0, posx.getX(), posx.getY(), posx.getZ(), now);
            event = new SusLivePacketFeed.Event(3, posx.getX(), posx.getY(), posx.getZ(), "progress", now, pxxxx.getEntityId());
         } else if (packet instanceof ExplosionS2CPacket pxxxx) {
            Vec3d posx = pxxxx.center();
            this.evidence.explosion(posx.x, posx.y, posx.z, pxxxx.radius(), now);
            event = new SusLivePacketFeed.Event(
               18, (int)Math.floor(posx.x), (int)Math.floor(posx.y), (int)Math.floor(posx.z), "r" + Math.round(pxxxx.radius()), now
            );
         }

         if (event != null) {
            this.queue.offer(event.withIngressSnapshot(ingressSnapshot));
         }
      }
   }

   static SusLivePacketFeed.Event blockEntityEvent(BlockPos pos, Identifier typeId, long now) {
      return pos == null ? null : new SusLivePacketFeed.Event(7, pos.getX(), pos.getY(), pos.getZ(), SusLiveEventCodec.blockIdentifier(typeId), now);
   }

   void offerLightMasks(int chunkX, int chunkZ, BitSet block, BitSet sky, long now) {
      this.offerLightMasks(chunkX, chunkZ, block, sky, now, null);
   }

   private void offerLightMasks(int chunkX, int chunkZ, BitSet block, BitSet sky, long now, SusLiveIngressSnapshot ingressSnapshot) {
      for (int i = block.nextSetBit(0); i >= 0; i = block.nextSetBit(i + 1)) {
         this.offer(new SusLivePacketFeed.Event(15, chunkX << 4, i | -2147483648, chunkZ << 4, "block", now).withIngressSnapshot(ingressSnapshot));
      }

      for (int i = sky.nextSetBit(0); i >= 0; i = sky.nextSetBit(i + 1)) {
         if (!block.get(i)) {
            this.offer(new SusLivePacketFeed.Event(15, chunkX << 4, i | -2147483648, chunkZ << 4, "sky", now).withIngressSnapshot(ingressSnapshot));
         }
      }
   }

   public List<SusLivePacketFeed.Event> drain() {
      List<SusLivePacketFeed.Event> events = new ArrayList<>();
      this.queue.drainTo(events, 4096);
      return events;
   }

   public void clear() {
      this.queue.clear();
      this.evidence.clear();
   }

   public record Event(
      int kind,
      int x,
      int y,
      int z,
      String detail,
      long timeMs,
      int actorId,
      int mobCheck,
      boolean backed,
      boolean nether,
      SusLiveIngressSnapshot ingressSnapshot
   ) {
      public Event(int kind, int x, int y, int z, String detail, long timeMs, int actorId, int mobCheck, boolean backed, boolean nether) {
         this(kind, x, y, z, detail, timeMs, actorId, mobCheck, backed, nether, null);
      }

      public Event(int kind, int x, int y, int z, String detail, long timeMs, int actorId, int mobCheck) {
         this(kind, x, y, z, detail, timeMs, actorId, mobCheck, false, false);
      }

      public Event(int kind, int x, int y, int z, String detail, long timeMs, int actorId) {
         this(kind, x, y, z, detail, timeMs, actorId, 0, false, false);
      }

      public Event(int kind, int x, int y, int z, String detail, long timeMs) {
         this(kind, x, y, z, detail, timeMs, -1, 0, false, false);
      }

      SusLivePacketFeed.Event withIngressSnapshot(SusLiveIngressSnapshot snapshot) {
         return snapshot == null
            ? this
            : new SusLivePacketFeed.Event(
               this.kind, this.x, this.y, this.z, this.detail, this.timeMs, this.actorId, this.mobCheck, this.backed, this.nether, snapshot
            );
      }
   }
}
