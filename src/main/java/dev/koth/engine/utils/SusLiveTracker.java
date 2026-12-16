package dev.koth.engine.utils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.IntPredicate;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.Packet;

public final class SusLiveTracker {
   static final int MAX_PENDING_EVENTS = 50000;
   private static final long MAX_EVENT_AGE = 600000L;
   private static final long MAX_CHUNK_AGE = 1800000L;
   private final SusLivePacketFeed feed = new SusLivePacketFeed();
   private SusLiveTracker.OwnCheck ownCheck = SusOwnCheck::isMarked;
   private Object observedWorld;
   private Object observedConnection;
   private Object respawnBarrier;
   private volatile SusLiveIngressSnapshot ingressSnapshot;
   private long worldEpoch;
   private final SusLightCorrelation lightCorrelation = new SusLightCorrelation();
   private final SusQuietWindows quietWindows = new SusQuietWindows();
   private final SusChunkFreshness chunkFreshness = new SusChunkFreshness();
   private final SusMobFeed mobFeed = new SusMobFeed();
   private final SusOwnActions ownActions = new SusOwnActions();
   private final SusLiveFindCapacityPolicy findCapacity = new SusLiveFindCapacityPolicy();
   private List<SusLiveTracker.Find> freshFindings = List.of();
   private long lastLightPrune;
   private long lastEvidencePrune;
   private int chunkPruneTicks;
   private final ArrayDeque<SusLiveTracker.Pending> pending = new ArrayDeque<>();
   private final Map<Long, SusLiveTracker.Entry> chunks = new HashMap<>();
   private final Map<Long, SusLiveTracker.ScanHint> scanHints = new HashMap<>();

   synchronized void setOwnCheck(SusLiveTracker.OwnCheck ownCheck) {
      this.ownCheck = ownCheck == null ? SusOwnCheck::isMarked : ownCheck;
   }

   private boolean isMarkedOwnBase(int x, int y, int z) {
      return SusOwnCheck.suppress(this.ownCheck::isMarked, this.observedWorld, x, y, z);
   }

   public synchronized void accept(Packet<?> packet) {
      this.feed.accept(packet, System.currentTimeMillis(), this.currentIngressSnapshot());
   }

   synchronized void accept(Packet<?> packet, long now) {
      this.feed.accept(packet, now, this.currentIngressSnapshot());
   }

   public synchronized void publishIngressSnapshot(Object world, Object connection, double playerX, double playerY, double playerZ, int simulationDistance) {
      if (world != null && connection != null && world == this.observedWorld && connection == this.observedConnection && this.respawnBarrier == null) {
         this.ingressSnapshot = new SusLiveIngressSnapshot(world, connection, this.worldEpoch, playerX, playerY, playerZ, simulationDistance);
      }
   }

   private SusLiveIngressSnapshot currentIngressSnapshot() {
      SusLiveIngressSnapshot snapshot = this.ingressSnapshot;
      return snapshot != null && snapshot.belongsTo(this.observedWorld, this.observedConnection, this.worldEpoch) && this.respawnBarrier == null
         ? snapshot
         : null;
   }

   private void invalidateIngressSnapshot() {
      this.worldEpoch++;
      this.ingressSnapshot = null;
   }

   void acceptGrowth(int x, int y, int z, String block, long now) {
      this.feed.offer(new SusLivePacketFeed.Event(8, x, y, z, block, now));
   }

   public synchronized void recordScanHint(int chunkX, int chunkZ, int rawScore, int perPoint) {
      this.recordScanHint(chunkX, chunkZ, rawScore, perPoint, "");
   }

   public synchronized void recordScanHint(int chunkX, int chunkZ, int rawScore, int perPoint, String label) {
      long key = chunkX & 4294967295L | (long)chunkZ << 32;
      int hint = SusGrowthHints.hintScore(rawScore, perPoint);
      if (hint == 0) {
         this.scanHints.remove(key);
      } else {
         if (!this.scanHints.containsKey(key) && this.scanHints.size() >= 16384) {
            this.scanHints.clear();
         }

         this.scanHints.put(key, new SusLiveTracker.ScanHint(hint, label == null ? "" : label.trim()));
      }
   }

   synchronized void recordOwnAction(Object connection, boolean mining, int x, int y, int z, long now) {
      if (this.respawnBarrier == null && this.observedWorld != null && connection != null && this.observedConnection == connection) {
         this.ownActions.record(mining, x, y, z, now);
      }
   }

   public synchronized void bindConnection(Object connection) {
      if (this.observedConnection != connection) {
         this.clear();
         this.observedConnection = connection;
         this.respawnBarrier = null;
      }
   }

   public synchronized void acceptFromConnection(Packet<?> packet, Object connection) {
      this.acceptFromConnection(packet, connection, System.currentTimeMillis());
   }

   synchronized void acceptFromConnection(Packet<?> packet, Object connection, long now) {
      SusLiveIngressSnapshot snapshot = this.currentIngressSnapshot();
      if (this.respawnBarrier == null && this.observedWorld != null && connection != null && this.observedConnection == connection && snapshot != null) {
         this.feed.accept(packet, now, snapshot);
      }
   }

   synchronized void beginRespawn(Object connection, Object packet) {
      if (packet != null && connection != null && connection == this.observedConnection) {
         this.clear();
         this.respawnBarrier = packet;
      }
   }

   synchronized void finishRespawn(Object connection, Object packet, Object world) {
      if (packet != null && packet == this.respawnBarrier && connection == this.observedConnection) {
         if (this.observedWorld != world) {
            SusSyntheticZoneAnalyzer.onWorldChange(this.observedWorld);
         }

         this.clear();
         this.observedWorld = world;
         this.respawnBarrier = null;
      }
   }

   public synchronized void bindWorld(Object world) {
      if (this.observedWorld != world) {
         SusSyntheticZoneAnalyzer.onWorldChange(this.observedWorld);
         this.clear();
         this.observedWorld = world;
      }
   }

   synchronized void acceptGrowthFromWorld(Object world, int x, int y, int z, String block, long now) {
      this.acceptBlockEventFromWorld(world, 8, x, y, z, block, now);
   }

   synchronized void acceptBlockEventFromWorld(Object world, int kind, int x, int y, int z, String block, long now) {
      this.acceptBlockEventFromWorld(world, kind, x, y, z, block, now, false);
   }

   synchronized void acceptBlockEventFromWorld(Object world, int kind, int x, int y, int z, String block, long now, boolean nether) {
      if (this.respawnBarrier == null && world != null && world == this.observedWorld) {
         boolean backed = this.feed.evidence.backsTransition(kind, x, y, z, now);
         this.feed.offer(new SusLivePacketFeed.Event(kind, x, y, z, block, now, -1, 0, backed, nether).withIngressSnapshot(this.currentIngressSnapshot()));
      }
   }

   synchronized boolean hasRecentPlaceEvidence(Object world, int x, int y, int z, long now, long window) {
      return this.respawnBarrier == null && world != null && world == this.observedWorld && this.feed.evidence.recent(1, x, y, z, now, window);
   }

   synchronized boolean hasTransitionBacking(Object world, int kind, int x, int y, int z, long now) {
      return this.respawnBarrier == null && world != null && world == this.observedWorld && this.feed.evidence.backsTransition(kind, x, y, z, now);
   }

   synchronized boolean hasRecentMobEvidence(Object world, int x, int y, int z, long now, long window) {
      return this.respawnBarrier == null && world != null && world == this.observedWorld && this.feed.evidence.recent(2, x, y, z, now, window);
   }

   public synchronized void clear() {
      this.invalidateIngressSnapshot();
      this.feed.clear();
      this.pending.clear();
      this.chunks.clear();
      this.scanHints.clear();
      this.lightCorrelation.clear();
      this.quietWindows.clear();
      this.chunkFreshness.clear();
      this.mobFeed.clear();
      this.ownActions.clear();
      this.findCapacity.clear();
      this.freshFindings = List.of();
      this.lastLightPrune = 0L;
      this.lastEvidencePrune = 0L;
      this.chunkPruneTicks = 0;
   }

   public synchronized List<SusLiveTracker.Find> takeFreshFindings() {
      List<SusLiveTracker.Find> fresh = this.freshFindings;
      this.freshFindings = List.of();
      return fresh;
   }

   public synchronized void scanMobs(ClientWorld world, PlayerEntity player, int simulationDistance, long now) {
      if (world != null && player != null && world == this.observedWorld && this.respawnBarrier == null) {
         int sim = simulationDistance > 0 ? simulationDistance : 8;
         this.mobFeed
            .tick(
               new SusMobFeed.Source() {
                  @Override
                  public int collect(int[] ids) {
                     int count = 0;

                     for (Entity entity : world.getEntities()) {
                        if (entity instanceof MobEntity mob && mob.isAlive() && !mob.hasPlayerRider()) {
                           if (count == ids.length) {
                              break;
                           }

                           ids[count++] = mob.getId();
                        }
                     }

                     return count;
                  }

                  @Override
                  public SusMobFeed.Sample find(int id) {
                     return world.getEntityById(id) instanceof MobEntity mob && !mob.isRemoved() && !mob.hasPlayerRider()
                        ? new SusMobFeed.Sample(id, mob.getX(), mob.getY(), mob.getZ())
                        : null;
                  }
               },
               player.getBlockX() >> 4,
               player.getBlockZ() >> 4,
               sim,
               now,
               this::recordMobMotion
            );
      }
   }

   private void recordMobMotion(SusMobFeed.Sample mob, long now) {
      int x = (int)Math.floor(mob.x());
      int y = (int)Math.floor(mob.y());
      int z = (int)Math.floor(mob.z());
      if (!this.isMarkedOwnBase(x, y, z)) {
         int cx = x >> 4;
         int cz = z >> 4;
         long key = cx & 4294967295L | (long)cz << 32;
         if (this.chunks.containsKey(key) || this.chunks.size() < 4096) {
            SusLiveTracker.Entry entry = this.chunks.computeIfAbsent(key, unused -> new SusLiveTracker.Entry());
            entry.x = cx;
            entry.y = y;
            entry.z = cz;
            entry.last = now;
            entry.state.record(4, x, y, z, now, "", mob.id());
         }
      }
   }

   public List<SusLiveTracker.Find> tick(
      double playerX, double playerY, double playerZ, int simulationDistance, int threshold, boolean smart, boolean[] growth, long now
   ) {
      return this.tick(playerX, playerY, playerZ, simulationDistance, threshold, smart, growth, now, id -> false);
   }

   public List<SusLiveTracker.Find> tick(
      double playerX,
      double playerY,
      double playerZ,
      int simulationDistance,
      int threshold,
      boolean smart,
      boolean[] growth,
      long now,
      IntPredicate nonPlayerActor
   ) {
      return this.tick(playerX, playerY, playerZ, simulationDistance, threshold, smart, growth, now, nonPlayerActor, 0, (x, z) -> false);
   }

   public List<SusLiveTracker.Find> tick(
      double playerX,
      double playerY,
      double playerZ,
      int simulationDistance,
      int threshold,
      boolean smart,
      boolean[] growth,
      long now,
      IntPredicate nonPlayerActor,
      int bottomSection,
      BiPredicate<Integer, Integer> loadedChunk
   ) {
      return this.tick(
         playerX, playerY, playerZ, simulationDistance, threshold, smart, growth, now, nonPlayerActor, bottomSection, loadedChunk, (x, y, z, radius) -> false
      );
   }

   public List<SusLiveTracker.Find> tick(
      double playerX,
      double playerY,
      double playerZ,
      int simulationDistance,
      int threshold,
      boolean smart,
      boolean[] growth,
      long now,
      IntPredicate nonPlayerActor,
      int bottomSection,
      BiPredicate<Integer, Integer> loadedChunk,
      SusLiveTracker.MobOnlyCheck mobOnly
   ) {
      return this.tick(
         playerX, playerY, playerZ, simulationDistance, threshold, smart, growth, now, nonPlayerActor, bottomSection, loadedChunk, mobOnly, (x, z) -> null
      );
   }

   public synchronized List<SusLiveTracker.Find> tick(
      double playerX,
      double playerY,
      double playerZ,
      int simulationDistance,
      int threshold,
      boolean smart,
      boolean[] growth,
      long now,
      IntPredicate nonPlayerActor,
      int bottomSection,
      BiPredicate<Integer, Integer> loadedChunk,
      SusLiveTracker.MobOnlyCheck mobOnly,
      BiFunction<Integer, Integer, Object> chunkIdentity
   ) {
      this.freshFindings = List.of();
      int sim = simulationDistance > 0 ? simulationDistance : 8;
      if (++this.chunkPruneTicks % 100 == 0) {
         this.chunkFreshness.prune(chunkIdentity);
      }

      int playerChunkX = (int)Math.floor(playerX) >> 4;
      int playerChunkZ = (int)Math.floor(playerZ) >> 4;

      for (SusLivePacketFeed.Event event : this.feed.drain()) {
         SusLiveIngressSnapshot ingress = event.ingressSnapshot();
         if (ingress == null || ingress.belongsTo(this.observedWorld, this.observedConnection, this.worldEpoch)) {
            if (event.kind() != -2 && event.kind() != 15 && this.observedWorld instanceof ClientWorld clientWorld) {
               SusSyntheticZoneAnalyzer.invalidate(clientWorld, event.x() >> 4, event.z() >> 4);
            }

            if (!this.isMarkedOwnBase(event.x(), event.y(), event.z())) {
               if (event.actorId() >= 0 && nonPlayerActor.test(event.actorId())) {
                  this.feed.evidence.recordMob(event.x(), event.y(), event.z(), event.timeMs());
                  this.lightCorrelation.activity(event.x() >> 4, event.z() >> 4, event.timeMs());
                  this.quietWindows.observe(19, event.detail(), event.x(), event.y(), event.z(), event.timeMs());
               } else {
                  if (event.mobCheck() == 2 || event.mobCheck() == 3) {
                     double radius = event.mobCheck() == 2 ? 1.5 : 3.0;
                     if (mobOnly.test(event.x(), event.y(), event.z(), radius)) {
                        this.feed.evidence.recordMob(event.x(), event.y(), event.z(), event.timeMs());
                        this.lightCorrelation.activity(event.x() >> 4, event.z() >> 4, event.timeMs());
                        this.quietWindows.observe(19, event.detail(), event.x(), event.y(), event.z(), event.timeMs());
                        continue;
                     }
                  }

                  if (event.kind() == -2) {
                     this.lightCorrelation.activity(event.x() >> 4, event.z() >> 4, event.timeMs());
                  } else {
                     if (SusChunkFreshness.relevant(event.kind(), event.detail())) {
                        this.chunkFreshness.observe(event.x() >> 4, event.z() >> 4, chunkIdentity.apply(event.x() >> 4, event.z() >> 4), now, chunkIdentity);
                     }

                     this.quietWindows.observe(event.kind(), event.detail(), event.x(), event.y(), event.z(), event.timeMs());
                     boolean farAtIngress = ingress != null
                        ? ingress.far(event.x(), event.z())
                        : Math.max(Math.abs((event.x() >> 4) - playerChunkX), Math.abs((event.z() >> 4) - playerChunkZ)) > sim + 1;
                     if (event.kind() == 15) {
                        int y = (bottomSection + (event.y() & 2147483647) - 1) * 16 + 8;
                        this.lightCorrelation
                           .light(
                              new SusLightCorrelation.Light(
                                 event.x() + 8,
                                 y,
                                 event.z() + 8,
                                 event.detail(),
                                 event.timeMs(),
                                 farAtIngress,
                                 ingress == null ? sim : ingress.effectiveSimulationDistance()
                              )
                           );
                     } else {
                        if (SusLightCorrelation.recordsActivity(event.kind())) {
                           this.lightCorrelation.activity(event.x() >> 4, event.z() >> 4, event.timeMs());
                        }

                        if (this.pending.size() >= 50000) {
                           this.pending.removeFirst();
                        }

                        double ingressX = event.x() + 0.5 - playerX;
                        double ingressY = event.y() + 0.5 - playerY;
                        double ingressZ = event.z() + 0.5 - playerZ;
                        boolean nearAtIngress = ingress != null
                           ? ingress.near(event.x(), event.y(), event.z())
                           : ingressX * ingressX + ingressY * ingressY + ingressZ * ingressZ <= 64.0;
                        this.pending
                           .addLast(
                              new SusLiveTracker.Pending(
                                 event, farAtIngress, nearAtIngress, this.worldEpoch, ingress == null ? sim : ingress.effectiveSimulationDistance()
                              )
                           );
                     }
                  }
               }
            }
         }
      }

      for (SusLightCorrelation.Light light : this.lightCorrelation.drainUnexplained(now)) {
         int cx = light.x() >> 4;
         int cz = light.z() >> 4;
         this.chunkFreshness.observe(cx, cz, chunkIdentity.apply(cx, cz), now, chunkIdentity);
         boolean loaded = true;

         for (int dx = -1; dx <= 1 && loaded; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
               if (!loadedChunk.test(cx + dx, cz + dz)) {
                  loaded = false;
                  break;
               }
            }
         }

         if (loaded) {
            this.lightCorrelation.activity(cx, cz, light.timeMs());
            if (!this.isMarkedOwnBase(light.x(), light.y(), light.z())) {
               if (this.pending.size() >= 50000) {
                  this.pending.removeFirst();
               }

               this.pending
                  .addLast(
                     new SusLiveTracker.Pending(
                        new SusLivePacketFeed.Event(16, light.x(), light.y(), light.z(), light.detail(), light.timeMs()),
                        light.farAtIngress(),
                        false,
                        this.worldEpoch,
                        light.simulationDistance()
                     )
                  );
            }
         }
      }

      if (now - this.lastEvidencePrune > 1000L) {
         this.lastEvidencePrune = now;
         this.feed.evidence.prune(now);
      }

      boolean pruneGrace = now - this.lastLightPrune > 5000L;
      if (pruneGrace) {
         this.lastLightPrune = now;
         this.lightCorrelation.prune(now);
         this.quietWindows.prune(now);
         this.ownActions.prune(now);
      }

      List<SusLiveTracker.Pending> matured = new ArrayList<>();
      Iterator<SusLiveTracker.Pending> pendingIterator = this.pending.iterator();

      while (pendingIterator.hasNext()) {
         SusLiveTracker.Pending item = pendingIterator.next();
         if (item.event().timeMs() <= now - 1500L) {
            matured.add(item);
            pendingIterator.remove();
         }
      }

      matured.sort(Comparator.comparingLong(item -> item.event().timeMs()));

      for (SusLiveTracker.Pending item : matured) {
         if (item.worldEpoch() == this.worldEpoch) {
            SusLivePacketFeed.Event eventx = item.event();
            if (!this.isMarkedOwnBase(eventx.x(), eventx.y(), eventx.z())) {
               int chunkX = eventx.x() >> 4;
               int chunkZ = eventx.z() >> 4;
               int delta = Math.max(Math.abs(chunkX - playerChunkX), Math.abs(chunkZ - playerChunkZ));
               if (delta <= 64 && now >= eventx.timeMs() && now - eventx.timeMs() <= 600000L) {
                  double dx = eventx.x() + 0.5 - playerX;
                  double dy = eventx.y() + 0.5 - playerY;
                  double dzx = eventx.z() + 0.5 - playerZ;
                  double distance = Math.sqrt(dx * dx + dy * dy + dzx * dzx);
                  if ((eventx.kind() < 0 || eventx.kind() > 2) && eventx.kind() != 5
                     ? !(distance < 8.0)
                     : !item.nearAtIngress()
                        || !this.ownActions.suppressNear(eventx.kind(), eventx.detail(), eventx.x(), eventx.y(), eventx.z())
                           && !SusLiveBlockHook.sharedSuppressNear(
                              this.observedWorld, this.observedConnection, eventx.kind(), eventx.detail(), eventx.x(), eventx.y(), eventx.z()
                           )) {
                     int signal = SusLiveEventCodec.signal(
                        eventx.kind(), eventx.detail(), item.farAtIngress() && delta > item.simulationDistance() + 2, distance, growth
                     );
                     if ((
                           !SusChunkFreshness.relevant(eventx.kind(), eventx.detail()) && signal != 3
                              || !this.chunkFreshness.suppress(chunkX, chunkZ, eventx.timeMs())
                        )
                        && signal >= 0
                        && !this.quietWindows.suppress(signal, eventx.detail(), eventx.x(), eventx.y(), eventx.z(), eventx.timeMs())) {
                        long key = chunkX & 4294967295L | (long)chunkZ << 32;
                        if (this.chunks.containsKey(key) || this.chunks.size() < 4096) {
                           SusLiveTracker.Entry entry = this.chunks.computeIfAbsent(key, unused -> new SusLiveTracker.Entry());
                           entry.x = chunkX;
                           entry.y = eventx.y();
                           entry.z = chunkZ;
                           entry.last = eventx.timeMs();
                           entry.state.record(signal, eventx.x(), eventx.y(), eventx.z(), eventx.timeMs(), eventx.detail(), eventx.actorId());
                        }
                     }
                  }
               }
            }
         }
      }

      if (pruneGrace) {
         this.chunkFreshness.pruneGrace(now);
      }

      int[] groupChunks = new int[4];
      float[] groupActivity = new float[5];
      Iterator<SusLiveTracker.Entry> it = this.chunks.values().iterator();

      while (it.hasNext()) {
         SusLiveTracker.Entry entry = it.next();
         if (now >= entry.last
            && now - entry.last <= 1800000L
            && Math.max(Math.abs(entry.x - playerChunkX), Math.abs(entry.z - playerChunkZ)) <= 64
            && !(entry.state.collectActivity(now, groupActivity) < 0.25F)) {
            for (int group = 0; group < groupChunks.length; group++) {
               if (groupActivity[group] >= 0.5F) {
                  groupChunks[group]++;
               }
            }
         } else {
            it.remove();
         }
      }

      float[] weights = new float[]{1.0F, 1.0F, 1.0F, 1.0F, 1.0F};

      for (int groupx = 0; groupx < groupChunks.length; groupx++) {
         if (groupChunks[groupx] > 40) {
            weights[groupx] = 40.0F / groupChunks[groupx];
         }
      }

      List<SusLiveTracker.Find> result = new ArrayList<>();

      for (SusLiveTracker.Entry entry : this.chunks.values()) {
         long key = entry.x & 4294967295L | (long)entry.z << 32;
         SusLiveTracker.ScanHint scanHint = this.scanHints.get(key);
         SusLiveChunkState.Verdict verdict = entry.state
            .evaluateThreshold(now, threshold, smart, scanHint == null ? 0 : scanHint.score(), scanHint == null ? "" : scanHint.label(), weights);
         if (verdict.accepted()) {
            result.add(
               new SusLiveTracker.Find(entry.x, entry.z, entry.y, verdict.score(), entry.last, verdict.reason(), entry.state.spatialSnapshot(entry.x, entry.z))
            );
         }
      }

      SusLiveFindCapacityPolicy.Update update = this.findCapacity.update(result, now);
      this.freshFindings = update.freshFindings();
      return update.activeFindings();
   }

   private static final class Entry {
      final SusLiveChunkState state = new SusLiveChunkState();
      int x;
      int y;
      int z;
      long last;
   }

   public record Find(int chunkX, int chunkZ, int y, float score, long lastEvent, String reason, SusLiveChunkState.SpatialSnapshot spatial) {
      public Find(int chunkX, int chunkZ, int y, float score, long lastEvent) {
         this(chunkX, chunkZ, y, score, lastEvent, "");
      }

      public Find(int chunkX, int chunkZ, int y, float score, long lastEvent, String reason) {
         this(chunkX, chunkZ, y, score, lastEvent, reason, new SusLiveChunkState.SpatialSnapshot(y, y, chunkX * 16.0 + 8.0, chunkZ * 16.0 + 8.0, List.of()));
      }
   }

   @FunctionalInterface
   public interface MobOnlyCheck {
      boolean test(int var1, int var2, int var3, double var4);
   }

   @FunctionalInterface
   interface OwnCheck {
      boolean isMarked(Object var1, int var2, int var3, int var4);
   }

   private record Pending(SusLivePacketFeed.Event event, boolean farAtIngress, boolean nearAtIngress, long worldEpoch, int simulationDistance) {
   }

   private record ScanHint(int score, String label) {
   }
}
