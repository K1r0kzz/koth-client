package dev.koth.visuals.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.koth.visuals.annotations.Nullable;

public final class BooleanSetting extends Setting<Boolean> {
   public BooleanSetting(String id, String title, @Nullable String description, boolean defaultValue) {
      super(id, title, description, defaultValue);
   }

   public boolean enabled() {
      return this.value;
   }

   public void toggle() {
      this.value = !this.value;
   }

   @Override
   public JsonElement save() {
      return new JsonPrimitive(this.value);
   }

   @Override
   public void load(JsonElement element) {
      if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isBoolean()) {
         this.value = element.getAsBoolean();
      }
   }
}
