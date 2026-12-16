package dev.koth.combatengine.client.settings;

import dev.koth.combatengine.client.utils.strings.Concat;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

public class ChoiceSetting extends Setting {
   private CharSequence selectedOption;
   private List<CharSequence> options;

   public ChoiceSetting(CharSequence label, CharSequence initial, CharSequence... options) {
      this(label, initial, Arrays.asList(options));
   }

   public ChoiceSetting(CharSequence label, CharSequence initial, Predicate<Object> visibleWhen, CharSequence... options) {
      this(label, initial, options);
      this.setVisibilityPredicate(visibleWhen);
   }

   public ChoiceSetting(CharSequence label, CharSequence initial, List<CharSequence> options) {
      super(label);
      this.options = options;
      this.selectedOption = initial;
   }

   private static boolean sameOption(CharSequence first, CharSequence second) {
      return first instanceof Concat left && second instanceof Concat right ? left.sameRepresentation(right) : sameOrdinaryOption(first, second);
   }

   public static boolean sameOrdinaryOption(CharSequence first, CharSequence second) {
      if (first == second) {
         return true;
      } else if (first != null && second != null) {
         int length = first.length();
         if (length != second.length()) {
            return false;
         } else {
            for (int index = 0; index < length; index++) {
               if (Character.toLowerCase(first.charAt(index)) != Character.toLowerCase(second.charAt(index))) {
                  return false;
               }
            }

            return true;
         }
      } else {
         return false;
      }
   }

   public void cycle() {
      int index = -1;

      for (int candidate = 0; candidate < this.options.size(); candidate++) {
         if (sameOption(this.options.get(candidate), this.selectedOption)) {
            index = candidate;
            break;
         }
      }

      if (index == -1) {
         index = 0;
      }

      index = (index + 1) % this.options.size();
      this.selectedOption = this.options.get(index);
      this.notifyChanged();
   }

   public boolean isSelected(CharSequence option) {
      return sameOption(this.selectedOption, option);
   }

   public CharSequence getValue() {
      return this.selectedOption;
   }

   public void setValue(CharSequence option) {
      this.selectedOption = option;
      this.notifyChanged();
   }

   public void setValueSilently(CharSequence option) {
      this.selectedOption = option;
   }

   public List<CharSequence> getOptions() {
      return this.options;
   }

   public void setOptions(List<CharSequence> options) {
      this.options = options;
   }

   @Override
   public String getTypeId() {
      return "mod";
   }
}
