package dev.koth.engine.utils;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

public final class BloodhoundOwnBases {
   private final Map<String, List<BloodhoundOwnBases.Point>> worlds = new HashMap<>();
   private long revision;

   public long revision() {
      return this.revision;
   }

   private static boolean near(BloodhoundOwnBases.Point p, double x, double y, double z) {
      double dx = p.x() - x;
      double dz = p.z() - z;
      return dx * dx + dz * dz <= 576.0 && Math.abs(p.y() - y) <= 16.0;
   }

   public boolean contains(String world, double x, double y, double z) {
      if (world == null) {
         return false;
      } else {
         for (BloodhoundOwnBases.Point p : this.worlds.getOrDefault(world, List.of())) {
            if (near(p, x, y, z)) {
               return true;
            }
         }

         return false;
      }
   }

   public boolean toggle(String world, int x, int y, int z) {
      if (world != null && !world.isBlank()) {
         List<BloodhoundOwnBases.Point> points = this.worlds.computeIfAbsent(world, unused -> new ArrayList<>());
         if (points.removeIf(p -> near(p, x, y, z))) {
            if (points.isEmpty()) {
               this.worlds.remove(world);
            }

            this.revision++;
            return false;
         } else {
            if (points.size() >= 96) {
               points.remove(0);
            }

            points.add(new BloodhoundOwnBases.Point(x, y, z));
            this.revision++;
            return true;
         }
      } else {
         throw new IllegalArgumentException("world key required");
      }
   }

   public JsonObject save() {
      JsonObject result = new JsonObject();
      this.worlds.forEach((world, points) -> {
         JsonArray entries = new JsonArray();

         for (BloodhoundOwnBases.Point p : points) {
            JsonArray item = new JsonArray();
            item.add(p.x());
            item.add(p.y());
            item.add(p.z());
            entries.add(item);
         }

         if (!entries.isEmpty()) {
            result.add(world, entries);
         }
      });
      return result;
   }

   public void load(JsonElement value) {
      this.worlds.clear();
      this.revision++;
      if (value != null && value.isJsonObject()) {
         for (Entry<String, JsonElement> entry : value.getAsJsonObject().entrySet()) {
            if (this.worlds.size() >= 24) {
               break;
            }

            if (entry.getValue().isJsonArray()) {
               List<BloodhoundOwnBases.Point> points = new ArrayList<>();
               Iterator var5 = entry.getValue().getAsJsonArray().iterator();

               while (true) {
                  if (var5.hasNext()) {
                     JsonElement raw = (JsonElement)var5.next();
                     if (points.size() < 96) {
                        try {
                           JsonArray item = raw.getAsJsonArray();
                           if (item.size() >= 3) {
                              points.add(new BloodhoundOwnBases.Point(item.get(0).getAsInt(), item.get(1).getAsInt(), item.get(2).getAsInt()));
                           }
                        } catch (RuntimeException var8) {
                        }
                        continue;
                     }
                  }

                  if (!points.isEmpty()) {
                     this.worlds.put(entry.getKey(), points);
                  }
                  break;
               }
            }
         }
      }
   }

   private record Point(int x, int y, int z) {
   }
}
