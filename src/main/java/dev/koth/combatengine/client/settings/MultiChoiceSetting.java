package dev.koth.combatengine.client.settings;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.Predicate;

public class MultiChoiceSetting extends Setting {
   private final LinkedHashMap<CharSequence, Boolean> selectedOptions = new LinkedHashMap<>();
   private boolean selectionMode;

   public MultiChoiceSetting(CharSequence label, CharSequence... options) {
      super(label);

      for (CharSequence option : options) {
         this.selectedOptions.put(option, false);
      }
   }

   public MultiChoiceSetting(CharSequence label, Predicate<Object> visibleWhen, CharSequence... options) {
      this(label, options);
      this.setVisibilityPredicate(visibleWhen);
   }

   public MultiChoiceSetting selectionMode() {
      this.selectionMode = true;
      return this;
   }

   private static boolean sameLabel(CharSequence first, CharSequence second) {
      if (first == second) {
         return true;
      } else if (first != null && second != null) {
         int length = first.length();
         if (length != second.length()) {
            return false;
         } else {
            for (int index = 0; index < length; index++) {
               if (first.charAt(index) != second.charAt(index)) {
                  return false;
               }
            }

            return true;
         }
      } else {
         return false;
      }
   }

   public void toggle(CharSequence option) {
      for (CharSequence key : this.selectedOptions.keySet()) {
         if (sameLabel(key, option)) {
            this.selectedOptions.put(key, !this.selectedOptions.get(key));
            this.notifyChanged();
            return;
         }
      }
   }

   public boolean isSelected(CharSequence option) {
      for (CharSequence key : this.selectedOptions.keySet()) {
         if (sameLabel(key, option)) {
            return Boolean.TRUE.equals(this.selectedOptions.get(key));
         }
      }

      return false;
   }

   public void replaceOptions(Map<? extends CharSequence, Boolean> options) {
      this.selectedOptions.clear();
      if (options != null) {
         for (Entry<? extends CharSequence, Boolean> entry : options.entrySet()) {
            this.selectedOptions.put(entry.getKey(), Boolean.TRUE.equals(entry.getValue()));
         }

         this.notifyChanged();
      }
   }

   public void setSelected(CharSequence option, boolean selected) {
      for (CharSequence key : this.selectedOptions.keySet()) {
         if (sameLabel(key, option)) {
            this.selectedOptions.put(key, selected);
            this.notifyChanged();
            return;
         }
      }

      this.selectedOptions.put(option, selected);
      this.notifyChanged();
   }

   public Map<CharSequence, Boolean> getOptions() {
      return Collections.unmodifiableMap(this.selectedOptions);
   }

   public Map<String, Boolean> toStringMap() {
      Map<String, Boolean> result = new LinkedHashMap<>();

      for (Entry<CharSequence, Boolean> entry : this.selectedOptions.entrySet()) {
         result.put(entry.getKey().toString(), entry.getValue());
      }

      return result;
   }

   @Override
   public String getTypeId() {
      return "mmd";
   }

   public LinkedHashMap<CharSequence, Boolean> getMutableOptions() {
      return this.selectedOptions;
   }

   public boolean isSelectionMode() {
      return this.selectionMode;
   }

   public void setSelectionMode(boolean enabled) {
      this.selectionMode = enabled;
   }
}
