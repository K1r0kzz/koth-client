package dev.koth.combatengine.client.settings;

import java.util.function.Predicate;

public class Setting {
   private final CharSequence label;
   private Predicate<Object> visibilityPredicate;
   private Runnable changeCallback;
   private CharSequence description = "";
   private CharSequence tooltip = "";
   private boolean restricted;

   public Setting(CharSequence label) {
      this.label = label;
   }

   public Setting(CharSequence label, Predicate<Object> visibilityPredicate) {
      this(label);
      this.visibilityPredicate = visibilityPredicate;
   }

   public Setting(String label) {
      this((CharSequence)label);
   }

   public String getName() {
      return this.label.toString();
   }

   public CharSequence getLabel() {
      return this.label;
   }

   public CharSequence getUnit() {
      return "";
   }

   public String getTypeId() {
      return "";
   }

   public boolean isAvailable() {
      return !this.restricted;
   }

   public boolean isVisible() {
      return !this.isAvailable() ? false : this.visibilityPredicate == null || this.visibilityPredicate.test(null);
   }

   public Setting restrict() {
      this.restricted = true;
      return this;
   }

   public Setting onChange(Runnable callback) {
      this.changeCallback = callback;
      return this;
   }

   public Setting tooltip(CharSequence text) {
      this.tooltip = (CharSequence)(text == null ? "" : text);
      return this;
   }

   public Setting description(CharSequence text) {
      this.description = (CharSequence)(text == null ? "" : text);
      return this;
   }

   public void notifyChanged() {
      if (this.changeCallback != null) {
         this.changeCallback.run();
      }
   }

   public String getTooltipText() {
      return this.tooltip.toString();
   }

   public Predicate<Object> getVisibilityPredicate() {
      return this.visibilityPredicate;
   }

   public Runnable getChangeCallback() {
      return this.changeCallback;
   }

   public CharSequence getDescription() {
      return this.description;
   }

   public CharSequence getTooltip() {
      return this.tooltip;
   }

   public boolean isRestricted() {
      return this.restricted;
   }

   public void setVisibilityPredicate(Predicate<Object> predicate) {
      this.visibilityPredicate = predicate;
   }

   public void setChangeCallback(Runnable callback) {
      this.changeCallback = callback;
   }
}
