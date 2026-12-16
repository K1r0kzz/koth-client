package dev.koth.combatengine.client.rendering.impl.opengl.font;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public final class Fonts {
   private final Map<String, Font> fonts = new HashMap<>();

   public void register(String key, Font font) {
      if (key != null && font != null) {
         this.fonts.put(key, font);
      }
   }

   public Font get(String key) {
      return this.fonts.get(key);
   }

   public Font getOr(String key, Font fallback) {
      Font font = this.fonts.get(key);
      return font == null ? fallback : font;
   }

   public Set<String> keys() {
      return Set.copyOf(this.fonts.keySet());
   }

   public int size() {
      return this.fonts.size();
   }
}
