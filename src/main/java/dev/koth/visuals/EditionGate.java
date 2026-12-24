package dev.koth.visuals;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.koth.visuals.module.ModuleCategory;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;

public final class EditionGate {
   private static final Set<String> NOT_IN_VISUALS = Set.of(
      "silent_aura",
      "aim_assist",
      "auto_clicker",
      "triggerbot",
      "hit_select",
      "w_tap",
      "hit_flick",
      "shield_breaker",
      "backtrack",
      "velocity",
      "mace_bot",
      "spear_lance",
      "crystal_assist",
      "auto_totem",
      "crystal_aura",
      "uhc_bot",
      "grim_bypasses",
      "inventory_move",
      "water_speed",
      "elytra_recast",
      "auto_elytra",
      "target_strafe",
      "click_pearl",
      "auto_potion",
      "auto_gapple",
      "fake_lag",
      "player_esp",
      "storage_esp",
      "block_esp",
      "block_entity_debug",
      "target_esp",
      "xray",
      "freecam",
      "freecam_speed",
      "light_debug",
      "radar",
      "cave_analyzer",
      "chunk_finder",
      "sus_chunk_finder",
      "packet_probe",
      "bypass",
      "opsec_avengers",
      "auto_base_finder",
      "face_use",
      "auto_tool",
      "auto_tpa",
      "anti_vanish",
      "staff_list",
      "goliath_checker",
      "goliath_atlas",
      "goliath_rtp",
      "bot_spear_mace",
      "bot_sword",
      "bot_crystal",
      "bot_pot"
   );
   private static final boolean VISUALS = "visuals".equals(read());

   private EditionGate() {
   }

   public static boolean visuals() {
      return VISUALS;
   }

   public static boolean allows(String id) {
      return !VISUALS || !NOT_IN_VISUALS.contains(id);
   }

   public static ModuleCategory placed(ModuleCategory category) {
      return VISUALS && category == ModuleCategory.COMBAT ? ModuleCategory.RENDER : category;
   }

   private static String read() {
      try (InputStream stream = EditionGate.class.getResourceAsStream("/kothgfx-loader.json")) {
         if (stream != null) {
            JsonObject manifest = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonElement edition = manifest.get("edition");
            if (edition != null && edition.isJsonPrimitive()) {
               return edition.getAsString();
            }
         }
      } catch (IOException | RuntimeException error) {
         KothBase.LOGGER.warn("Could not read the edition from the loader manifest", error);
      }

      return "full";
   }
}
