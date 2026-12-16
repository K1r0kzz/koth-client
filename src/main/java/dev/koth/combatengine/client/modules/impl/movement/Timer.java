package dev.koth.combatengine.client.modules.impl.movement;

import dev.koth.combatengine.client.MinecraftAccess;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HandleInputEvent;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.utils.strings.Concat;

public class Timer extends Module {
   public static FloatSetting timer;

   public Timer() {
      super(new ModuleInfo(CatalogText.literal("Timer"), CatalogText.literal("Modifies game tick speed"), ModuleCategory.MOVEMENT, false));
   }

   @Override
   public void postInitialize() {
      timer.setAllowOutOfRange(true);
   }

   @Override
   public CharSequence getSuffix() {
      return Concat.formattedFloat(timer.getValue(), 2);
   }

   @Subscribe
   public void onHandleInput(HandleInputEvent.Pre event) {
      if (!this.isOutsideWorld() && this.isEnabled()) {
         MinecraftAccess.setTickSpeed(timer.getValue());
      }
   }

   @Override
   public void onDisable() {
      MinecraftAccess.setTickSpeed(1.0F);
   }

   public static void appendBootstrapSettings(Timer Module) {
      CatalogSettings.append(Module, timer);
   }

   public static void assignBootstrapSettings(Timer Module, FloatSetting preparedTimer) {
      timer = preparedTimer;
   }
}
