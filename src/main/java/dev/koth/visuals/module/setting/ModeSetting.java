package dev.koth.visuals.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.List;
import java.util.Map;
import dev.koth.visuals.annotations.Nullable;

public final class ModeSetting extends Setting<String> {
   private final List<String> modes;
   private Map<String, String> renamed = Map.of();

   public ModeSetting(String id, String name, @Nullable String description, String defaultValue, List<String> camos) {
      super(id, name, description, defaultValue);
      if (!camos.contains(defaultValue)) {
         throw new IllegalArgumentException("Default mode " + defaultValue + " is not one of " + camos);
      } else {
         this.modes = List.copyOf(camos);
      }
   }

   public ModeSetting renamed(Map<String, String> map) {
      this.renamed = Map.copyOf(map);
      return this;
   }

   public List<String> modes() {
      return this.modes;
   }

   public int index() {
      return Math.max(0, this.modes.indexOf(this.value));
   }

   public void select(int index) {
      this.value = this.modes.get(Math.floorMod(index, this.modes.size()));
   }

   public boolean is(String text) {
      return this.value.equals(text);
   }

   protected String sanitize(String text) {
      String renamedMode = this.renamed.getOrDefault(text, text);
      return this.modes.contains(renamedMode) ? renamedMode : this.value;
   }

   @Override
   public JsonElement save() {
      return new JsonPrimitive(this.value);
   }

   @Override
   public void load(JsonElement element) {
      if (element.isJsonPrimitive()) {
         this.set(element.getAsString());
      }
   }
}
