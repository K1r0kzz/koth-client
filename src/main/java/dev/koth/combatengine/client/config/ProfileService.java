package dev.koth.combatengine.client.config;

import com.google.gson.JsonObject;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

public final class ProfileService {
   private final ProfileStore store;

   public ProfileService(Path directory) {
      this.store = new ProfileStore(directory);
   }

   public static ProfileService forClient() {
      return ProfileService.ClientInstance.SERVICE;
   }

   public boolean isAvailable() {
      return this.store.isAvailable();
   }

   public JsonObject listProfiles() {
      return this.store.listProfiles();
   }

   public JsonObject getProfile(String id) {
      return this.store.getProfile(id);
   }

   public JsonObject saveProfile(ProfileStore.SaveRequest request) {
      return this.store.saveProfile(request);
   }

   public JsonObject selectProfile(String id) {
      return this.store.selectProfile(id);
   }

   public JsonObject deleteProfile(String id) {
      return this.store.deleteProfile(id);
   }

   public String executeOperation(String operation, String[] arguments) {
      return this.store.executeOperation(operation, arguments);
   }

   private static final class ClientInstance {
      private static final ProfileService SERVICE = new ProfileService(FabricLoader.getInstance().getConfigDir().resolve("kothcombat"));
   }
}
