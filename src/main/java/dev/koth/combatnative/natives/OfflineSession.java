package dev.koth.combatnative.natives;

import java.util.Objects;

public final class OfflineSession {
   private static final OfflineSession SHARED = new OfflineSession();
   private static final String PROFILE_LIST_FAILURE = "{\"success\":false,\"error\":\"Cloud service unavailable offline\",\"activeConfigId\":\"\",\"configs\":[]}";
   private static final String PROFILE_FAILURE = "{\"success\":false,\"error\":\"Cloud service unavailable offline\",\"activeConfigId\":\"\",\"config\":null,\"data\":\"\"}";
   private static final String PROFILE_DELETE_FAILURE = "{\"success\":false,\"error\":\"Cloud service unavailable offline\",\"deletedConfigId\":\"\",\"activeConfigId\":\"\"}";
   private volatile boolean initialized;

   public static OfflineSession shared() {
      return SHARED;
   }

   public void markInitialized() {
      this.initialized = true;
   }

   public String call(String operation, String[] arguments) {
      Objects.requireNonNull(operation, "operation");
      if (arguments != null) {
         for (int index = 0; index < arguments.length; index++) {
            Objects.requireNonNull(arguments[index], "arguments[" + index + "]");
         }
      }
      return switch (operation) {
         case "uid" -> this.initialized ? "0" : "";
         case "is_available" -> "true";
         case "list_profiles_json" -> "{\"success\":false,\"error\":\"Cloud service unavailable offline\",\"activeConfigId\":\"\",\"configs\":[]}";
         case "get_profile_json", "save_profile_json", "select_profile_json" -> "{\"success\":false,\"error\":\"Cloud service unavailable offline\",\"activeConfigId\":\"\",\"config\":null,\"data\":\"\"}";
         case "delete_profile_json" -> "{\"success\":false,\"error\":\"Cloud service unavailable offline\",\"deletedConfigId\":\"\",\"activeConfigId\":\"\"}";
         default -> "";
      };
   }
}
