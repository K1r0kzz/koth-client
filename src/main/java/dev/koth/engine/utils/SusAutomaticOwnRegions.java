package dev.koth.engine.utils;

import dev.koth.engine.utils.sus.automatic.C0072;
import dev.koth.engine.utils.sus.automatic.C0083;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

final class SusAutomaticOwnRegions {
   private static final int MAX_PENDING = 256;
   private final C0072 engine = new C0072();
   private final C0083 history = new C0083();
   private final Map<UUID, SusAutomaticOwnRegions.FriendDwell> friends = new HashMap<>();
   private SusOwnRegionRelocations relocations = new SusOwnRegionRelocations();
   private SusOwnContainerEvidence containers = new SusOwnContainerEvidence();
   private final ArrayDeque<SusAutomaticOwnRegions.Action> pending = new ArrayDeque<>();
   private final Long2BooleanOpenHashMap lookups = new Long2BooleanOpenHashMap();
   private Object world;
   private Object connection;
   private Object respawn;
   private boolean appliedRespawn;
   private boolean respawnPosition;
   private long revision;
   private int ticks;
   private SusAutomaticOwnRegions.Bed lastBed;

   synchronized boolean bind(Object world, Object connection, String scope, long now) {
      if (this.world == world && this.connection == connection) {
         return false;
      } else {
         if (this.world != null) {
            this.engine.IIlll(now);
            this.collectChanges();
         }

         if (this.connection != connection || scope == null || !scope.equals(this.engine.IIIll())) {
            this.history.IIIii();
         }

         this.relocations = new SusOwnRegionRelocations();
         this.containers = new SusOwnContainerEvidence();
         if (this.connection == connection && world != null && this.appliedRespawn) {
            this.relocations.setRespawning();
            if (this.respawnPosition) {
               this.relocations.positionPacket();
            }
         }

         this.friends.clear();
         this.world = world;
         this.connection = connection;
         this.respawn = null;
         this.appliedRespawn = false;
         this.respawnPosition = false;
         this.pending.clear();
         this.lookups.clear();
         this.ticks = 0;
         this.lastBed = null;
         this.revision++;
         if (world != null) {
            this.engine.IIIlI(scope, now);
         }

         return true;
      }
   }

   synchronized void beginRespawn(Object connection, Object packet) {
      if (this.connection == connection && this.world != null) {
         this.respawn = packet;
         this.respawnPosition = false;
         this.pending.clear();
      }
   }

   synchronized void finishRespawn(Object connection, Object packet) {
      if (this.connection == connection && this.respawn == packet) {
         this.world = null;
         this.appliedRespawn = true;
         this.pending.clear();
         this.lookups.clear();
         this.revision++;
      }
   }

   synchronized void enqueueInteraction(Object connection, int x, int y, int z, long now) {
      this.enqueueInteraction(connection, x, y, z, now, false);
   }

   synchronized void enqueueInteraction(Object connection, int x, int y, int z, long now, boolean mining) {
      if (this.accepts(connection)) {
         this.pending
            .addLast(
               new SusAutomaticOwnRegions.Action(x, y, z, now, null, mining ? SusAutomaticOwnRegions.ActionKind.MINE : SusAutomaticOwnRegions.ActionKind.USE)
            );
      }
   }

   synchronized void enqueueCommand(Object connection, String command, long now) {
      if (this.accepts(connection)) {
         String normalized = C0072.IIli(command);
         if (C0072.IIii(C0072.IIlI(normalized)) || C0072.IIil(C0072.IIlI(normalized)) >= 0) {
            this.pending.addLast(new SusAutomaticOwnRegions.Action(0, 0, 0, now, normalized, SusAutomaticOwnRegions.ActionKind.COMMAND));
         }
      }
   }

   synchronized void enqueuePosition(Object connection, long now) {
      if (this.connection != null && this.connection == connection && this.respawn != null) {
         this.respawnPosition = true;
      } else if (this.accepts(connection)) {
         this.pending.addLast(new SusAutomaticOwnRegions.Action(0, 0, 0, now, null, SusAutomaticOwnRegions.ActionKind.POSITION));
      }
   }

   synchronized void enqueueContainer(Object connection, int x, int y, int z, long now, boolean anchor) {
      if (this.accepts(connection)) {
         this.pending
            .addLast(
               new SusAutomaticOwnRegions.Action(
                  x, y, z, now, null, anchor ? SusAutomaticOwnRegions.ActionKind.ANCHOR : SusAutomaticOwnRegions.ActionKind.CONTAINER
               )
            );
      }
   }

   synchronized void enqueueScreen(Object connection, long now) {
      if (this.accepts(connection)) {
         this.pending.addLast(new SusAutomaticOwnRegions.Action(0, 0, 0, now, null, SusAutomaticOwnRegions.ActionKind.SCREEN));
      }
   }

   private boolean accepts(Object connection) {
      return this.world != null && this.connection != null && this.connection == connection && this.respawn == null && this.pending.size() < 256;
   }

   synchronized void tick(Object world, int x, int y, int z, boolean slept, int bedX, int bedY, int bedZ, long now) {
      this.tick(world, x, y, z, slept ? new SusAutomaticOwnRegions.Bed(bedX, bedY, bedZ) : null, false, false, null, List::of, List::of, now);
   }

   synchronized void tick(
      Object world,
      double x,
      double y,
      double z,
      SusAutomaticOwnRegions.Bed bed,
      boolean dead,
      boolean cooldown,
      String silentHome,
      Supplier<? extends Iterable<SusOwnRegionRelocations.Pearl>> pearls,
      Supplier<? extends Iterable<SusAutomaticOwnRegions.Friend>> presentFriends,
      long now
   ) {
      this.tick(world, x, y, z, bed, dead, cooldown, silentHome, pearls, presentFriends, new SusOwnContainerEvidence.Probe() {}, now);
   }

   synchronized void tick(
      Object world,
      double x,
      double y,
      double z,
      SusAutomaticOwnRegions.Bed bed,
      boolean dead,
      boolean cooldown,
      String silentHome,
      Supplier<? extends Iterable<SusOwnRegionRelocations.Pearl>> pearls,
      Supplier<? extends Iterable<SusAutomaticOwnRegions.Friend>> presentFriends,
      SusOwnContainerEvidence.Probe probe,
      long now
   ) {
      if (world != null && this.world == world && this.respawn == null) {
         this.lookups.clear();
         int blockX = (int)Math.floor(x);
         int blockY = (int)Math.floor(y);
         int blockZ = (int)Math.floor(z);
         int connectionId = System.identityHashCode(this.connection);
         boolean setHome = false;

         while (!this.pending.isEmpty()) {
            SusAutomaticOwnRegions.Action action = this.pending.removeFirst();
            switch (action.kind) {
               case USE:
                  this.history.IIIl(action.time, action.x, action.y, action.z);
                  this.engine.IIllI(action.x, action.y, action.z, action.time);
                  this.containers.use(action.x, action.y, action.z, action.time);
                  break;
               case MINE:
                  this.history.IIIi(action.time, action.x, action.y, action.z);
                  this.engine.IIllI(action.x, action.y, action.z, action.time);
                  break;
               case COMMAND:
                  if (C0072.IIii(C0072.IIlI(action.command))) {
                     setHome |= C0072.IIIII(action.command, silentHome != null, silentHome);
                  } else if (!C0072.IIIIl(action.command, silentHome != null, silentHome)) {
                     this.relocations.command(action.command, action.time, connectionId);
                  }
                  break;
               case POSITION:
                  this.relocations.positionPacket();
                  break;
               case CONTAINER:
               case ANCHOR:
                  double dx = action.x + 0.5 - x;
                  double dy = action.y + 0.5 - y;
                  double dz = action.z + 0.5 - z;
                  if (dx * dx + dy * dy + dz * dz <= 64.0) {
                     this.containers
                        .confirm(this.engine, action.x, action.y, action.z, action.time, now, action.kind == SusAutomaticOwnRegions.ActionKind.ANCHOR, probe);
                  }
                  break;
               case SCREEN:
                  this.containers.screen(action.time);
            }
         }

         if (setHome) {
            this.engine.IIlIl(blockX, blockY, blockZ, true, now);
         }

         this.relocations.tick(this.engine, x, y, z, dead, cooldown, pearls, connectionId, ++this.ticks, now);
         this.containers.tick(this.engine, probe, now);
         if (this.ticks % 10 == 0) {
            this.history.IIII(now, x, y, z);
            this.engine.IIIli(blockX, blockY, blockZ, now);
            this.observeFriends((Iterable<SusAutomaticOwnRegions.Friend>)presentFriends.get(), now);
            if (bed != null && !bed.equals(this.lastBed)) {
               this.engine.IIlIl(bed.x, bed.y, bed.z, true, now);
            }

            this.lastBed = bed;
         }

         if (this.ticks % 600 == 0) {
            this.history.IIIlI(now);
         }

         this.collectChanges();
      }
   }

   private void observeFriends(Iterable<SusAutomaticOwnRegions.Friend> present, long now) {
      for (SusAutomaticOwnRegions.Friend friend : present) {
         long section = C0072.III(friend.x >> 4, friend.y >> 4, friend.z >> 4);
         SusAutomaticOwnRegions.FriendDwell dwell = this.friends.get(friend.id);
         if (dwell == null) {
            if (this.friends.size() < 64) {
               this.friends.put(friend.id, new SusAutomaticOwnRegions.FriendDwell(section, now));
            }
         } else {
            long elapsed = Math.min(1000L, Math.max(0L, now - dwell.lastSeen));
            dwell.lastSeen = now;
            if (dwell.section != section) {
               dwell.section = section;
               dwell.elapsed = 0L;
            } else {
               dwell.elapsed += elapsed;
               if (dwell.elapsed >= 300000L) {
                  dwell.elapsed = 0L;
                  int cx = (friend.x & -16) + 8;
                  int cy = (friend.y & -16) + 8;
                  int cz = (friend.z & -16) + 8;
                  if (!this.history.IIiI(cx, cy, cz, 24)) {
                     this.engine.IIlli(friend.x, friend.y, friend.z, now);
                  }
               }
            }
         }
      }

      this.friends.values().removeIf(dwellx -> now - dwellx.lastSeen > 120000L);
   }

   private void collectChanges() {
      if (this.engine.IIIIII()) {
         this.revision++;
      }
   }

   synchronized void restore(String data, long now) {
      this.engine.IIIIlI(data, now);
      this.lookups.clear();
      this.collectChanges();
   }

   synchronized String snapshot(long now) {
      return this.engine.IIIIIi(now);
   }

   synchronized boolean contains(Object world, int x, int y, int z, long now) {
      if (world != null && this.world == world && this.respawn == null) {
         int chunkX = x >> 4;
         int sectionY = y >> 4;
         int chunkZ = z >> 4;
         long key = C0072.III(chunkX, sectionY, chunkZ);
         if (this.lookups.containsKey(key)) {
            return this.lookups.get(key);
         } else {
            int bottom = sectionY << 4;
            boolean own = this.engine.IIill(chunkX, chunkZ, bottom, bottom + 15, now) != null;
            if (this.lookups.size() < 4096) {
               this.lookups.put(key, own);
            }

            return own;
         }
      } else {
         return false;
      }
   }

   synchronized long revision() {
      return this.revision;
   }

   private record Action(int x, int y, int z, long time, String command, SusAutomaticOwnRegions.ActionKind kind) {
   }

   private static enum ActionKind {
      USE,
      MINE,
      COMMAND,
      POSITION,
      CONTAINER,
      ANCHOR,
      SCREEN;
   }

   record Bed(int x, int y, int z) {
   }

   record Friend(UUID id, int x, int y, int z) {
   }

   private static final class FriendDwell {
      long section;
      long lastSeen;
      long elapsed;

      FriendDwell(long section, long lastSeen) {
         this.section = section;
         this.lastSeen = lastSeen;
      }
   }
}
