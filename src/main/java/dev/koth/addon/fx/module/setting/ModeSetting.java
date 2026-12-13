package dev.koth.addon.fx.module.setting;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;

public class ModeSetting extends Setting {
   private final String fallback;
   private List<String> modes;
   private String value;
   public ModeSetting(String name, String defaultMode, String... modes) {
      super(name);
      this.modes = List.of(modes);
      this.value = defaultMode;
      this.fallback = defaultMode;
   }
   public String get() { return this.value; }
   public boolean is(String mode) { return this.value.equals(mode); }
   public void set(String mode) { if (this.modes.contains(mode) && !mode.equals(this.value)) { this.value = mode; this.notifyChanged(); } }
   public List<String> modes() { return this.modes; }
   public void setModes(List<String> next) {
      this.modes = List.copyOf(next);
      if (!this.modes.isEmpty() && !this.modes.contains(this.value)) this.set(this.modes.get(0));
   }
   public void next() {
      int index = this.modes.indexOf(this.value);
      this.set(this.modes.get((index + 1) % this.modes.size()));
   }
   @Override public List<JsonElement> kothRow() {
      JsonArray options = new JsonArray();
      for (String mode : this.modes) options.add(mode);
      return new ArrayList<>(List.of(new JsonPrimitive(this.name()), new JsonPrimitive("select"), new JsonPrimitive(this.fallback), new JsonPrimitive(""), options));
   }
   @Override public void accept(JsonElement value) { if (value != null && value.isJsonPrimitive()) this.set(value.getAsString()); }
}
