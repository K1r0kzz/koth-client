package dev.koth.addon.fx.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.List;

public class BooleanSetting extends Setting {
   private final boolean fallback;
   private boolean value;
   public BooleanSetting(String name, boolean value) { super(name); this.value = value; this.fallback = value; }
   public boolean get() { return this.value; }
   public dev.koth.addon.fx.util.ImBoolean value() { return new dev.koth.addon.fx.util.ImBoolean(this.value); }
   public void set(boolean value) { if (this.value != value) { this.value = value; this.notifyChanged(); } }
   @Override public List<JsonElement> kothRow() {
      return List.of(new JsonPrimitive(this.name()), new JsonPrimitive("check"), new JsonPrimitive(this.fallback), new JsonPrimitive(""));
   }
   @Override public void accept(JsonElement value) { if (value != null && value.isJsonPrimitive()) this.set(value.getAsBoolean()); }
}
