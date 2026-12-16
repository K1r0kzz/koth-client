package dev.koth.combatengine.client.gui.components;

import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.settings.IntSetting;

public final class SliderWidget {
   public final String label;
   public final float min;
   public final float max;
   private float value;
   private boolean dragging;

   public SliderWidget(String label, float min, float max, float initial) {
      this.label = label;
      this.min = min;
      this.max = max;
      this.value = initial;
   }

   public static SliderWidget fromFloat(FloatSetting setting) {
      return new SliderWidget(setting.getName(), setting.getMinimum(), setting.getMaximum(), setting.getValue());
   }

   public static SliderWidget fromInt(IntSetting setting) {
      return new SliderWidget(setting.getName(), setting.getMinimum(), setting.getMaximum(), setting.getValue());
   }

   public float getValue() {
      return this.value;
   }

   public void setValue(float v) {
      this.value = Math.max(this.min, Math.min(this.max, v));
   }

   public float getPercent() {
      return (this.value - this.min) / (this.max - this.min);
   }

   public void setFromPercent(float pct) {
      this.setValue(this.min + (this.max - this.min) * Math.max(0.0F, Math.min(1.0F, pct)));
   }

   public boolean isDragging() {
      return this.dragging;
   }

   public void setDragging(boolean dragging) {
      this.dragging = dragging;
   }
}
