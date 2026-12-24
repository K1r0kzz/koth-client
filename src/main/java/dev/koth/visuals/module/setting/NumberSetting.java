package dev.koth.visuals.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.Locale;
import java.util.function.IntPredicate;
import dev.koth.visuals.annotations.Nullable;

public final class NumberSetting extends Setting<Double> {
   private final double min;
   private final double max;
   private final double step;
   private final NumberSetting.NumberFormat format;
   @Nullable
   private NumberSetting.SlotRange slots;
   @Nullable
   private IntPredicate marked;

   public NumberSetting(String id, String name, @Nullable String description, double x, double min, double max, double step, NumberSetting.NumberFormat format) {
      super(id, name, description, x);
      this.min = min;
      this.max = max;
      this.step = step;
      this.format = format;
   }

   public NumberSetting slots(NumberSetting.SlotRange slots, @Nullable IntPredicate marked) {
      this.slots = slots;
      this.marked = marked;
      return this;
   }

   @Nullable
   public NumberSetting.SlotRange slots() {
      return this.slots;
   }

   public boolean marked(int step) {
      return this.marked != null && this.marked.test(step);
   }

   public double min() {
      return this.min;
   }

   public double max() {
      return this.max;
   }

   public double step() {
      return this.step;
   }

   public float floatValue() {
      return this.value.floatValue();
   }

   public int intValue() {
      return (int)Math.round(this.value);
   }

   public double normalized() {
      return (this.value - this.min) / (this.max - this.min);
   }

   public void setNormalized(double trackX) {
      this.set(this.min + (this.max - this.min) * Math.max(0.0, Math.min(1.0, trackX)));
   }

   public String display() {
      return this.format.apply(this.value);
   }

   public String display(double shown) {
      return this.format.apply(shown);
   }

   protected Double sanitize(Double doubleValue) {
      double min = Math.max(this.min, Math.min(this.max, doubleValue));
      if (this.step > 0.0) {
         min = this.min + Math.round((min - this.min) / this.step) * this.step;
         min = Math.max(this.min, Math.min(this.max, min));
         min = Math.round(min * 1000000.0) / 1000000.0;
      }

      return min;
   }

   @Override
   public JsonElement save() {
      return new JsonPrimitive(this.value);
   }

   @Override
   public void load(JsonElement element) {
      if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
         this.set(element.getAsDouble());
      }
   }

   @FunctionalInterface
   public interface NumberFormat {
      NumberSetting.NumberFormat INTEGER = shown -> Integer.toString((int)Math.round(shown));
      NumberSetting.NumberFormat DECIMAL = shown -> String.format(Locale.ROOT, "%.1f", shown);
      NumberSetting.NumberFormat PERCENT = shown -> Math.round(shown * 100.0) + "%";
      NumberSetting.NumberFormat MULTIPLIER = shown -> String.format(Locale.ROOT, "%.2f×", shown);

      String apply(double shown);

      static NumberSetting.NumberFormat unit(String text) {
         return value -> (Math.abs(value - Math.rint(value)) < 1.0E-6 ? Integer.toString((int)Math.rint(value)) : String.format(Locale.ROOT, "%.1f", value)) + text;
      }
   }

   public static enum SlotRange {
      HOTBAR,
      INVENTORY;
   }
}
