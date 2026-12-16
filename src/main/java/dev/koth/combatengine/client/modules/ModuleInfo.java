package dev.koth.combatengine.client.modules;

import dev.koth.combatengine.client.keyboard.InputKey;

public record ModuleInfo(CharSequence name, CharSequence description, ModuleCategory moduleCategory, InputKey key, boolean visible) {
   public ModuleInfo(CharSequence name, CharSequence description, ModuleCategory moduleCategory, InputKey key, boolean visible) {
      try {
         Class.forName(Module.class.getName(), true, Module.class.getClassLoader());
      } catch (ClassNotFoundException var7) {
         throw new IllegalStateException("Resolved class initialization failed", var7);
      }

      CharSequence var8 = name == null ? "" : name;
      CharSequence var9 = description == null ? "" : description;
      moduleCategory = moduleCategory == null ? ModuleCategory.INTERNALS : moduleCategory;
      key = key == null ? InputKey.NONE : key;
      this.name = (CharSequence)var8;
      this.description = (CharSequence)var9;
      this.moduleCategory = moduleCategory;
      this.key = key;
      this.visible = visible;
   }

   public ModuleInfo(CharSequence name, CharSequence description, ModuleCategory moduleCategory, InputKey key) {
      this(name, description, moduleCategory, key, true);
   }

   public ModuleInfo(CharSequence name, CharSequence description, ModuleCategory moduleCategory, int keyCode, boolean visible) {
      this(name, description, moduleCategory, InputKey.fromCode(keyCode), visible);
   }

   public ModuleInfo(CharSequence name, CharSequence description, ModuleCategory moduleCategory, int keyCode) {
      this(name, description, moduleCategory, keyCode, true);
   }

   public ModuleInfo(CharSequence name, CharSequence description, ModuleCategory moduleCategory, boolean visible) {
      this(name, description, moduleCategory, InputKey.NONE, visible);
   }

   public ModuleInfo(CharSequence name, CharSequence description, ModuleCategory moduleCategory) {
      this(name, description, moduleCategory, InputKey.NONE, true);
   }
}
