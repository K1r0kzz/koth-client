package dev.koth.engine.utils.kothsky;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.LightUpdateS2CPacket;
import net.minecraft.world.chunk.WorldChunk;

public final class ActivityEvidenceScanner {
   private final ActivityGrowthScanner growth = new ActivityGrowthScanner();
   private final GeodeGlowScan glow = new GeodeGlowScan();
   private final ServerBlockLight serverLight = new ServerBlockLight();
   private final Long2IntOpenHashMap bestClusters = new Long2IntOpenHashMap();
   private final Long2IntOpenHashMap bestBuds = new Long2IntOpenHashMap();
   private int darkVotes;
   private int glowVotes;

   public void reset() {
      this.serverLight.clear();
      this.clearScores();
      this.darkVotes = this.glowVotes = 0;
   }

   public void clearScores() {
      this.bestClusters.clear();
      this.bestBuds.clear();
   }

   public void forget(long key) {
      this.bestClusters.remove(key);
      this.bestBuds.remove(key);
   }

   public void forgetUnloaded(ClientWorld level) {
      this.serverLight.forgetUnloaded(level);
   }

   public void onPacket(ClientWorld level, Packet<?> packet) {
      if (level != null && packet != null) {
         if (packet instanceof ChunkDataS2CPacket chunk) {
            this.serverLight.onChunk(level, chunk.getChunkX(), chunk.getChunkZ(), chunk.getLightData());
         } else if (packet instanceof LightUpdateS2CPacket light) {
            this.serverLight.onLight(level, light.getChunkX(), light.getChunkZ(), light.getData());
         } else if (packet instanceof BlockUpdateS2CPacket update) {
            this.serverLight.onBlockChanged(update.getPos());
         } else if (packet instanceof ChunkDeltaUpdateS2CPacket delta) {
            delta.visitUpdates((pos, state) -> this.serverLight.onBlockChanged(pos));
         }
      }
   }

   public ActivityGrowthScanner.Score scan(ClientWorld world, WorldChunk chunk, int enabledKinds, boolean anbsPlus) {
      if (anbsPlus) {
         int[] grown = new int[7];
         grown[0] = this.glow.scan(world, chunk, null) / 12;
         return new ActivityGrowthScanner.Score(grown, 0);
      } else {
         ActivityGrowthScanner.Score raw = this.growth.scan(world, chunk, enabledKinds);
         Boolean hiddenSolids = this.hiddenSolids();
         HiddenAmethyst.Reading hidden = HiddenAmethyst.read(world, chunk, this.serverLight, hiddenSolids);
         this.darkVotes = this.darkVotes + hidden.darkVotes();
         this.glowVotes = this.glowVotes + hidden.glowVotes();
         long key = chunk.getPos().toLong();
         int clusters = this.bestClusters.get(key);
         int buds = this.bestBuds.get(key);
         if (hidden.clusters() > clusters || hidden.clusters() == clusters && hidden.buds() > buds) {
            clusters = hidden.clusters();
            buds = hidden.buds();
            this.bestClusters.put(key, clusters);
            this.bestBuds.put(key, buds);
         }

         int[] grown = (int[])raw.grown().clone();
         grown[0] += clusters;
         return new ActivityGrowthScanner.Score(grown, raw.ungrownMask() | (buds > 0 ? 1 : 0));
      }
   }

   private Boolean hiddenSolids() {
      ClientPlayNetworkHandler connection = MinecraftClient.getInstance().getNetworkHandler();
      String brand = connection == null ? null : connection.getBrand();
      if (brand != null && brand.contains("DonutFolia")) {
         return Boolean.TRUE;
      } else if (this.darkVotes >= 3 && this.darkVotes > this.glowVotes) {
         return Boolean.TRUE;
      } else {
         return this.glowVotes >= 3 && this.glowVotes > this.darkVotes ? Boolean.FALSE : null;
      }
   }
}
