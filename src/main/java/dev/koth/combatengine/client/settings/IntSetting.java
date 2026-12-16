package dev.koth.combatengine.client.settings;

import java.util.function.Predicate;

public class IntSetting extends Setting {
   private int value;
   private int minimum;
   private int maximum;
   private CharSequence unit = "";
   private String cachedUnitText = "";
   private boolean allowOutOfRange;

   public IntSetting(CharSequence label, int value, int minimum, int maximum) {
      super(label);
      this.value = value;
      this.minimum = minimum;
      this.maximum = maximum;
   }

   public IntSetting(CharSequence label, int value, int minimum, int maximum, CharSequence unit) {
      this(label, value, minimum, maximum);
      this.unit = unit;
      this.cachedUnitText = null;
   }

   public IntSetting(CharSequence label, int value, int minimum, int maximum, String unit) {
      this(label, value, minimum, maximum);
      this.unit = unit;
      this.cachedUnitText = unit;
   }

   public IntSetting(CharSequence label, int value, int minimum, int maximum, Predicate<Object> visibleWhen) {
      this(label, value, minimum, maximum);
      this.setVisibilityPredicate(visibleWhen);
   }

   public IntSetting(CharSequence label, int value, int minimum, int maximum, CharSequence unit, Predicate<Object> visibleWhen) {
      this(label, value, minimum, maximum, unit);
      this.setVisibilityPredicate(visibleWhen);
   }

   public IntSetting(CharSequence label, int value, int minimum, int maximum, String unit, Predicate<Object> visibleWhen) {
      this(label, value, minimum, maximum, unit);
      this.setVisibilityPredicate(visibleWhen);
   }

   public IntSetting(String label, int value, int minimum, int maximum) {
      this((CharSequence)label, value, minimum, maximum);
   }

   public IntSetting(String label, int value, int minimum, int maximum, String unit) {
      this((CharSequence)label, value, minimum, maximum, unit);
   }

   public IntSetting(String label, int value, int minimum, int maximum, String unit, Predicate<Object> visibleWhen) {
      this((CharSequence)label, value, minimum, maximum, unit, visibleWhen);
   }

   public IntSetting(String label, int value, int minimum, int maximum, Predicate<Object> visibleWhen) {
      this((CharSequence)label, value, minimum, maximum, visibleWhen);
   }

   public void setValue(int value) {
      this.value = this.allowOutOfRange ? value : Math.max(this.minimum, Math.min(this.maximum, value));
      this.notifyChanged();
   }

   public void setValueSilently(int value) {
      this.value = Math.max(this.minimum, Math.min(this.maximum, value));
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

   @Override
   public String getTypeId() {
      return "int";
   }

   public int getValue() {
      return this.value;
   }

   public int getMinimum() {
      return this.minimum;
   }

   public int getMaximum() {
      return this.maximum;
   }

   public void setMinimum(int minimum) {
      this.minimum = minimum;
   }

   public void setMaximum(int maximum) {
      this.maximum = maximum;
   }

   public void setUnit(CharSequence unit) {
      this.unit = unit;
   }

   public void setCachedUnitText(String text) {
      this.cachedUnitText = text;
   }

   public void setAllowOutOfRange(boolean allow) {
      this.allowOutOfRange = allow;
   }

   public boolean isOutOfRangeAllowed() {
      return this.allowOutOfRange;
   }
}
