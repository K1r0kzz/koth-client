package dev.koth.engine.utils.kothsky;

import dev.koth.engine.utils.ChunkScanScheduler;
import dev.koth.engine.utils.kothsky.seedscan.AdvancedScanner;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.GeneratorOptions;

public final class TerrainScannerSession {
   private final TerrainPatternScanner scanner = new TerrainPatternScanner();
   private final TerrainHeatMap heat = new TerrainHeatMap(1);
   private final ChunkScanScheduler scheduler = new ChunkScanScheduler();
   private final Long2ObjectOpenHashMap<TerrainPatternScanner.Find> findings = new Long2ObjectOpenHashMap();
   private final ArrayBlockingQueue<Long> dirtyChunks = new ArrayBlockingQueue<>(8192);
   private final AtomicBoolean dirtyOverflow = new AtomicBoolean();
   private ClientWorld world;
   private WeakReference<ClientPlayNetworkHandler> probeConnection = new WeakReference<>(null);
   private int sensitivity = -1;
   private int freshCount;
   private boolean advancedMode;
   private AdvancedScanner advanced;
   private String seedText;
   private int seedStableTicks;
   private boolean seedNotice;
   private final ArrayList<String> notices = new ArrayList<>();

   public void reset() {
      if (this.advanced != null) {
         this.advanced.close();
         this.advanced = null;
      }

      this.world = null;
      this.sensitivity = -1;
      this.freshCount = 0;
      this.findings.clear();
      this.heat.clear();
      this.seedText = null;
      this.seedStableTicks = 0;
      this.seedNotice = false;
      this.notices.clear();
      this.scheduler.clearScannedChunks();
      this.dirtyChunks.clear();
      this.dirtyOverflow.set(false);
   }

   public void onPacket(Packet<?> packet) {
      if (packet instanceof ChunkDataS2CPacket chunk) {
         if (this.advanced != null) {
            this.advanced.chunkArrived(chunk.getChunkX(), chunk.getChunkZ());
         }

         this.invalidate(chunk.getChunkX(), chunk.getChunkZ(), 1);
      } else if (packet instanceof BlockUpdateS2CPacket block) {
         if (this.advanced != null) {
            this.advanced.blockChanged(block.getPos());
         }

         this.invalidateBlock(block.getPos());
      } else if (packet instanceof ChunkDeltaUpdateS2CPacket delta) {
         LongOpenHashSet dirty = new LongOpenHashSet();
         delta.visitUpdates((pos, state) -> {
            if (this.advanced != null) {
               this.advanced.blockChanged(pos);
            }

            if (pos.getY() >= -1 && pos.getY() <= 33) {
               for (int x = pos.getX() - 2 >> 4; x <= pos.getX() + 1 >> 4; x++) {
                  for (int z = pos.getZ() - 2 >> 4; z <= pos.getZ() + 2 >> 4; z++) {
                     dirty.add(ChunkPos.toLong(x, z));
                  }
               }
            }
         });
         dirty.forEach(key -> this.markDirty(key));
      }
   }

   private void markDirty(long key) {
      if (!this.dirtyChunks.offer(key)) {
         this.dirtyOverflow.set(true);
      }
   }

   private void invalidateBlock(BlockPos pos) {
      if (pos.getY() >= -1 && pos.getY() <= 33) {
         int minX = pos.getX() - 2 >> 4;
         int maxX = pos.getX() + 1 >> 4;
         int minZ = pos.getZ() - 2 >> 4;
         int maxZ = pos.getZ() + 2 >> 4;

         for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
               this.markDirty(ChunkPos.toLong(x, z));
            }
         }
      }
   }

   private void invalidate(int x, int z, int radius) {
      for (int dx = -radius; dx <= radius; dx++) {
         for (int dz = -radius; dz <= radius; dz++) {
            this.markDirty(ChunkPos.toLong(x + dx, z + dz));
         }
      }
   }

   public void tick(
      ClientWorld current, ChunkPos center, int viewRadius, int spreadRadius, int minStack, boolean useAdvanced, String requestedSeed, long budgetNanos
   ) {
      if (current != null && center != null) {
         if (this.world != current || this.sensitivity != minStack || this.advancedMode != useAdvanced) {
            this.reset();
            this.world = current;
            this.sensitivity = minStack;
            this.advancedMode = useAdvanced;
         }

         if (current.getRegistryKey() != World.NETHER && current.getRegistryKey() != World.END) {
            ClientPlayNetworkHandler connection = MinecraftClient.getInstance().getNetworkHandler();
            if (connection != null && connection != this.probeConnection.get()) {
               this.probeConnection = new WeakReference<>(connection);
               this.scanner.beginProbe();
            }

            this.heat.setRadius(spreadRadius);
            if (this.dirtyOverflow.getAndSet(false)) {
               this.scheduler.clearScannedChunks();
            }

            Long key;
            while ((key = this.dirtyChunks.poll()) != null) {
               this.scheduler.forgetChunkWithoutRewind(key);
            }

            if (useAdvanced) {
               this.tickAdvanced(current, requestedSeed == null ? "" : requestedSeed, budgetNanos);
            } else {
               int minY = Math.max(0, current.getBottomY());
               int maxY = Math.min(32, current.getTopYInclusive());
               if (minY <= maxY) {
                  TerrainPatternScanner.ScanConfig config = new TerrainPatternScanner.ScanConfig(minY, maxY, minStack);
                  this.scheduler.scanChunks(current, center.x, center.z, viewRadius, 15000L, budgetNanos, (chunk, packedx) -> {
                     TerrainPatternScanner.Find find = this.scanner.scan(current, chunk.getPos().x, chunk.getPos().z, config);
                     if (this.scanner.finishProbe(chunk.getPos().x, chunk.getPos().z)) {
                        this.notices.add("This server hides ores with anti-xray, so patched shafts cannot be seen.");
                     }

                     if (find != TerrainPatternScanner.UNDECIDED) {
                        if (find == null) {
                           this.findings.remove(packedx);
                        } else if (this.findings.put(packedx, find) == null) {
                           this.freshCount++;
                        }

                        this.heat.update(packedx, find == null ? 0 : find.stacks().length);
                     }
                  });
                  int margin = viewRadius + spreadRadius + 2;
                  ObjectIterator<Entry<TerrainPatternScanner.Find>> iterator = this.findings.long2ObjectEntrySet().fastIterator();

                  while (iterator.hasNext()) {
                     Entry<TerrainPatternScanner.Find> entry = (Entry<TerrainPatternScanner.Find>)iterator.next();
                     long packed = entry.getLongKey();
                     if (Math.abs(ChunkPos.getPackedX(packed) - center.x) > margin || Math.abs(ChunkPos.getPackedZ(packed) - center.z) > margin) {
                        this.heat.update(packed, 0);
                        iterator.remove();
                     }
                  }

                  this.scheduler.removeFarChunks(center.x, center.z, margin);
               }
            }
         }
      } else {
         this.reset();
      }
   }

   private void tickAdvanced(ClientWorld current, String requested, long budgetNanos) {
      if (!requested.equals(this.seedText)) {
         this.seedStableTicks = this.seedText == null ? 20 : 0;
         this.seedText = requested;
      } else if (this.seedStableTicks < 20) {
         this.seedStableTicks++;
      }

      if (this.seedStableTicks >= 20) {
         OptionalLong parsed = GeneratorOptions.parseSeed(requested);
         if (parsed.isEmpty()) {
            if (this.advanced != null) {
               this.advanced.close();
               this.advanced = null;
               this.findings.clear();
               this.heat.clear();
            }

            if (!this.seedNotice) {
               this.notices.add("Advanced Scanner needs the world seed.");
               this.seedNotice = true;
            }

            return;
         }

         this.seedNotice = false;
         if (this.advanced == null || this.advanced.seed() != parsed.getAsLong()) {
            if (this.advanced != null) {
               this.advanced.close();
            }

            this.findings.clear();
            this.heat.clear();
            this.advanced = AdvancedScanner.start(parsed.getAsLong());
         }
      }

      if (this.advanced != null) {
         for (AdvancedScanner.ChunkResult result : this.advanced.tick(current, System.nanoTime() + Math.max(0L, budgetNanos))) {
            TerrainPatternScanner.Find find = result.flagged() ? new TerrainPatternScanner.Find(result.anchors()[0], result.blocks(), result.anchors()) : null;
            if (find == null) {
               this.findings.remove(result.chunk());
            } else if (this.findings.put(result.chunk(), find) == null) {
               this.freshCount++;
            }

            this.heat.update(result.chunk(), find == null ? 0 : find.stacks().length);
         }

         this.notices.addAll(this.advanced.drainNotices());
      }
   }

   public int drainFreshCount() {
      int result = this.freshCount;
      this.freshCount = 0;
      return result;
   }

   public List<String> drainNotices() {
      List<String> result = List.copyOf(this.notices);
      this.notices.clear();
      return result;
   }

   public Set<Long> visible() {
      ClientWorld current = this.world;
      return current == null
         ? Set.of()
         : this.heat.visible(key -> current.getChunkManager().getWorldChunk(ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key)) != null);
   }
}
