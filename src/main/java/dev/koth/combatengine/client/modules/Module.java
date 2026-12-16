package dev.koth.combatengine.client.modules;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.MinecraftAccess;
import dev.koth.combatengine.client.event.EventBus;
import dev.koth.combatengine.client.handlers.rotation.RotationManager;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.settings.Setting;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;

public class Module implements MinecraftAccess {
   protected static final MinecraftClient client = MinecraftClient.getInstance();
   public List<Setting> settings = new ArrayList<>();
   private boolean enabled = false;
   private InputKey key;
   private boolean holdMode;
   private boolean visible;
   private final ModuleInfo info;

   public Module(ModuleInfo info) {
      this.info = info;
      this.key = info == null ? InputKey.NONE : info.key();
      this.visible = info == null || info.visible();
   }

   protected final RotationManager rotations() {
      return KothCombatClient.handlerManager.getRotationManager();
   }

   public void initSettings(boolean clearExisting) {
      if (clearExisting) {
         this.settings.clear();
      }

      for (Class<?> type = this.getClass(); type != null && Module.class.isAssignableFrom(type); type = type.getSuperclass()) {
         this.collectDeclaredSettings(type);
      }

      this.postInitialize();
   }

   public void initSettings() {
      this.initSettings(true);
   }

   private void collectDeclaredSettings(Class<?> type) {
      for (Field field : type.getDeclaredFields()) {
         field.setAccessible(true);

         try {
            if (field.get(this) instanceof Setting setting && !this.settings.contains(setting)) {
               this.settings.add(setting);
            }
         } catch (IllegalAccessException var8) {
            var8.printStackTrace();
         }
      }
   }

   public void postInitialize() {
   }

   public CharSequence getName() {
      if (this.info == null) {
         return this.getClass().getSimpleName();
      } else {
         CharSequence name = this.info.name();
         return (CharSequence)(name != null && !name.isEmpty() ? name : this.getClass().getSimpleName());
      }
   }

   public CharSequence getDescription() {
      if (this.info == null) {
         return "";
      } else {
         CharSequence description = this.info.description();
         return (CharSequence)(description == null ? "" : description);
      }
   }

   public ModuleCategory getCategory() {
      return this.info == null ? ModuleCategory.INTERNALS : this.info.moduleCategory();
   }

   public void onEnable() {
      EventBus.register(this);
   }

   public void onDisable() {
      EventBus.unregister(this);
   }

   public void toggle() {
      this.setEnabled(!this.enabled);
   }

   public void setEnabled(boolean requested) {
      if (this.enabled != requested) {
         if (!requested || this.canEnable()) {
            this.enabled = requested;
            if (this.enabled) {
               this.onEnable();
            } else {
               this.onDisable();
            }
         }
      }
   }

   public boolean isEnabled() {
      return this.enabled;
   }

   public boolean hasSettings() {
      return !this.settings.isEmpty();
   }

   public void setKey(InputKey key) {
      this.key = key;
   }

   public InputKey getKey() {
      return this.key;
   }

   public void setHoldMode(boolean holdMode) {
      this.holdMode = holdMode;
   }

   public boolean isHoldMode() {
      return this.holdMode;
   }

   public boolean isVisible() {
      return this.visible;
   }

   public void setVisible(boolean visible) {
      this.visible = visible;
   }

   public String getInfoText() {
      return "";
   }

   public CharSequence getSuffix() {
      return "";
   }

   public boolean recordsStateChanges() {
      return true;
   }

   public boolean canEnable() {
      return true;
   }

   public boolean isFilteredFromDefaultList() {
      return false;
   }

   public boolean isKeybindable() {
      return true;
   }

   public boolean requiresMovementCorrection() {
      return false;
   }

   public boolean isPersistent() {
      return true;
   }

   public boolean persistsEnabledState() {
      return true;
   }

   public boolean isOutsideWorld() {
      return client.player == null || client.world == null;
   }
}
