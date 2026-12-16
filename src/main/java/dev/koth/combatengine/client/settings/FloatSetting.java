package dev.koth.combatengine.client.settings;

import java.util.function.Predicate;

public class FloatSetting extends Setting {
   private float value;
   private float minimum;
   private float maximum;
   private float step;
   private CharSequence unit = "";
   private String cachedUnitText = "";
   public boolean allowOutOfRange;
   private float displayOverride = Float.NaN;
   private CharSequence displayOverrideText;

   public FloatSetting(CharSequence label, float value, float minimum, float maximum, float step) {
      super(label);
      this.value = value;
      this.minimum = minimum;
      this.maximum = maximum;
      this.step = step;
   }

   public FloatSetting(CharSequence label, float value, float minimum, float maximum, float step, CharSequence unit) {
      this(label, value, minimum, maximum, step);
      this.unit = unit;
      this.cachedUnitText = null;
   }

   public FloatSetting(CharSequence label, float value, float minimum, float maximum, float step, String unit) {
      this(label, value, minimum, maximum, step);
      this.unit = unit;
      this.cachedUnitText = unit;
   }

   public FloatSetting(CharSequence label, float value, float minimum, float maximum, float step, Predicate<Object> visibleWhen) {
      this(label, value, minimum, maximum, step);
      this.setVisibilityPredicate(visibleWhen);
   }

   public FloatSetting(CharSequence label, float value, float minimum, float maximum, float step, CharSequence unit, Predicate<Object> visibleWhen) {
      this(label, value, minimum, maximum, step, unit);
      this.setVisibilityPredicate(visibleWhen);
   }

   public FloatSetting(CharSequence label, float value, float minimum, float maximum, float step, String unit, Predicate<Object> visibleWhen) {
      this(label, value, minimum, maximum, step, unit);
      this.setVisibilityPredicate(visibleWhen);
   }

   public FloatSetting(String label, float value, float minimum, float maximum, float step, Predicate<Object> visibleWhen) {
      this((CharSequence)label, value, minimum, maximum, step, visibleWhen);
   }

   public FloatSetting(String label, float value, float minimum, float maximum, float step) {
      this((CharSequence)label, value, minimum, maximum, step);
   }

   public FloatSetting(String label, float value, float minimum, float maximum, float step, String unit) {
      this((CharSequence)label, value, minimum, maximum, step, unit);
   }

   public FloatSetting(String label, float value, float minimum, float maximum, float step, String unit, Predicate<Object> visibleWhen) {
      this((CharSequence)label, value, minimum, maximum, step, unit, visibleWhen);
   }

   public String getUnitText() {
      if (this.cachedUnitText != null) {
         return this.cachedUnitText;
      } else if (this.unit == null) {
         return null;
      } else {
         this.cachedUnitText = this.unit.toString();
         return this.cachedUnitText;
      }
   }

   @Override
   public CharSequence getUnit() {
      return this.unit;
   }

   public FloatSetting displayAs(float specialValue, CharSequence text) {
      this.displayOverride = specialValue;
      this.displayOverrideText = text;
      return this;
   }

   public CharSequence getDisplayOverride() {
      return !Float.isNaN(this.displayOverride) && this.displayOverrideText != null && this.value == this.displayOverride ? this.displayOverrideText : null;
   }

   public void increment() {
      this.setValue(Math.min(this.value + this.step, this.maximum));
   }

   public void decrement() {
      this.setValue(Math.max(this.value - this.step, this.minimum));
   }

   public void setValue(float value) {
      this.value = this.allowOutOfRange ? value : Math.max(this.minimum, Math.min(this.maximum, value));
      this.notifyChanged();
   }

   public void setValueSilently(float value) {
      this.value = Math.max(this.minimum, Math.min(this.maximum, value));
   }

   @Override
   public String getTypeId() {
      return "flt";
   }

   public float getValue() {
      return this.value;
   }

   public float getMinimum() {
      return this.minimum;
   }

   public float getMaximum() {
      return this.maximum;
   }

   public float getStep() {
      return this.step;
   }

   public float getDisplayOverrideValue() {
      return this.displayOverride;
   }

   public CharSequence getDisplayOverrideText() {
      return this.displayOverrideText;
   }

   public void setMinimum(float minimum) {
      this.minimum = minimum;
   }

   public void setMaximum(float maximum) {
      this.maximum = maximum;
   }

   public void setStep(float step) {
      this.step = step;
   }

   public void setUnit(CharSequence unit) {
      this.unit = unit;
   }

   public void setCachedUnitText(String text) {
      this.cachedUnitText = text;
   }

   public void setDisplayOverrideValue(float value) {
      this.displayOverride = value;
   }

   public void setDisplayOverrideText(CharSequence text) {
      this.displayOverrideText = text;
   }

   public void setAllowOutOfRange(boolean allow) {
      this.allowOutOfRange = allow;
   }

   public boolean isOutOfRangeAllowed() {
      return this.allowOutOfRange;
   }
}
