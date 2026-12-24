package dev.koth.visuals.module.impl.cosmetics.skins3d;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import dev.koth.visuals.annotations.Nullable;

final class MaskStore {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private final Path file;
   private final Map<String, MaskStore.DropEntry> worlds = new LinkedHashMap<>();

   MaskStore(Path path) {
      this.file = path;
   }

   void load() throws IOException {
      if (Files.exists(this.file)) {
         try {
            JsonObject asJsonObject = JsonParser.parseString(Files.readString(this.file, StandardCharsets.UTF_8)).getAsJsonObject();
            if (asJsonObject.get("version").getAsInt() != 1) {
               throw new IOException("Unsupported mask store version");
            } else {
               LinkedHashMap<String, dev.koth.visuals.module.impl.cosmetics.skins3d.MaskStore.DropEntry> map = new LinkedHashMap<>();

               for (var entry : asJsonObject.getAsJsonObject("worlds").entrySet()) {
                  if ((entry.getKey()).matches("[0-9a-f]{64}")) {
                     MaskStore.DropEntry fromJson = GSON.fromJson(entry.getValue(), MaskStore.DropEntry.class);
                     if (fromJson != null && fromJson.valid()) {
                        if (fromJson.drop != null) {
                           fromJson.drop.snapshot();
                        }

                        map.put(entry.getKey(), fromJson);
                     }
                  }
               }

               this.worlds.clear();
               this.worlds.putAll(map);
            }
         } catch (RuntimeException exception) {
            throw new IOException("Invalid mask store", exception);
         }
      }
   }

   MaskStore.DropEntry world(String world) {
      return this.worlds.computeIfAbsent(world, text -> new MaskStore.DropEntry());
   }

   void save() throws IOException {
      JsonObject json = new JsonObject();
      json.addProperty("version", 1);
      json.add("worlds", GSON.toJsonTree(this.worlds));
      Files.createDirectories(this.file.getParent());
      Path sibling = this.file.resolveSibling(this.file.getFileName() + ".tmp");
      Files.writeString(sibling, GSON.toJson(json), StandardCharsets.UTF_8);

      try {
         Files.move(sibling, this.file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      } catch (AtomicMoveNotSupportedException atomicMoveNotSupportedException) {
         Files.move(sibling, this.file, StandardCopyOption.REPLACE_EXISTING);
      }
   }

   static final class DropEntry {
      String dimension = "minecraft:overworld";
      @Nullable
      MaskDrop drop;

      boolean valid() {
         return this.dimension != null && this.dimension.matches("[a-z0-9_.-]+:[a-z0-9/._-]+") && (this.drop == null || this.drop.valid());
      }
   }
}
