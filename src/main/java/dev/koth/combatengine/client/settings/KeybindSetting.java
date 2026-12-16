package dev.koth.combatengine.client.settings;

import dev.koth.combatengine.client.keyboard.InputKey;
import java.util.function.Predicate;

public class KeybindSetting extends Setting {
   private InputKey key;
   private boolean listeningForKey;

   public KeybindSetting(CharSequence label, InputKey key) {
      super(label);
      this.key = key;
   }

   public KeybindSetting(CharSequence label, InputKey key, Predicate<Object> visibleWhen) {
      this(label, key);
      this.setVisibilityPredicate(visibleWhen);
   }

   public KeybindSetting(String label, InputKey key) {
      this((CharSequence)label, key);
   }

   public KeybindSetting(String label, InputKey key, Predicate<Object> visibleWhen) {
      this((CharSequence)label, key, visibleWhen);
   }

   public InputKey getKey() {
      return this.key;
   }

   public boolean isListeningForKey() {
      return this.listeningForKey;
   }

   public void setKey(InputKey key) {
      this.key = key;
   }

   public void setListeningForKey(boolean listening) {
      this.listeningForKey = listening;
   }

   @Override
   public String getTypeId() {
      return "key";
   }
}
