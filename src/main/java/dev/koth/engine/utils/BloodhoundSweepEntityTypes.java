package dev.koth.engine.utils;

public final class BloodhoundSweepEntityTypes {
   private BloodhoundSweepEntityTypes() {
   }

   public static boolean alwaysExcluded(String id) {
      return switch (id) {
         case "block_display", "item_display", "text_display", "interaction", "marker", "wandering_trader", "trader_llama", "chest_minecart" -> true;
         default -> false;
      };
   }

   public static boolean fixedRelevant(String id, boolean overworld, boolean end, int y) {
      return switch (id) {
         case "player", "painting", "villager", "iron_golem", "snow_golem", "copper_golem", "hopper_minecart", "tnt_minecart", "furnace_minecart" -> true;
         case "item_frame", "glow_item_frame", "shulker" -> !end;
         case "item", "allay" -> overworld && y < 0;
         default -> id.endsWith("_chest_boat") || id.endsWith("_chest_raft");
      };
   }
}
