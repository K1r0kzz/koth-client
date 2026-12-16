package dev.koth.combatengine.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class ProfileStore {
   private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
   private static final int MAX_STORE_BYTES = 33554432;
   private final Path directory;

   public ProfileStore(Path directory) {
      this.directory = directory.toAbsolutePath().normalize();
   }

   public boolean isAvailable() {
      return true;
   }

   public JsonObject listProfiles() {
      return JsonParser.parseString(this.executeOperation("list_profiles_json", null)).getAsJsonObject();
   }

   public JsonObject getProfile(String id) {
      return JsonParser.parseString(this.executeOperation("get_profile_json", new String[]{id})).getAsJsonObject();
   }

   public JsonObject saveProfile(ProfileStore.SaveRequest request) {
      String[] arguments = request == null
         ? null
         : new String[]{request.id(), request.name(), request.description(), request.visibility(), request.type(), request.data()};
      return JsonParser.parseString(this.executeOperation("save_profile_json", arguments)).getAsJsonObject();
   }

   public JsonObject selectProfile(String id) {
      return JsonParser.parseString(this.executeOperation("select_profile_json", new String[]{id})).getAsJsonObject();
   }

   public JsonObject deleteProfile(String id) {
      return JsonParser.parseString(this.executeOperation("delete_profile_json", new String[]{id})).getAsJsonObject();
   }

   public synchronized String executeOperation(String operation, String[] arguments) {
      if ("is_available".equals(operation)) {
         return "true";
      } else if (!Set.of("list_profiles_json", "get_profile_json", "save_profile_json", "select_profile_json", "delete_profile_json")
         .contains(operation == null ? "" : operation)) {
         return JSON.toJson(failureResponse("This operation is unavailable offline"));
      } else {
         try {
            Files.createDirectories(this.directory);

            String var8;
            try (
               FileChannel channel = FileChannel.open(this.directory.resolve("profiles.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
               FileLock lock = channel.tryLock();
            ) {
               if (lock == null) {
                  return JSON.toJson(failureResponse("Local configs are in use by another instance"));
               }

               JsonObject store = this.readStore();
               boolean changed = false;
               JsonObject response;
               switch (operation) {
                  case "list_profiles_json":
                     response = successResponse(store);
                     JsonArray configs = new JsonArray();

                     for (JsonElement element : store.getAsJsonArray("profiles")) {
                        configs.add(profileMetadata(element.getAsJsonObject(), textField(store, "activeConfigId")));
                     }

                     response.add("configs", configs);
                     break;
                  case "get_profile_json":
                     String idxx = argument(arguments, 0);
                     if (idxx.isEmpty()) {
                        idxx = textField(store, "activeConfigId");
                     }

                     JsonObject profilexx = findProfile(store, idxx);
                     response = profilexx == null ? failureResponse("Local config not found") : profileResponse(store, profilexx);
                     break;
                  case "save_profile_json":
                     if (arguments == null || arguments.length != 6) {
                        throw new IllegalArgumentException("Invalid config save arguments");
                     }

                     String idxs = argument(arguments, 0);
                     String name = argument(arguments, 1);
                     String data = argument(arguments, 5);
                     if (name.isBlank()) {
                        throw new IllegalArgumentException("Config name is required");
                     }

                     JsonObject profilexs = idxs.isEmpty() ? null : findProfile(store, idxs);
                     if (!idxs.isEmpty() && profilexs == null) {
                        throw new IllegalArgumentException("Local config not found");
                     }

                     if (!data.isEmpty() && !JsonParser.parseString(data).isJsonObject()) {
                        throw new IllegalArgumentException("Config data must be a JSON object");
                     }

                     long now = System.currentTimeMillis();
                     if (profilexs == null) {
                        profilexs = new JsonObject();
                        JsonObject config = new JsonObject();
                        idxs = UUID.randomUUID().toString();
                        config.addProperty("id", idxs);
                        config.addProperty("author", "Local");
                        config.addProperty("createdAt", now);

                        for (String field : new String[]{"serverName", "serverIp", "serverIconBase64", "sourceId", "publishedId"}) {
                           config.addProperty(field, "");
                        }

                        config.addProperty("owned", true);
                        config.addProperty("publishedChanges", false);
                        config.addProperty("updateAvailable", false);
                        profilexs.add("config", config);
                        profilexs.addProperty("data", "{}");
                        store.getAsJsonArray("profiles").add(profilexs);
                        if (textField(store, "activeConfigId").isEmpty()) {
                           store.addProperty("activeConfigId", idxs);
                        }
                     }

                     JsonObject config = profilexs.getAsJsonObject("config");
                     config.addProperty("name", name);
                     config.addProperty("description", argument(arguments, 2));
                     config.addProperty("visibility", "public".equalsIgnoreCase(argument(arguments, 3)) ? "public" : "private");
                     config.addProperty("type", "rage".equalsIgnoreCase(argument(arguments, 4)) ? "rage" : "legit");
                     config.addProperty("updatedAt", now);
                     if (!data.isEmpty()) {
                        profilexs.addProperty("data", data);
                     }

                     response = profileResponse(store, profilexs);
                     changed = true;
                     break;
                  case "select_profile_json":
                     String idx = argument(arguments, 0);
                     JsonObject profilex = findProfile(store, idx);
                     if (profilex == null && !idx.isEmpty()) {
                        throw new IllegalArgumentException("Local config not found");
                     }

                     store.addProperty("activeConfigId", idx);
                     response = profilex == null ? successResponse(store) : profileResponse(store, profilex);
                     if (profilex == null) {
                        response.add("config", JsonNull.INSTANCE);
                        response.addProperty("data", "");
                     }

                     changed = true;
                     break;
                  case "delete_profile_json":
                     String id = argument(arguments, 0);
                     JsonObject profile = findProfile(store, id);
                     if (profile == null) {
                        throw new IllegalArgumentException("Local config not found");
                     }

                     store.getAsJsonArray("profiles").remove(profile);
                     if (id.equals(textField(store, "activeConfigId"))) {
                        store.addProperty("activeConfigId", "");
                     }

                     response = successResponse(store);
                     response.addProperty("deletedConfigId", id);
                     changed = true;
                     break;
                  default:
                     throw new AssertionError(operation);
               }

               if (changed) {
                  this.writeStore(store);
               }

               var8 = JSON.toJson(response);
            }

            return var8;
         } catch (Exception var25) {
            String error = var25 instanceof IllegalArgumentException
               ? var25.getMessage()
               : "Could not read or save local configs (" + var25.getClass().getSimpleName() + ")";
            System.err.println("[kothcombat local configs] " + error);
            return JSON.toJson(failureResponse(error));
         }
      }
   }

   private JsonObject readStore() throws IOException {
      Path file = this.directory.resolve("profiles.json");
      if (!Files.exists(file)) {
         JsonObject store = new JsonObject();
         store.addProperty("formatVersion", 1);
         store.addProperty("activeConfigId", "");
         store.add("profiles", new JsonArray());
         return store;
      } else if (Files.size(file) > 33554432L) {
         throw new IOException("Config store is too large");
      } else {
         JsonObject store = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
         if (store.get("formatVersion").getAsInt() == 1 && store.get("profiles").isJsonArray()) {
            Set<String> ids = new HashSet<>();

            for (JsonElement element : store.getAsJsonArray("profiles")) {
               JsonObject profile = element.getAsJsonObject();
               JsonObject config = profile.getAsJsonObject("config");
               String id = textField(config, "id");
               if (id.isEmpty() || !ids.add(id) || !JsonParser.parseString(textField(profile, "data")).isJsonObject()) {
                  throw new IOException("Invalid config store");
               }

               for (String field : new String[]{
                  "name", "description", "author", "visibility", "type", "serverName", "serverIp", "serverIconBase64", "sourceId", "publishedId"
               }) {
                  textField(config, field);
               }

               config.get("createdAt").getAsLong();
               config.get("updatedAt").getAsLong();
            }

            String activeId = textField(store, "activeConfigId");
            if (!activeId.isEmpty() && !ids.contains(activeId)) {
               throw new IOException("Invalid selected config");
            } else {
               return store;
            }
         } else {
            throw new IOException("Unsupported config store format");
         }
      }
   }

   private void writeStore(JsonObject store) throws IOException {
      byte[] bytes = JSON.toJson(store).getBytes(StandardCharsets.UTF_8);
      if (bytes.length > 33554432) {
         throw new IOException("Config store is too large");
      } else {
         Path file = this.directory.resolve("profiles.json");
         Path temporaryFile = Files.createTempFile(this.directory, "profiles-", ".tmp");

         try {
            try (FileChannel channel = FileChannel.open(temporaryFile, StandardOpenOption.WRITE)) {
               ByteBuffer buffer = ByteBuffer.wrap(bytes);

               while (buffer.hasRemaining()) {
                  channel.write(buffer);
               }

               channel.force(true);
            }

            if (Files.exists(file)) {
               Files.copy(file, this.directory.resolve("profiles.json.bak"), StandardCopyOption.REPLACE_EXISTING);
            }

            try {
               Files.move(temporaryFile, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException var14) {
               Files.move(temporaryFile, file, StandardCopyOption.REPLACE_EXISTING);
            }
         } finally {
            Files.deleteIfExists(temporaryFile);
         }
      }
   }

   private static String textField(JsonObject object, String key) {
      return object.get(key).getAsString();
   }

   private static String argument(String[] arguments, int index) {
      return arguments != null && index < arguments.length && arguments[index] != null ? arguments[index] : "";
   }

   private static JsonObject findProfile(JsonObject store, String id) {
      for (JsonElement element : store.getAsJsonArray("profiles")) {
         JsonObject profile = element.getAsJsonObject();
         if (id.equals(textField(profile.getAsJsonObject("config"), "id"))) {
            return profile;
         }
      }

      return null;
   }

   private static JsonObject profileMetadata(JsonObject profile, String activeId) {
      JsonObject config = profile.getAsJsonObject("config").deepCopy();
      config.addProperty("active", activeId.equals(textField(config, "id")));
      return config;
   }

   private static JsonObject successResponse(JsonObject store) {
      JsonObject response = new JsonObject();
      response.addProperty("success", true);
      response.addProperty("error", "");
      response.addProperty("activeConfigId", textField(store, "activeConfigId"));
      return response;
   }

   private static JsonObject profileResponse(JsonObject store, JsonObject profile) {
      JsonObject response = successResponse(store);
      response.add("config", profileMetadata(profile, textField(store, "activeConfigId")));
      response.addProperty("data", textField(profile, "data"));
      return response;
   }

   private static JsonObject failureResponse(String error) {
      JsonObject response = new JsonObject();
      response.addProperty("success", false);
      response.addProperty("error", error);
      return response;
   }

   public record SaveRequest(String id, String name, String description, String visibility, String type, String data) {
   }
}
