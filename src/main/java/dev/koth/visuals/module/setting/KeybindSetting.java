package dev.koth.visuals.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.koth.visuals.annotations.Nullable;

public final class KeybindSetting extends Setting<Integer> {
   public KeybindSetting(String id, String name, @Nullable String description) {
      this(id, name, description, -1);
   }

   public KeybindSetting(String id, String name, @Nullable String description, int defaultValue) {
      super(id, name, description, defaultValue);
   }

   public int key() {
      return this.value;
   }

   public boolean matches(int key) {
      return this.value != -1 && this.value == key;
   }

   @Override
   public JsonElement save() {
      return new JsonPrimitive(this.value);
   }

   @Override
   public void load(JsonElement element) {
      if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
         this.set(element.getAsInt());
      }
   }
}
