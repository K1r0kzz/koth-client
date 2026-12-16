package dev.koth.combatengine.client.modules.impl.movement;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.event.movement.MovementSpeedEvent;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.utils.strings.Concat;

public class NoSlow extends Module {
   private static final CharSequence GRIM_MODE = Concat.strings("Grim");
   private static ChoiceSetting mode;
   private static BooleanSetting enableSneak;
   private static IntSetting delayTicks;
   private int itemUseDelayTicks;
   private boolean slowdownCancelledThisTick;

   public NoSlow() {
      super(new ModuleInfo(CatalogText.literal("No Slow"), CatalogText.literal("Removes slow effect from items"), ModuleCategory.MOVEMENT));
   }

   @Override
   public void postInitialize() {
      this.itemUseDelayTicks = 0;
      this.slowdownCancelledThisTick = false;
      delayTicks.setVisibilityPredicate(ignored -> mode.isSelected(GRIM_MODE));
      delayTicks.tooltip("Timing");
   }

   @Override
   public void onDisable() {
      super.onDisable();
      this.itemUseDelayTicks = 0;
      this.slowdownCancelledThisTick = false;
   }

   @Override
   public void onEnable() {
      super.onEnable();
      this.itemUseDelayTicks = 0;
      this.slowdownCancelledThisTick = false;
   }

   @Subscribe
   public void onClientTick(ClientTickEvent event) {
      if (!this.isOutsideWorld()) {
         this.slowdownCancelledThisTick = false;
         if (!client.player.isUsingItem()) {
            this.itemUseDelayTicks = 0;
         } else {
            this.itemUseDelayTicks++;
         }
      }
   }

   @Subscribe
   public void onMovementSpeed(MovementSpeedEvent event) {
      if (!this.isOutsideWorld()) {
         if (mode.isSelected(GRIM_MODE)) {
            if (this.slowdownCancelledThisTick) {
               event.setHasVehicle(true);
            } else {
               if (this.itemUseDelayTicks >= delayTicks.getValue()) {
                  this.slowdownCancelledThisTick = true;
                  this.itemUseDelayTicks = 0;
                  event.setHasVehicle(true);
               }
            }
         } else {
            event.setActiveItemSpeedMultiplier(1.0F);
            event.setBlockedFromSprinting(false);
            if (enableSneak.getValue()) {
               event.setSlowDown(false);
            }
         }
      }
   }

   public static void appendBootstrapSettings(NoSlow Module) {
      CatalogSettings.append(Module, mode);
      CatalogSettings.append(Module, enableSneak);
      CatalogSettings.append(Module, delayTicks);
   }

   public static void assignBootstrapSettings(NoSlow Module, IntSetting preparedDelayTicks, ChoiceSetting preparedMode, BooleanSetting preparedEnableSneak) {
      delayTicks = preparedDelayTicks;
      mode = preparedMode;
      enableSneak = preparedEnableSneak;
   }
}
