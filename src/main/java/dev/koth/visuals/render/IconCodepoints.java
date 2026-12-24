package dev.koth.visuals.render;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map.Entry;

public final class IconCodepoints {
   private static final Object2IntOpenHashMap<String> CODEPOINTS = new Object2IntOpenHashMap();

   private IconCodepoints() {
   }

   static void load() {
      try (InputStreamReader inputStreamReader = new InputStreamReader(ClientBridge.resourceAccessOpen("assets/kothgfx/fonts/lucide-codepoints.json"), StandardCharsets.UTF_8)) {
         JsonObject asJsonObject = JsonParser.parseReader(inputStreamReader).getAsJsonObject();

         for (var entry : asJsonObject.entrySet()) {
            CODEPOINTS.put(entry.getKey(), (entry.getValue()).getAsInt());
         }
      } catch (Exception exception) {
         KothBase.LOGGER.error("Failed to load icon codepoints", exception);
      }

      CODEPOINTS.defaultReturnValue(-1);
   }

   public static int codepoint(String icon) {
      return CODEPOINTS.getInt(icon);
   }

   public static boolean exists(String text) {
      return CODEPOINTS.containsKey(text);
   }
}
