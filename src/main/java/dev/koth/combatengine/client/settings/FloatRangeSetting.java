package dev.koth.combatengine.client.settings;

import dev.koth.combatengine.client.utils.MathRng;
import java.util.function.Predicate;

public class FloatRangeSetting extends Setting {
   private float lowerValue;
   private float upperValue;
   private float minimum;
   private float maximum;
   private float step;
   private CharSequence unit = "";
   private CharSequence displayUnit = "";
   private boolean allowOutOfRange;

   public FloatRangeSetting(CharSequence label, float lower, float upper, float minimum, float maximum, float step) {
      super(label);
      this.lowerValue = lower;
      this.upperValue = upper;
      this.minimum = minimum;
      this.maximum = maximum;
      this.step = step;
   }

   public FloatRangeSetting(CharSequence label, float lower, float upper, float minimum, float maximum, float step, CharSequence unit) {
      this(label, lower, upper, minimum, maximum, step);
      this.unit = unit;
      this.displayUnit = unit;
   }

   public FloatRangeSetting(CharSequence label, float lower, float upper, float minimum, float maximum, float step, Predicate<Object> visibleWhen) {
      this(label, lower, upper, minimum, maximum, step);
      this.setVisibilityPredicate(visibleWhen);
   }

   public FloatRangeSetting(
      CharSequence label, float lower, float upper, float minimum, float maximum, float step, CharSequence unit, Predicate<Object> visibleWhen
   ) {
      this(label, lower, upper, minimum, maximum, step, unit);
      this.setVisibilityPredicate(visibleWhen);
   }

   public FloatRangeSetting(String label, float lower, float upper, float minimum, float maximum, float step) {
      this((CharSequence)label, lower, upper, minimum, maximum, step);
   }

   public FloatRangeSetting(String label, float lower, float upper, float minimum, float maximum, float step, String unit) {
      this((CharSequence)label, lower, upper, minimum, maximum, step, (CharSequence)unit);
   }

   public FloatRangeSetting(String label, float lower, float upper, float minimum, float maximum, float step, String unit, Predicate<Object> visibleWhen) {
      this((CharSequence)label, lower, upper, minimum, maximum, step, (CharSequence)unit, visibleWhen);
   }

   public FloatRangeSetting(String label, float lower, float upper, float minimum, float maximum, float step, Predicate<Object> visibleWhen) {
      this((CharSequence)label, lower, upper, minimum, maximum, step, visibleWhen);
   }

   public void setLower(float value) {
      this.lowerValue = this.allowOutOfRange ? value : Math.max(this.minimum, Math.min(this.maximum, value));
   }

   public void setUpper(float value) {
      this.upperValue = this.allowOutOfRange ? value : Math.max(this.minimum, Math.min(this.maximum, value));
   }

   public void incrementLower() {
      this.setLower(Math.min(this.upperValue, Math.min(this.maximum, this.lowerValue + this.step)));
   }

   public void decrementLower() {
      this.setLower(Math.max(this.minimum, this.lowerValue - this.step));
   }

   public void incrementUpper() {
      this.setUpper(Math.min(this.maximum, this.upperValue + this.step));
   }

   public void decrementUpper() {
      this.setUpper(Math.max(this.lowerValue, Math.max(this.minimum, this.upperValue - this.step)));
   }

   public float getLowerFraction() {
      return (this.lowerValue - this.minimum) / (this.maximum - this.minimum);
   }

   public float getUpperFraction() {
      return (this.upperValue - this.minimum) / (this.maximum - this.minimum);
   }

   public float getWidth() {
      return this.upperValue - this.lowerValue;
   }

   public float sampleUniform() {
      return (float)(Math.random() * (this.upperValue - this.lowerValue)) + this.lowerValue;
   }

   public float sampleGaussian() {
      float mean = (this.lowerValue + this.upperValue) / 2.0F;
      float deviation = (this.upperValue - this.lowerValue) / 6.0F;
      float sample = (float)(MathRng.random.nextGaussian() * deviation + mean);
      return Math.max(this.lowerValue, Math.min(this.upperValue, sample));
   }

   @Override
   public CharSequence getUnit() {
      return this.unit;
   }

   @Override
   public String getTypeId() {
      return "rng";
   }

   public float getLower() {
      return this.lowerValue;
   }

   public float getUpper() {
      return this.upperValue;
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

   public CharSequence getDisplayUnit() {
      return this.displayUnit;
   }

   public boolean isOutOfRangeAllowed() {
      return this.allowOutOfRange;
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

   public void setDisplayUnit(CharSequence unit) {
      this.displayUnit = unit;
   }

   public void setAllowOutOfRange(boolean allow) {
      this.allowOutOfRange = allow;
   }
}
