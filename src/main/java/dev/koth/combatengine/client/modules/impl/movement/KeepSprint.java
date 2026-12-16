package dev.koth.combatengine.client.modules.impl.movement;

import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.settings.MultiChoiceSetting;

public class KeepSprint extends Module {
   private static final CharSequence GROUND = CatalogText.literal("Ground");
   private static final CharSequence AIR = CatalogText.literal("Air");
   public static FloatSetting speedKeptVelocity;
   private static BooleanSetting shouldSprint;
   private static MultiChoiceSetting sprintCondition;

   public KeepSprint() {
      super(new ModuleInfo(CatalogText.literal("Keep Sprint"), CatalogText.literal("Keeps you sprinting"), ModuleCategory.MOVEMENT));
   }

   @Override
   public void postInitialize() {
      speedKeptVelocity.tooltip("Timing");
      sprintCondition.setSelected(CatalogText.literal("Air"), true);
      sprintCondition.setSelected(CatalogText.literal("Ground"), true);
   }

   public boolean shouldKeepSprinting() {
      return !shouldSprint.getValue() ? false : sprintCondition.isSelected(client.player.isOnGround() ? GROUND : AIR);
   }

   public static void appendBootstrapSettings(KeepSprint Module) {
      CatalogSettings.append(Module, speedKeptVelocity);
      CatalogSettings.append(Module, shouldSprint);
      CatalogSettings.append(Module, sprintCondition);
   }

   public static void assignBootstrapSettings(
      KeepSprint Module, MultiChoiceSetting preparedSprintCondition, FloatSetting preparedSpeedKeptVelocity, BooleanSetting preparedShouldSprint
   ) {
      sprintCondition = preparedSprintCondition;
      speedKeptVelocity = preparedSpeedKeptVelocity;
      shouldSprint = preparedShouldSprint;
   }
}
