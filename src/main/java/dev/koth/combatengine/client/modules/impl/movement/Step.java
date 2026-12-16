package dev.koth.combatengine.client.modules.impl.movement;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import net.minecraft.entity.attribute.EntityAttributes;

public class Step extends Module {
   private static FloatSetting height;
   private static BooleanSetting disableOnSneak;

   public Step() {
      super(new ModuleInfo(CatalogText.literal("Step"), CatalogText.literal("Changes the step height of the player"), ModuleCategory.MOVEMENT, false));
   }

   private void setStepHeight(float value) {
      client.player.getAttributeInstance(EntityAttributes.STEP_HEIGHT).setBaseValue(value);
   }

   @Override
   public void onEnable() {
      super.onEnable();
   }

   @Override
   public void onDisable() {
      super.onDisable();
      client.player.getAttributeInstance(EntityAttributes.STEP_HEIGHT).setBaseValue(0.6F);
   }

   @Subscribe
   public void onClientTick(ClientTickEvent event) {
      if (!this.isOutsideWorld()) {
         if (!client.player.isSneaking() || !disableOnSneak.getValue()) {
            this.setStepHeight(height.getValue());
         }
      }
   }

   public static void appendBootstrapSettings(Step Module) {
      CatalogSettings.append(Module, height);
      CatalogSettings.append(Module, disableOnSneak);
   }

   public static void assignBootstrapSettings(Step Module, BooleanSetting preparedDisableOnSneak, FloatSetting preparedHeight) {
      disableOnSneak = preparedDisableOnSneak;
      height = preparedHeight;
   }
}
