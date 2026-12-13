package dev.koth.addon.fx.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.List;

public class NumberSetting extends Setting {
   private final float fallback, min, max;
   private float value, step = 0.01F;
   public NumberSetting(String name, float value, float min, float max) {
      super(name);
      this.min = min;
      this.max = max;
      this.value = value;
      this.fallback = value;
   }
   public NumberSetting step(float step) { this.step = step; return this; }
   public float step() { return this.step; }
   public float get() { return this.value; }
   public float[] value() { return new float[]{this.value}; }
   public int getInt() { return Math.round(this.value); }
   public float min() { return this.min; }
   public float max() { return this.max; }
   public void set(float value) {
      float next = this.snap(value);
      if (next != this.value) { this.value = next; this.notifyChanged(); }
   }
   public float snap(float v) {
      float clamped = Math.max(this.min, Math.min(this.max, v));
      return this.step > 0 ? Math.round((clamped - this.min) / this.step) * this.step + this.min : clamped;
   }
   public String formatted() { return this.step >= 1 ? Integer.toString(this.getInt()) : String.format(java.util.Locale.ROOT, "%.2f", this.value); }
   @Override public List<JsonElement> kothRow() {
      return List.of(new JsonPrimitive(this.name()), new JsonPrimitive("number"), new JsonPrimitive(this.fallback), new JsonPrimitive(""),
         new JsonPrimitive(this.min), new JsonPrimitive(this.max), new JsonPrimitive(this.step));
   }
   @Override public void accept(JsonElement value) { if (value != null && value.isJsonPrimitive()) this.set(value.getAsFloat()); }
}
