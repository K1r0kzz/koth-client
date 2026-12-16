package dev.koth.combatengine.client.settings.range;

public final class NamedRange {
   private final CharSequence label;
   private boolean enabled = true;
   private float lower;
   private float upper;

   public NamedRange(CharSequence label) {
      this(label, 0.0F, Float.MAX_VALUE);
   }

   public NamedRange(CharSequence label, float lower, float upper) {
      this.label = label;
      this.lower = lower;
      this.upper = upper;
   }

   public NamedRange disabled() {
      this.enabled = false;
      return this;
   }

   public void constrain(float first, float second, RangeBounds bounds) {
      float a = round(Math.max(bounds.minimum(), Math.min(bounds.maximum(), first)));
      float b = round(Math.max(bounds.minimum(), Math.min(bounds.maximum(), second)));
      this.lower = Math.min(a, b);
      this.upper = Math.max(a, b);
   }

   private static float round(float value) {
      return Math.round(value * 10000.0F) / 10000.0F;
   }

   public CharSequence getLabel() {
      return this.label;
   }

   public boolean isEnabled() {
      return this.enabled;
   }

   public float getLower() {
      return this.lower;
   }

   public float getUpper() {
      return this.upper;
   }

   public void setEnabled(boolean enabled) {
      this.enabled = enabled;
   }
}
