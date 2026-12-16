package dev.koth.engine.utils;

import java.util.Set;

public final class BloodhoundBlockEntityPolicy {
   private static final Set<String> IGNORED = Set.of(
      "mob_spawner",
      "trial_spawner",
      "vault",
      "sculk_sensor",
      "calibrated_sculk_sensor",
      "sculk_catalyst",
      "sculk_shrieker",
      "brushable_block",
      "end_gateway",
      "end_portal",
      "bell",
      "creaking_heart",
      "chest",
      "trapped_chest",
      "barrel",
      "dispenser"
   );

   private BloodhoundBlockEntityPolicy() {
   }

   public static boolean ignored(String id) {
      return id == null || id.isEmpty() || IGNORED.contains(id);
   }

   public static String description(String id) {
      if (id == null) {
         return "block changed";
      } else if (id.contains("sign")) {
         return "sign changed";
      } else if (id.contains("banner")) {
         return "banner changed";
      } else if (id.contains("lectern")) {
         return "lectern used";
      } else if (id.contains("beehive")) {
         return "beehive changed";
      } else if (id.contains("skull")) {
         return "head placed";
      } else {
         return id.contains("jukebox") ? "jukebox used" : "block changed";
      }
   }
}
