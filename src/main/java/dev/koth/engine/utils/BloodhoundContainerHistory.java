package dev.koth.engine.utils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public final class BloodhoundContainerHistory {
   private static final long MAX_AGE_MS = 1800000L;
   private static final int MAX_PLACES = 4096;
   private final Map<BloodhoundContainerHistory.Position, BloodhoundContainerHistory.Entry> places = new HashMap<>();
   private static final long LINK_WINDOW_MS = 600000L;
   private final Map<BloodhoundContainerHistory.Position, BloodhoundContainerHistory.TypedEntry> typed = new HashMap<>();
   private final ArrayDeque<BloodhoundContainerHistory.ChestEvent> chestEvents = new ArrayDeque<>();

   public List<BloodhoundContainerHistory.ContainerPos> recordType(int x, int y, int z, boolean shulker, long now) {
      BloodhoundContainerHistory.Position p = new BloodhoundContainerHistory.Position(x, y, z);
      if (this.typed.size() >= 256 && !this.typed.containsKey(p)) {
         this.prune(now);
         if (this.typed.size() >= 256) {
            this.typed.entrySet().stream().min(Comparator.comparingLong(e -> e.getValue().last)).ifPresent(oldest -> this.typed.remove(oldest.getKey()));
         }
      }

      BloodhoundContainerHistory.TypedEntry entry = this.typed.computeIfAbsent(p, ignored -> new BloodhoundContainerHistory.TypedEntry());
      if (now < entry.last || now - entry.last > 1800000L) {
         entry.shulkerAt = Long.MIN_VALUE;
         entry.otherAt = Long.MIN_VALUE;
         entry.linked = false;
      }

      if (shulker) {
         entry.shulkerAt = now;
      } else {
         entry.otherAt = now;
      }

      entry.last = now;
      List<BloodhoundContainerHistory.ContainerPos> result = new ArrayList<>();

      for (Map.Entry<BloodhoundContainerHistory.Position, BloodhoundContainerHistory.TypedEntry> a : this.typed.entrySet()) {
         long shulkerAt = a.getValue().shulkerAt;
         if (shulkerAt != Long.MIN_VALUE && now >= a.getValue().last && now - a.getValue().last <= 1800000L) {
            BloodhoundContainerHistory.Position s = a.getKey();
            if (Math.abs((long)s.x - x) <= 12L && Math.abs((long)s.y - y) <= 12L && Math.abs((long)s.z - z) <= 12L) {
               for (Map.Entry<BloodhoundContainerHistory.Position, BloodhoundContainerHistory.TypedEntry> b : this.typed.entrySet()) {
                  BloodhoundContainerHistory.Position c = b.getKey();
                  long otherAt = b.getValue().otherAt;
                  if (otherAt != Long.MIN_VALUE
                     && now >= otherAt
                     && now >= shulkerAt
                     && Math.abs((long)s.x - c.x) <= 12L
                     && Math.abs((long)s.y - c.y) <= 12L
                     && Math.abs((long)s.z - c.z) <= 12L
                     && Math.abs(shulkerAt - otherAt) <= 600000L) {
                     a.getValue().linked = true;
                     break;
                  }
               }

               if (a.getValue().linked) {
                  result.add(new BloodhoundContainerHistory.ContainerPos(s.x, s.y, s.z));
               }
            }
         }
      }

      return result;
   }

   public static int soundAction(String sound, boolean blockCategory) {
      if (blockCategory && sound != null && sound.startsWith("block.") && !sound.contains("ender_chest")) {
         boolean container = sound.startsWith("block.chest.")
            || sound.startsWith("block.trapped_chest.")
            || sound.startsWith("block.barrel.")
            || sound.startsWith("block.shulker_box.")
            || sound.startsWith("block.copper_chest.");
         if (!container) {
            return -1;
         } else {
            return sound.endsWith(".open") ? 1 : (sound.endsWith(".close") ? 0 : -1);
         }
      } else {
         return -1;
      }
   }

   private BloodhoundContainerHistory.Entry findEntry(int x, int y, int z) {
      for (int dx = -1; dx <= 1; dx++) {
         for (int dy = -1; dy <= 1; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
               BloodhoundContainerHistory.Entry found = this.places.get(new BloodhoundContainerHistory.Position(x + dx, y + dy, z + dz));
               if (found != null) {
                  return found;
               }
            }
         }
      }

      return null;
   }

   public BloodhoundContainerHistory.ContainerPos noteChestEvent(int x, int y, int z, long now) {
      while (!this.chestEvents.isEmpty() && (now < this.chestEvents.peekFirst().time || now - this.chestEvents.peekFirst().time > 1000L)) {
         this.chestEvents.removeFirst();
      }

      BloodhoundContainerHistory.ContainerPos paired = null;

      for (BloodhoundContainerHistory.ChestEvent prior : this.chestEvents) {
         BloodhoundContainerHistory.Position p = prior.pos;
         if (now >= prior.time && now - prior.time <= 100L && p.y == y && Math.abs((long)p.x - x) + Math.abs((long)p.z - z) == 1L) {
            BloodhoundContainerHistory.Entry entry = this.findEntry(x, y, z);
            if (entry != null) {
               entry.confirmedDouble = true;
            }

            paired = new BloodhoundContainerHistory.ContainerPos(p.x, p.y, p.z);
            break;
         }
      }

      if (this.chestEvents.size() >= 16) {
         this.chestEvents.removeFirst();
      }

      this.chestEvents.addLast(new BloodhoundContainerHistory.ChestEvent(new BloodhoundContainerHistory.Position(x, y, z), now));
      return paired;
   }

   public boolean hasConfirmedDouble(int x, int y, int z) {
      BloodhoundContainerHistory.Entry entry = this.findEntry(x, y, z);
      return entry != null && entry.confirmedDouble;
   }

   public boolean observe(int x, int y, int z, boolean opened, long now) {
      BloodhoundContainerHistory.Position position = new BloodhoundContainerHistory.Position(x, y, z);
      BloodhoundContainerHistory.Entry entry = this.places.get(position);
      if (entry == null) {
         for (int dx = -1; dx <= 1 && entry == null; dx++) {
            for (int dy = -1; dy <= 1 && entry == null; dy++) {
               for (int dz = -1; dz <= 1 && entry == null; dz++) {
                  entry = this.places.get(new BloodhoundContainerHistory.Position(x + dx, y + dy, z + dz));
               }
            }
         }
      }

      if (entry == null) {
         if (!opened) {
            return false;
         }

         if (this.places.size() >= 4096) {
            this.prune(now);
         }

         if (this.places.size() >= 4096) {
            return false;
         }

         entry = new BloodhoundContainerHistory.Entry();
         this.places.put(position, entry);
      }

      if (now < entry.lastEvent) {
         entry.firstOpen = Long.MIN_VALUE;
         entry.open = false;
         entry.repeatedAfterMinute = false;
         entry.openCount = 0;
         entry.confirmedDouble = false;
      }

      entry.lastEvent = now;
      if (!opened) {
         entry.open = false;
      } else if (!entry.open) {
         entry.open = true;
         entry.opens[entry.openCount++ % entry.opens.length] = now;
         if (entry.firstOpen == Long.MIN_VALUE) {
            entry.firstOpen = now;
         } else if (now - entry.firstOpen >= 60000L) {
            entry.repeatedAfterMinute = true;
         }
      }

      return entry.repeatedAfterMinute;
   }

   public List<BloodhoundContainerHistory.ContainerPos> repeatedGroup(int x, int y, int z, long now) {
      ArrayList<BloodhoundContainerHistory.ContainerPos> result = new ArrayList<>();

      for (Map.Entry<BloodhoundContainerHistory.Position, BloodhoundContainerHistory.Entry> candidate : this.places.entrySet()) {
         BloodhoundContainerHistory.Position p = candidate.getKey();
         BloodhoundContainerHistory.Entry e = candidate.getValue();
         if (Math.abs((long)p.x - x) <= 12L && Math.abs((long)p.y - y) <= 12L && Math.abs((long)p.z - z) <= 12L) {
            int recent = 0;

            for (int i = 0; i < Math.min(e.openCount, e.opens.length); i++) {
               if (now >= e.opens[i] && now - e.opens[i] <= 600000L) {
                  recent++;
               }
            }

            if (recent >= 2) {
               result.add(new BloodhoundContainerHistory.ContainerPos(p.x, p.y, p.z));
            }
         }
      }

      return (List<BloodhoundContainerHistory.ContainerPos>)(result.size() >= 3 ? result : List.of());
   }

   public void prune(long now) {
      this.typed.values().removeIf(entryx -> now < entryx.last || now - entryx.last > 1800000L);
      Iterator<BloodhoundContainerHistory.Entry> iterator = this.places.values().iterator();

      while (iterator.hasNext()) {
         BloodhoundContainerHistory.Entry entry = iterator.next();
         if (now < entry.lastEvent || now - entry.lastEvent > 1800000L) {
            iterator.remove();
         }
      }
   }

   public void clear() {
      this.places.clear();
      this.typed.clear();
      this.chestEvents.clear();
   }

   private record ChestEvent(BloodhoundContainerHistory.Position pos, long time) {
   }

   public record ContainerPos(int x, int y, int z) {
   }

   private static final class Entry {
      long firstOpen = Long.MIN_VALUE;
      long lastEvent = Long.MIN_VALUE;
      final long[] opens = new long[8];
      int openCount;
      boolean open;
      boolean repeatedAfterMinute;
      boolean confirmedDouble;
   }

   private record Position(int x, int y, int z) {
   }

   private static final class TypedEntry {
      long shulkerAt = Long.MIN_VALUE;
      long otherAt = Long.MIN_VALUE;
      long last;
      boolean linked;
   }
}
