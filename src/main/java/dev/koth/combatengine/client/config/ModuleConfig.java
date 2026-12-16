package dev.koth.combatengine.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.friends.FriendManager;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleManager;
import dev.koth.combatengine.client.modules.internals.ClickGui;
import dev.koth.combatengine.client.settings.Setting;
import dev.koth.combatengine.client.utils.strings.Concat;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;

public final class ModuleConfig implements AutoCloseable {
   private final Gson json = new GsonBuilder().setPrettyPrinting().create();
   private final ModuleConfig.ClientState clientState;
   private final ProfileIo io;
   private final ProfileCatalog catalog;
   private boolean preserveClickGuiBindings;
   public boolean loading;

   public ModuleConfig() {
      this(ProfileService.forClient(), new ModuleConfig.LiveClientState());
   }

   public ModuleConfig(ProfileService profiles, ModuleConfig.ClientState clientState) {
      this.clientState = Objects.requireNonNull(clientState, "clientState");
      this.io = new ProfileIo(profiles);
      this.catalog = new ProfileCatalog(this.io);
   }

   public String getActiveConfigId() {
      return this.catalog.activeConfigId();
   }

   public boolean isAvailable() {
      return this.catalog.isAvailable();
   }

   public List<StoreMeta> list() {
      return this.catalog.refresh();
   }

   public List<String> names() {
      return this.catalog.names();
   }

   public CompletableFuture<List<StoreMeta>> listAsync() {
      return this.io.submit(this::list);
   }

   public JsonObject capture() {
      JsonObject snapshot = new JsonObject();
      JsonArray features = new JsonArray();
      if (this.clientState.features() != null && this.clientState.features().getFeatures() != null) {
         for (Module feature : this.clientState.features().getFeatures()) {
            if (feature.isPersistent()) {
               JsonObject entry = new JsonObject();
               entry.addProperty("name", Concat.shortHash(feature.getName()));
               entry.addProperty("enabled", feature.persistsEnabledState() && feature.isEnabled());
               entry.addProperty("keybind", feature.getKey().toString());
               entry.addProperty("hold", feature.isHoldMode());
               entry.addProperty("vis", feature.isVisible());
               if (feature.hasSettings()) {
                  JsonObject settings = new JsonObject();
                  Set<String> usedKeys = new HashSet<>();

                  for (Setting setting : feature.settings) {
                     String key = SettingCodec.uniqueKey(setting, usedKeys);

                     try {
                        JsonElement value = SettingCodec.encode(setting);
                        if (value != null) {
                           settings.add(key, value);
                        }
                     } catch (Exception var13) {
                        System.err.println("Failed to save setting hash: " + Concat.shortHash(setting.getLabel()));
                        var13.printStackTrace();
                     }
                  }

                  if (!settings.entrySet().isEmpty()) {
                     entry.add("settings", settings);
                  }
               }

               features.add(entry);
            }
         }

         this.captureServer(snapshot);
         this.captureFriends(snapshot);
         snapshot.add("settings", features);
         return snapshot;
      } else {
         snapshot.add("settings", features);
         snapshot.add("friends", new JsonArray());
         snapshot.add("server", new JsonObject());
         return snapshot;
      }
   }

   public String serialize() {
      return this.json.toJson(this.capture());
   }

   public boolean apply(JsonObject snapshot) {
      if (snapshot != null && snapshot.has("settings")) {
         for (JsonElement element : snapshot.getAsJsonArray("settings")) {
            if (element.isJsonObject()) {
               JsonObject entry = element.getAsJsonObject();
               String nameHash = ProfileCodec.textField(entry, "name");
               Module feature = this.findFeature(nameHash);
               if (feature != null && feature.isPersistent()) {
                  if (entry.has("enabled") && feature.persistsEnabledState()) {
                     feature.setEnabled(entry.get("enabled").getAsBoolean());
                  }

                  boolean keepBinding = this.preserveClickGuiBindings && this.clientState.isClickGui(feature);
                  if (!keepBinding && entry.has("keybind")) {
                     feature.setKey(SettingCodec.readKey(entry.get("keybind")));
                  }

                  if (!keepBinding && entry.has("hold")) {
                     feature.setHoldMode(entry.get("hold").getAsBoolean());
                  }

                  if (entry.has("vis")) {
                     feature.setVisible(entry.get("vis").getAsBoolean());
                  }

                  if (entry.has("settings")) {
                     JsonObject settings = entry.getAsJsonObject("settings");
                     Set<String> usedKeys = new HashSet<>();

                     for (Setting setting : feature.settings) {
                        String key = SettingCodec.uniqueKey(setting, usedKeys);
                        if (settings.has(key)) {
                           try {
                              SettingCodec.apply(setting, settings.get(key));
                           } catch (Exception var15) {
                              System.err.println("Failed to load setting hash: " + Concat.shortHash(setting.getLabel()));
                              var15.printStackTrace();
                           }
                        }
                     }
                  }
               }
            }
         }

         this.applyFriends(snapshot);
         this.preserveClickGuiBindings = true;
         return true;
      } else {
         return false;
      }
   }

   public boolean loadSnapshot(String data) {
      this.loading = true;

      boolean var3;
      try {
         return this.apply((JsonObject)this.json.fromJson(data, JsonObject.class));
      } catch (Exception var7) {
         var7.printStackTrace();
         var3 = false;
      } finally {
         this.loading = false;
      }

      return var3;
   }

   public boolean load(String name) {
      if (!this.io.isAvailable()) {
         return false;
      } else if ("_autosave".equals(name)) {
         return this.loadById("");
      } else {
         StoreMeta profile = this.catalog.findByName(name, false);
         return profile != null && this.loadById(profile.id());
      }
   }

   public boolean loadById(String id) {
      JsonObject response = this.io.getProfile(id == null ? "" : id);
      if (!ProfileCodec.isSuccessful(response)) {
         return false;
      } else {
         this.catalog.acceptActiveConfigId(ProfileCodec.textField(response, "activeConfigId"));
         String data = ProfileCodec.textField(response, "data");
         return data.isBlank() || this.loadSnapshot(data);
      }
   }

   public boolean save(String name) {
      return this.clientState.writesDisabled() ? false : this.catalog.saveSnapshot(name, this.serialize());
   }

   public void saveAsync(String name) {
      if (!this.clientState.writesDisabled()) {
         JsonObject snapshot = this.capture();
         this.io.execute(() -> this.saveCapturedSnapshot(name, snapshot));
      }
   }

   private void saveCapturedSnapshot(String name, JsonObject snapshot) {
      this.catalog.saveSnapshot(name, this.json.toJson(snapshot));
   }

   public StoreMeta create(String name, String description, String type) {
      if (this.clientState.writesDisabled()) {
         return null;
      } else {
         String data = this.serialize();
         return this.io.isAvailable() ? this.catalog.save("", name, description, false, type, data) : null;
      }
   }

   public StoreMeta updatePrivate(String id, String name, String description, String type, boolean captureState) {
      if (this.clientState.writesDisabled()) {
         return null;
      } else {
         String data = captureState ? this.serialize() : "";
         return this.io.isAvailable() ? this.catalog.save(id, name, description, false, type, data) : null;
      }
   }

   public StoreMeta updatePublic(String id, String name, String description, String type, boolean captureState) {
      return !this.clientState.writesDisabled() && this.io.isAvailable()
         ? this.catalog.save(id, name, description, true, type, captureState ? this.serialize() : "")
         : null;
   }

   public StoreMeta updateMetadataAndApply(String id, String name, String description, String type) {
      return !this.clientState.writesDisabled() && id != null && !id.isBlank() && this.io.isAvailable()
         ? this.applyProfileResponse(this.io.saveProfile(new ProfileStore.SaveRequest(id, name, description, "PRIVATE", type == null ? "GHOST" : type, "")))
         : null;
   }

   public StoreMeta selectById(String id) {
      return !this.io.isAvailable() ? null : this.applyProfileResponse(this.io.selectProfile(id == null ? "" : id));
   }

   public StoreMeta selectAndApplyPreferred(String selectedId, String preferredId) {
      if (!this.io.isAvailable()) {
         return null;
      } else {
         JsonObject first = this.io.selectProfile(selectedId == null ? "" : selectedId);
         if (!ProfileCodec.isSuccessful(first)) {
            return null;
         } else {
            StoreMeta preferred = this.selectById(preferredId);
            return preferred != null ? preferred : this.applyProfileResponse(first);
         }
      }
   }

   public boolean delete(String id) {
      return id != null && !id.isBlank() && this.io.isAvailable() && this.deleteById(id);
   }

   public boolean deleteByName(String name) {
      if (!this.io.isAvailable()) {
         return false;
      } else {
         StoreMeta profile = this.catalog.findByName(name, true);
         return profile != null && this.deleteById(profile.id());
      }
   }

   public boolean deleteById(String id) {
      if (!this.io.isAvailable()) {
         return false;
      } else {
         String previous = this.catalog.activeConfigId();
         JsonObject response = this.io.deleteProfile(id == null ? "" : id);
         if (!ProfileCodec.isSuccessful(response)) {
            return false;
         } else {
            this.catalog.acceptActiveConfigId(ProfileCodec.textField(response, "activeConfigId"));
            if (previous.equals(id) && !this.catalog.activeConfigId().isBlank()) {
               this.loadById(this.catalog.activeConfigId());
            }

            return true;
         }
      }
   }

   private StoreMeta applyProfileResponse(JsonObject response) {
      if (!ProfileCodec.isSuccessful(response)) {
         return null;
      } else {
         this.catalog.acceptActiveConfigId(ProfileCodec.textField(response, "activeConfigId"));
         String data = ProfileCodec.textField(response, "data");
         if (!data.isBlank()) {
            this.loadSnapshot(data);
         }

         JsonObject config = ProfileCodec.objectField(response, "config");
         return config == null ? null : ProfileCodec.metadata(config);
      }
   }

   private Module findFeature(String hash) {
      if (hash != null && this.clientState.features() != null && this.clientState.features().getFeatures() != null) {
         for (Module feature : this.clientState.features().getFeatures()) {
            if (feature.getName() != null && hash.equals(Concat.shortHash(feature.getName()))) {
               return feature;
            }
         }

         return null;
      } else {
         return null;
      }
   }

   private void captureServer(JsonObject snapshot) {
      JsonObject metadata = new JsonObject();
      ServerInfo server = this.clientState.server();
      if (server == null) {
         metadata.addProperty("name", "singleplayer");
         metadata.addProperty("ip", "");
         snapshot.add("server", metadata);
      } else {
         metadata.addProperty("name", Objects.requireNonNullElse(server.name, ""));
         metadata.addProperty("ip", Objects.requireNonNullElse(server.address, ""));
         byte[] icon = server.getFavicon();
         if (icon != null && icon.length > 0) {
            metadata.addProperty("icon", Base64.getEncoder().encodeToString(icon));
         }

         snapshot.add("server", metadata);
      }
   }

   private void captureFriends(JsonObject snapshot) {
      JsonArray names = new JsonArray();

      for (String friend : this.clientState.friends() == null ? List.<String>of() : this.clientState.friends().names()) {
         if (friend != null && !friend.isBlank()) {
            names.add(friend);
         }
      }

      snapshot.add("friends", names);
   }

   private void applyFriends(JsonObject snapshot) {
      if (this.clientState.friends() != null) {
         List<String> names = new ArrayList<>();
         if (snapshot != null && snapshot.has("friends") && snapshot.get("friends").isJsonArray()) {
            for (JsonElement friend : snapshot.getAsJsonArray("friends")) {
               if (friend != null && !friend.isJsonNull()) {
                  names.add(friend.getAsString());
               }
            }
         }

         this.clientState.friends().replaceAll(names);
      }
   }

   @Override
   public void close() {
      this.io.close();
   }

   public interface ClientState {
      ModuleManager features();

      FriendManager friends();

      ServerInfo server();

      boolean writesDisabled();

      boolean isClickGui(Module var1);
   }

   private static final class LiveClientState implements ModuleConfig.ClientState {
      @Override
      public ModuleManager features() {
         return KothCombatClient.ModuleManager;
      }

      @Override
      public FriendManager friends() {
         return KothCombatClient.friendManager;
      }

      @Override
      public ServerInfo server() {
         return MinecraftClient.getInstance().getCurrentServerEntry();
      }

      @Override
      public boolean writesDisabled() {
         return KothCombatClient.eventsDisabled;
      }

      @Override
      public boolean isClickGui(Module feature) {
         return feature instanceof ClickGui;
      }
   }
}
